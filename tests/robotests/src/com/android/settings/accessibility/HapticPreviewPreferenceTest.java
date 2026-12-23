/*
 * Copyright (C) 2026 PixelExperience-Reborn
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.accessibility;

import static com.google.common.truth.Truth.assertThat;

import com.android.settings.accessibility.HapticPreviewPreference.Sample;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.HashSet;
import java.util.Set;

@RunWith(RobolectricTestRunner.class)
public class HapticPreviewPreferenceTest {

    @Test
    public void samples_coverEveryKind() {
        final Set<Integer> kinds = new HashSet<>();
        for (Sample sample : HapticPreviewPreference.SAMPLES) {
            kinds.add(sample.mKind);
        }
        assertThat(kinds).containsExactly(HapticPreviewPreference.KIND_TOUCH,
                HapticPreviewPreference.KIND_RING, HapticPreviewPreference.KIND_NOTIFICATION,
                HapticPreviewPreference.KIND_ALARM, HapticPreviewPreference.KIND_MEDIA);
    }

    @Test
    public void samples_areValidEffects() {
        for (Sample sample : HapticPreviewPreference.SAMPLES) {
            sample.mEffect.validate();
            if (sample.mFallback != null) {
                sample.mFallback.validate();
            }
        }
    }

    @Test
    public void touchEffects_areShownSlowedDown_alertsInRealTime() {
        for (Sample sample : HapticPreviewPreference.SAMPLES) {
            if (sample.mKind == HapticPreviewPreference.KIND_TOUCH) {
                assertThat(sample.mPattern.slowdown()).isEqualTo(6);
            } else if (sample.mKind != HapticPreviewPreference.KIND_MEDIA) {
                assertThat(sample.mPattern.slowdown()).isEqualTo(1);
            }
        }
    }

    @Test
    public void everyPulse_isDrawnLongEnoughToBeSeen() {
        // At 60 Hz a frame lasts about 17 ms: a pulse drawn shorter could fall between frames.
        for (Sample sample : HapticPreviewPreference.SAMPLES) {
            final HapticPixelsView.Pattern pattern = sample.mPattern;
            for (HapticPixelsView.Pulse pulse : pattern.mPulses) {
                final float drawn = Math.max(HapticPixelsView.MIN_PULSE_MS,
                        pulse.mLength / pattern.mWindow * pattern.mDuration);
                assertThat(drawn).isAtLeast(5 * 17f);
            }
        }
    }

    @Test
    public void heldPulse_risesThenStays() {
        final HapticPixelsView.Pulse ramp = HapticPixelsView.Pulse.held(0, 1000, 0.3f, 1f, 700);
        final float early = ramp.envelope(100, 1000);
        final float late = ramp.envelope(600, 1000);
        assertThat(early).isLessThan(late);
        assertThat(ramp.envelope(800, 1000)).isWithin(1e-4f).of(1f);
        assertThat(ramp.envelope(0, 1000)).isWithin(1e-4f).of(0f);
        assertThat(ramp.envelope(1000, 1000)).isWithin(1e-4f).of(0f);
    }

    @Test
    public void pulses_fitTheirWindow() {
        for (Sample sample : HapticPreviewPreference.SAMPLES) {
            for (HapticPixelsView.Pulse pulse : sample.mPattern.mPulses) {
                assertThat(pulse.mStart + pulse.mLength).isAtMost(sample.mPattern.mWindow);
                assertThat(pulse.peak()).isAtMost(1f);
            }
        }
    }
}
