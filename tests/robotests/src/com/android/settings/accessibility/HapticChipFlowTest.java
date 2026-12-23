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

import android.content.Context;
import android.view.View;
import android.view.View.MeasureSpec;
import android.view.ViewGroup;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class HapticChipFlowTest {
    private static final int CHIP_WIDTH = 100;
    private static final int CHIP_HEIGHT = 40;
    private static final int CHIP_GAP = 10;

    private Context mContext;
    private HapticChipFlow mFlow;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
        mFlow = new HapticChipFlow(mContext);
        for (int i = 0; i < 3; i++) {
            final ViewGroup.MarginLayoutParams lp =
                    new ViewGroup.MarginLayoutParams(CHIP_WIDTH, CHIP_HEIGHT);
            lp.setMarginEnd(CHIP_GAP);
            mFlow.addView(new View(mContext), lp);
        }
    }

    private void layOut(int width) {
        mFlow.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        mFlow.layout(0, 0, width, mFlow.getMeasuredHeight());
    }

    @Test
    public void chipThatDoesNotFit_goesToTheNextRow() {
        layOut(250);

        final View first = mFlow.getChildAt(0);
        final View second = mFlow.getChildAt(1);
        final View third = mFlow.getChildAt(2);
        assertThat(first.getLeft()).isEqualTo(0);
        assertThat(second.getLeft()).isEqualTo(CHIP_WIDTH + CHIP_GAP);
        assertThat(second.getTop()).isEqualTo(first.getTop());
        assertThat(third.getLeft()).isEqualTo(0);
        final int lineGap = Math.round(8 * mContext.getResources().getDisplayMetrics().density);
        assertThat(third.getTop()).isEqualTo(first.getBottom() + lineGap);
        assertThat(mFlow.getMeasuredHeight()).isEqualTo(2 * CHIP_HEIGHT + lineGap);
    }

    @Test
    public void endMarginOfTheLastChip_doesNotPushItToTheNextRow() {
        layOut(2 * CHIP_WIDTH + CHIP_GAP);

        assertThat(mFlow.getChildAt(1).getTop()).isEqualTo(mFlow.getChildAt(0).getTop());
        assertThat(mFlow.getChildAt(1).getRight()).isEqualTo(2 * CHIP_WIDTH + CHIP_GAP);
    }

    @Test
    public void rightToLeft_rowsStartAtTheRight() {
        mFlow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        layOut(250);

        assertThat(mFlow.getChildAt(0).getRight()).isEqualTo(250);
        assertThat(mFlow.getChildAt(1).getRight()).isEqualTo(250 - CHIP_WIDTH - CHIP_GAP);
        assertThat(mFlow.getChildAt(2).getRight()).isEqualTo(250);
    }
}
