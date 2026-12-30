/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.batteryicon;

import android.content.Context;

import com.android.settings.Utils;
import com.android.settings.core.BasePreferenceController;

/** The battery row of Status bar icons: it tells the current look and opens its page. */
public class PeBatteryIconEntryController extends BasePreferenceController {

    public PeBatteryIconEntryController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return Utils.isBatteryPresent(mContext) ? AVAILABLE : CONDITIONALLY_UNAVAILABLE;
    }

    @Override
    public CharSequence getSummary() {
        return PeBatteryIcon.summary(mContext);
    }
}
