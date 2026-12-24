/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.darkmode

import android.content.Context
import android.provider.Settings.Secure.PURE_BLACK_THEME_ENABLED
import com.android.settings.R
import com.android.settingslib.datastore.KeyValueStore
import com.android.settingslib.datastore.SettingsSecureStore
import com.android.settingslib.metadata.ReadWritePermit
import com.android.settingslib.metadata.SensitivityLevel
import com.android.settingslib.metadata.SwitchPreference
import com.android.settingslib.metadata.UI_ONLY_PREFERENCE

/**
 * Display > Dark theme > Pure black, on the Catalyst screen: the dark theme background becomes
 * black and the blurred notification shade black glass. SystemUI rebuilds the theme colors when
 * the setting changes. [PureBlackThemePreferenceController] is the same switch on the XML screen.
 */
class PureBlackThemeSwitchPreference(private val isUiOnly: Boolean) :
    SwitchPreference(
        KEY,
        R.string.pe_pure_black_purpose,
        R.string.pe_pure_black_title,
        R.string.pe_pure_black_summary,
    ) {

    override val keywords: Int
        get() = R.string.pe_pure_black_keywords

    override fun tags(context: Context): Array<String> =
        if (isUiOnly) arrayOf(UI_ONLY_PREFERENCE) else super.tags(context)

    override val sensitivityLevel
        get() = SensitivityLevel.NO_SENSITIVITY

    override fun getReadPermissions(context: Context) = SettingsSecureStore.getReadPermissions()

    override fun getWritePermissions(context: Context) = SettingsSecureStore.getWritePermissions()

    override fun getReadPermit(context: Context, callingPid: Int, callingUid: Int) =
        ReadWritePermit.ALLOW

    override fun getWritePermit(context: Context, callingPid: Int, callingUid: Int) =
        ReadWritePermit.ALLOW

    override fun storage(context: Context): KeyValueStore =
        SettingsSecureStore.get(context).apply { setDefaultValue(KEY, false) }

    companion object {
        const val KEY = PURE_BLACK_THEME_ENABLED
    }
}
