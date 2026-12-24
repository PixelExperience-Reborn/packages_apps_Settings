/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.sound;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;

/**
 * The speaker cleaner: its picture, how to hold the phone, and the Start / Stop button. The run
 * stops when the page is left ({@link #stop}) and keeps the screen on while it plays.
 */
public class SpeakerCleanerPreference extends Preference implements SpeakerCleaner.Listener {
    private static final long TICK_MS = 100;

    private final SpeakerCleaner mCleaner;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mTick = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            if (mCleaner.isRunning()) {
                mHandler.postDelayed(this, TICK_MS);
            }
        }
    };

    private SpeakerCleanerView mArt;
    private TextView mLabel;
    private TextView mStatus;
    private Button mButton;
    private boolean mDone;
    private int mStatusRes;

    public SpeakerCleanerPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.pe_speaker_cleaner);
        mCleaner = new SpeakerCleaner(context, this);
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        holder.setDividerAllowedAbove(false);
        holder.setDividerAllowedBelow(false);
        mArt = (SpeakerCleanerView) holder.findViewById(R.id.pe_speaker_cleaner_art);
        mLabel = (TextView) holder.findViewById(R.id.pe_speaker_cleaner_label);
        mStatus = (TextView) holder.findViewById(R.id.pe_speaker_cleaner_status);
        mButton = (Button) holder.findViewById(R.id.pe_speaker_cleaner_button);
        mButton.setOnClickListener(v -> toggle());
        updateViews();
    }

    /** Stops a run, as when the page is left. */
    void stop() {
        mCleaner.stop();
    }

    @Override
    public void onDetached() {
        mCleaner.stop();
        super.onDetached();
    }

    private void toggle() {
        if (mCleaner.isRunning()) {
            mCleaner.stop();
            return;
        }
        mDone = false;
        mStatusRes = 0;
        if (!mCleaner.start()) {
            mStatusRes = R.string.pe_speaker_cleaner_busy;
            updateViews();
        }
    }

    @Override
    public void onRunningChanged(boolean running, boolean completed) {
        mHandler.removeCallbacks(mTick);
        if (running) {
            mHandler.post(mTick);
        } else {
            mDone = completed;
            mStatusRes = completed ? R.string.pe_speaker_cleaner_done : 0;
        }
        updateViews();
    }

    private void updateViews() {
        if (mButton == null) {
            return;
        }
        final boolean running = mCleaner.isRunning();
        mButton.setText(running ? R.string.pe_speaker_cleaner_stop
                : mDone ? R.string.pe_speaker_cleaner_again : R.string.pe_speaker_cleaner_start);
        mArt.setRunning(running);
        mArt.setDone(mDone && !running);
        mArt.setKeepScreenOn(running);
        if (mStatusRes != 0) {
            mStatus.setText(mStatusRes);
            mStatus.setVisibility(View.VISIBLE);
        } else {
            mStatus.setVisibility(View.GONE);
        }
        updateProgress();
    }

    private void updateProgress() {
        if (mArt == null) {
            return;
        }
        final boolean running = mCleaner.isRunning();
        mArt.setProgress(running ? mCleaner.progress() : mDone ? 1f : 0f);
        if (running) {
            mLabel.setText(getContext().getString(R.string.pe_speaker_cleaner_left,
                    mCleaner.secondsLeft()));
        } else {
            mLabel.setText(mDone ? R.string.pe_speaker_cleaner_finished
                    : R.string.pe_speaker_cleaner_duration);
        }
    }
}
