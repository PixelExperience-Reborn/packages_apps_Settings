/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.sound;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioDeviceVolumeManager;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.VolumeInfo;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

/**
 * Plays {@link SpeakerCleanerTone} through the phone's own speaker at full volume.
 *
 * <p>The sound goes to the built-in speaker even while headphones or Bluetooth audio are
 * connected, and the media volume of the speaker alone is raised to its maximum for the run and
 * set back afterwards, so the volume of any other output is never touched. Other sounds pause
 * for the run (exclusive audio focus); losing the focus, to a call for instance, stops it.
 *
 * <p>Used on the main thread; a worker thread feeds the audio.
 */
final class SpeakerCleaner {
    private static final String TAG = "SpeakerCleaner";

    /** Told on the main thread when a run starts or ends. */
    interface Listener {
        /** @param completed whether the run that ended played to its end */
        void onRunningChanged(boolean running, boolean completed);
    }

    /** Frames per write: small, so that a stop is heard within about 20 ms. */
    private static final int CHUNK_FRAMES = SpeakerCleanerTone.SAMPLE_RATE / 50;

    private static final AudioAttributes ATTRIBUTES = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();

    private final AudioManager mAudio;
    private final AudioDeviceVolumeManager mDeviceVolume;
    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final Listener mListener;
    private final AudioFocusRequest mFocus;

    private boolean mRunning;
    private volatile boolean mStopRequested;
    private volatile boolean mCompleted;
    private volatile int mPlayedFrames;

    private AudioDeviceAttributes mSpeaker;
    private int mSavedVolume = -1;
    private boolean mUnmuted;

    SpeakerCleaner(Context context, Listener listener) {
        mAudio = context.getSystemService(AudioManager.class);
        mDeviceVolume = new AudioDeviceVolumeManager(context);
        mListener = listener;
        mFocus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(ATTRIBUTES)
                .setOnAudioFocusChangeListener(change -> {
                    if (change < 0) {
                        stop();
                    }
                }, mMain)
                .build();
    }

    boolean isRunning() {
        return mRunning;
    }

    /** How far the run is, from 0 to 1, by what the speaker has played. */
    float progress() {
        return Math.min(1f, (float) mPlayedFrames / SpeakerCleanerTone.DURATION_FRAMES);
    }

    /** The whole seconds of sound still to play. */
    int secondsLeft() {
        final int left = SpeakerCleanerTone.DURATION_FRAMES - mPlayedFrames;
        return Math.max(0, (left + SpeakerCleanerTone.SAMPLE_RATE - 1)
                / SpeakerCleanerTone.SAMPLE_RATE);
    }

    /**
     * Starts a run.
     *
     * @return false if it could not start: no built-in speaker, or another app holds the audio
     *     (a call)
     */
    boolean start() {
        if (mRunning) {
            return true;
        }
        final AudioDeviceInfo speaker = builtInSpeaker();
        if (speaker == null) {
            Log.w(TAG, "No built-in speaker");
            return false;
        }
        if (mAudio.requestAudioFocus(mFocus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            Log.i(TAG, "Audio focus denied");
            return false;
        }
        final AudioTrack track;
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(ATTRIBUTES)
                    .setAudioFormat(new AudioFormat.Builder()
                            .setSampleRate(SpeakerCleanerTone.SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build())
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(Math.max(AudioTrack.getMinBufferSize(
                            SpeakerCleanerTone.SAMPLE_RATE, AudioFormat.CHANNEL_OUT_STEREO,
                            AudioFormat.ENCODING_PCM_16BIT), 4 * CHUNK_FRAMES * 2 * 2))
                    .build();
        } catch (UnsupportedOperationException | IllegalArgumentException e) {
            Log.e(TAG, "Cannot create the audio track", e);
            mAudio.abandonAudioFocusRequest(mFocus);
            return false;
        }
        track.setPreferredDevice(speaker);
        raiseVolume(speaker);

        mRunning = true;
        mStopRequested = false;
        mCompleted = false;
        mPlayedFrames = 0;
        new Thread(() -> play(track), TAG).start();
        mListener.onRunningChanged(true, false);
        return true;
    }

    /** Stops the run within about 20 ms; the volume goes back once the sound has stopped. */
    void stop() {
        mStopRequested = true;
    }

    private AudioDeviceInfo builtInSpeaker() {
        for (AudioDeviceInfo device : mAudio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            if (device.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                return device;
            }
        }
        return null;
    }

    /** Full media volume on the speaker alone, remembering what it was. */
    private void raiseVolume(AudioDeviceInfo speaker) {
        mSpeaker = new AudioDeviceAttributes(speaker);
        try {
            mSavedVolume = mDeviceVolume.getDeviceVolume(
                    new VolumeInfo.Builder(AudioManager.STREAM_MUSIC).build(), mSpeaker)
                    .getVolumeIndex();
            mDeviceVolume.setDeviceVolume(new VolumeInfo.Builder(AudioManager.STREAM_MUSIC)
                    .setVolumeIndex(mAudio.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
                    .build(), mSpeaker);
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot raise the speaker volume", e);
            mSavedVolume = -1;
        }
        // Media muted by the user would stay silent at any volume.
        mUnmuted = mAudio.isStreamMute(AudioManager.STREAM_MUSIC);
        if (mUnmuted) {
            mAudio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0);
        }
    }

    private void restoreVolume() {
        if (mUnmuted) {
            mAudio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0);
            mUnmuted = false;
        }
        if (mSavedVolume >= 0) {
            try {
                mDeviceVolume.setDeviceVolume(new VolumeInfo.Builder(AudioManager.STREAM_MUSIC)
                        .setVolumeIndex(mSavedVolume).build(), mSpeaker);
            } catch (RuntimeException e) {
                Log.w(TAG, "Cannot restore the speaker volume", e);
            }
            mSavedVolume = -1;
        }
    }

    /** The worker: feeds the tone, then releases the track and ends the run on the main thread. */
    private void play(AudioTrack track) {
        final SpeakerCleanerTone tone = new SpeakerCleanerTone();
        final short[] chunk = new short[CHUNK_FRAMES * SpeakerCleanerTone.CHANNELS];
        try {
            track.play();
            int frames;
            while (!mStopRequested && (frames = tone.fill(chunk)) > 0) {
                if (track.write(chunk, 0, frames * SpeakerCleanerTone.CHANNELS) < 0) {
                    Log.w(TAG, "Audio write failed");
                    break;
                }
                mPlayedFrames = track.getPlaybackHeadPosition();
            }
            if (!mStopRequested && tone.fill(chunk) == 0) {
                // Let the buffered end play out; it is the rest of the last cycle.
                final long end = SystemClock.uptimeMillis() + 1000L
                        * track.getBufferSizeInFrames() / SpeakerCleanerTone.SAMPLE_RATE;
                while (!mStopRequested && SystemClock.uptimeMillis() < end) {
                    mPlayedFrames = Math.max(mPlayedFrames, track.getPlaybackHeadPosition());
                    SystemClock.sleep(20);
                }
                mPlayedFrames = SpeakerCleanerTone.DURATION_FRAMES;
                mCompleted = true;
            }
            track.pause();
            track.flush();
        } catch (IllegalStateException e) {
            Log.w(TAG, "Audio track failed", e);
        } finally {
            track.release();
            mMain.post(this::finish);
        }
    }

    private void finish() {
        if (!mRunning) {
            return;
        }
        mRunning = false;
        restoreVolume();
        mAudio.abandonAudioFocusRequest(mFocus);
        mListener.onRunningChanged(false, mCompleted);
    }
}
