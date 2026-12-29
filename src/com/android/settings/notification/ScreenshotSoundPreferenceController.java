/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.notification;

import static android.provider.Settings.System.SCREENSHOT_SOUND_ENABLED;

import static com.android.settings.notification.SettingPref.TYPE_SYSTEM;

import android.content.Context;

import com.android.settings.SettingsPreferenceFragment;
import com.android.settingslib.core.lifecycle.Lifecycle;

/**
 * Sound > System sounds and vibration: whether a sound is played when a screenshot is taken. On by
 * default; where the law makes the camera sound mandatory, SystemUI plays it all the same while a
 * camera is open.
 */
public class ScreenshotSoundPreferenceController extends SettingPrefController {

    public ScreenshotSoundPreferenceController(Context context, SettingsPreferenceFragment parent,
            Lifecycle lifecycle) {
        super(context, parent, lifecycle);
        mPreference = new SettingPref(
                TYPE_SYSTEM, SCREENSHOT_SOUND_ENABLED, SCREENSHOT_SOUND_ENABLED, DEFAULT_ON);
    }
}
