/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.sound;

import androidx.annotation.VisibleForTesting;

/**
 * The sound that clears the speaker: 30 seconds of a low tone, which moves the speaker cone the
 * furthest and so pushes water and dust out through the grille.
 *
 * <p>The tone comes in 2 second cycles, 1.6 seconds of sound and 0.4 seconds of rest, so that the
 * water pushed out can drain between the pushes. Within each push the pitch swings from 165 Hz up
 * to 200 Hz, down to 130 Hz and back, to reach the resonance of a grille holding more or less
 * water. Each push starts and ends with a 20 ms fade, which keeps the speaker from clicking. The
 * same sample goes to both channels, so that every speaker of the phone plays it.
 */
final class SpeakerCleanerTone {
    static final int SAMPLE_RATE = 48_000;
    static final int CHANNELS = 2;
    static final int DURATION_FRAMES = 30 * SAMPLE_RATE;

    @VisibleForTesting
    static final int CYCLE_FRAMES = 2 * SAMPLE_RATE;
    @VisibleForTesting
    static final int SOUND_FRAMES = CYCLE_FRAMES * 4 / 5;
    @VisibleForTesting
    static final double BASE_HZ = 165;
    @VisibleForTesting
    static final double SWING_HZ = 35;
    @VisibleForTesting
    static final double PEAK = 0.9 * Short.MAX_VALUE;

    private static final int FADE_FRAMES = SAMPLE_RATE / 50;

    private int mFrame;
    private double mPhase;

    /**
     * Writes the next frames, interleaved, into {@code out}.
     *
     * @return the number of frames written, 0 once the sound is over
     */
    int fill(short[] out) {
        final int frames = Math.min(out.length / CHANNELS, DURATION_FRAMES - mFrame);
        for (int i = 0; i < frames; i++) {
            final short sample = (short) Math.round(next());
            out[i * CHANNELS] = sample;
            out[i * CHANNELS + 1] = sample;
        }
        return frames;
    }

    private double next() {
        final int inCycle = mFrame++ % CYCLE_FRAMES;
        if (inCycle >= SOUND_FRAMES) {
            mPhase = 0;
            return 0;
        }
        final double hz = BASE_HZ + SWING_HZ * Math.sin(2 * Math.PI * inCycle / SOUND_FRAMES);
        final double sample = PEAK * fade(inCycle) * Math.sin(mPhase);
        mPhase += 2 * Math.PI * hz / SAMPLE_RATE;
        if (mPhase >= 2 * Math.PI) {
            mPhase -= 2 * Math.PI;
        }
        return sample;
    }

    /** The raised-cosine fade at both ends of a push, 1 in between. */
    @VisibleForTesting
    static double fade(int inCycle) {
        final int fromEdge = Math.min(inCycle, SOUND_FRAMES - 1 - inCycle);
        if (fromEdge >= FADE_FRAMES) {
            return 1;
        }
        return 0.5 - 0.5 * Math.cos(Math.PI * Math.max(fromEdge, 0) / FADE_FRAMES);
    }
}
