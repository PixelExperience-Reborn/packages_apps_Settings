/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.firmwareversion

import android.content.Context
import androidx.preference.Preference
import com.android.settings.R
import com.android.settingslib.metadata.PreferenceCategory
import com.android.settingslib.metadata.PreferenceMetadata
import com.android.settingslib.preference.PreferenceBinding
import com.android.settingslib.widget.LayoutPreference

/** PixelExperience and device cards of the Android version screen (catalyst screen). */
class PeFirmwareHeaderPreference : PreferenceMetadata, PreferenceBinding {

    override val key: String
        get() = KEY

    override val purpose: Int
        get() = R.string.pe_firmware_header_purpose

    override fun isIndexable(context: Context) = false

    override fun createWidget(context: Context) =
        LayoutPreference(context, R.layout.pe_firmware_header).apply { isSelectable = false }

    override fun bind(preference: Preference, metadata: PreferenceMetadata) {
        super.bind(preference, metadata)
        preference.isSelectable = false
        val header = (preference as LayoutPreference).findViewById<android.view.View>(
            R.id.pe_firmware_header)
        PeFirmwareHeader.bind(preference.context, header)
    }

    companion object {
        const val KEY = "pe_firmware_header"
    }
}

/** Android version, its security update and the Google Play system update. */
class PeFirmwareAndroidCategory :
    PreferenceCategory(
        key = "pe_firmware_android",
        purpose = R.string.pe_firmware_category_android_purpose,
        title = R.string.pe_firmware_category_android,
    )

/** Baseband, kernel and build number. */
class PeFirmwareDeviceCategory :
    PreferenceCategory(
        key = "pe_firmware_device",
        purpose = R.string.pe_firmware_category_device_purpose,
        title = R.string.pe_firmware_category_device,
    )
