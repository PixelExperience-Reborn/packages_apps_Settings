/*
 * Copyright (C) 2021 The Android Open Source Project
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
package com.android.settings.display;

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.content.res.Resources;
import android.hardware.display.ColorDisplayManager;

import androidx.test.annotation.UiThreadTest;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settingslib.search.SearchIndexableRaw;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public class ColorModePreferenceFragmentTest {

    private ColorModePreferenceFragment mFragment;

    private Context mContext;

    @Before
    @UiThreadTest
    public void setup() {
        mContext = spy(ApplicationProvider.getApplicationContext());
        mFragment = new ColorModePreferenceFragment();
    }

    @Test
    public void verifyMetricsConstant() {
        assertThat(mFragment.getMetricsCategory())
                .isEqualTo(MetricsProto.MetricsEvent.COLOR_MODE_SETTINGS);
    }

    @Test
    public void searchIndex_listsModesWhiteBalanceAndAdjustments() {
        setAvailableColorModes(
                ColorDisplayManager.COLOR_MODE_NATURAL,
                ColorDisplayManager.COLOR_MODE_BOOSTED,
                ColorDisplayManager.COLOR_MODE_SATURATED);

        final List<SearchIndexableRaw> raw = ColorModePreferenceFragment
                .SEARCH_INDEX_DATA_PROVIDER.getRawDataToIndex(mContext, true /* enabled */);

        final List<String> keys = new ArrayList<>();
        for (SearchIndexableRaw entry : raw) {
            keys.add(entry.key);
        }
        assertThat(keys).containsExactly(
                "color_mode_" + ColorDisplayManager.COLOR_MODE_NATURAL,
                "color_mode_" + ColorDisplayManager.COLOR_MODE_BOOSTED,
                "color_mode_" + ColorDisplayManager.COLOR_MODE_SATURATED,
                "pe_color_lab_white",
                "pe_color_lab_adjust").inOrder();
    }

    @Test
    public void searchIndex_noColorModes_isEmpty() {
        setAvailableColorModes();

        assertThat(ColorModePreferenceFragment.SEARCH_INDEX_DATA_PROVIDER
                .getRawDataToIndex(mContext, true /* enabled */)).isEmpty();
    }

    private void setAvailableColorModes(int... modes) {
        final Resources res = spy(mContext.getResources());
        when(res.getIntArray(com.android.internal.R.array.config_availableColorModes))
                .thenReturn(modes);
        doReturn(res).when(mContext).getResources();
    }
}
