/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.networktraffic;

import android.content.Context;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

/** The System entry of the network speed indicator, with On or Off as its summary. */
public class PeNetworkTrafficPreferenceController extends BasePreferenceController {

    public PeNetworkTrafficPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public CharSequence getSummary() {
        return mContext.getText(PeNetworkTraffic.get(mContext, PeNetworkTraffic.ENABLED) == 1
                ? R.string.switch_on_text : R.string.switch_off_text);
    }
}
