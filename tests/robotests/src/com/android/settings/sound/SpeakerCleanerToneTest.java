/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.sound;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class SpeakerCleanerToneTest {
    private static final int CH = SpeakerCleanerTone.CHANNELS;

    /** The whole sound, interleaved. */
    private static short[] render() {
        final SpeakerCleanerTone tone = new SpeakerCleanerTone();
        final short[] all = new short[SpeakerCleanerTone.DURATION_FRAMES * CH];
        final short[] chunk = new short[960 * CH];
        int at = 0;
        int frames;
        while ((frames = tone.fill(chunk)) > 0) {
            System.arraycopy(chunk, 0, all, at, frames * CH);
            at += frames * CH;
        }
        assertThat(at).isEqualTo(all.length);
        return all;
    }

    @Test
    public void lastsThirtySecondsThenEnds() {
        final SpeakerCleanerTone tone = new SpeakerCleanerTone();
        final short[] chunk = new short[4800 * CH];
        long total = 0;
        int frames;
        while ((frames = tone.fill(chunk)) > 0) {
            total += frames;
        }
        assertThat(total).isEqualTo(30L * SpeakerCleanerTone.SAMPLE_RATE);
        assertThat(tone.fill(chunk)).isEqualTo(0);
    }

    @Test
    public void bothChannelsPlayTheSameBelowThePeak() {
        final short[] all = render();
        for (int i = 0; i < all.length; i += CH) {
            assertThat(all[i + 1]).isEqualTo(all[i]);
            assertThat((double) Math.abs(all[i])).isAtMost(SpeakerCleanerTone.PEAK + 1);
        }
    }

    @Test
    public void restsBetweenPushesAndFadesAtTheEdges() {
        final short[] all = render();
        assertThat(all[0]).isEqualTo((short) 0);
        for (int f = SpeakerCleanerTone.SOUND_FRAMES; f < SpeakerCleanerTone.CYCLE_FRAMES; f++) {
            assertThat(all[f * CH]).isEqualTo((short) 0);
        }
        assertThat(SpeakerCleanerTone.fade(0)).isEqualTo(0.0);
        assertThat(SpeakerCleanerTone.fade(SpeakerCleanerTone.SOUND_FRAMES - 1)).isEqualTo(0.0);
        assertThat(SpeakerCleanerTone.fade(SpeakerCleanerTone.SOUND_FRAMES / 2)).isEqualTo(1.0);
    }

    @Test
    public void pushIsLowTone() {
        final short[] all = render();
        int crossings = 0;
        for (int f = 1; f < SpeakerCleanerTone.SOUND_FRAMES; f++) {
            if ((all[(f - 1) * CH] < 0) != (all[f * CH] < 0)) {
                crossings++;
            }
        }
        final double seconds = (double) SpeakerCleanerTone.SOUND_FRAMES
                / SpeakerCleanerTone.SAMPLE_RATE;
        final double meanHz = crossings / 2.0 / seconds;
        assertThat(meanHz).isWithin(5.0).of(SpeakerCleanerTone.BASE_HZ);
    }
}
