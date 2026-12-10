/*
 * Copyright (C) 2025 The Android Open Source Project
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
package com.android.settings.deviceinfo.simstatus

import android.content.Context
import android.util.AttributeSet
import androidx.preference.PreferenceViewHolder
import com.android.settings.deviceinfo.PePrivateValue
import com.android.settings.flags.Flags
import com.android.settingslib.CustomDialogPreferenceCompat

/**
 * The EID row of the About phone screen: the EID is hidden until shown (PePrivateValue); shown,
 * a tap opens its dialog.
 */
class SimEidInfoPreference : CustomDialogPreferenceCompat, PePrivateValue.Host {
    constructor(
        context: Context, attrs: AttributeSet?, defStyleAttr: Int, defStyleRes: Int
    ) : super(context, attrs, defStyleAttr, defStyleRes)

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(
        context,
        attrs,
        defStyleAttr
    )

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    constructor(context: Context) : super(context)

    // Null while the constructor of the superclass runs: the overrides act as it does then.
    private var privateState: PePrivateValue? = null

    init {
        isPersistent = false
        privateState = PePrivateValue(this, this, true /* hasClickAction */)
    }

    override fun getPrivateValue(): PePrivateValue = privateState!!

    override fun applyPrivateValue(
        summary: CharSequence?,
        copyingEnabled: Boolean,
        selectable: Boolean,
    ) {
        super.setSummary(summary)
        super.setCopyingEnabled(copyingEnabled)
        super.setSelectable(selectable)
        notifyChanged()
    }

    override fun setSummary(summary: CharSequence?) {
        val state = privateState
        if (state == null) super.setSummary(summary) else state.setValue(summary)
    }

    override fun setSummary(summaryResId: Int) {
        val state = privateState
        if (state == null) {
            super.setSummary(summaryResId)
        } else {
            state.setStatus(context.getString(summaryResId))
        }
    }

    override fun setCopyingEnabled(enabled: Boolean) {
        val state = privateState
        if (state == null) super.setCopyingEnabled(enabled) else state.setCopyingEnabled(enabled)
    }

    override fun setSelectable(selectable: Boolean) {
        val state = privateState
        if (state == null) super.setSelectable(selectable) else state.setSelectable(selectable)
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        privateState?.onBindViewHolder(holder)
    }

    protected override fun onClick() {
        // A tap on the hidden EID shows it; the dialog opens on the next tap.
        if (privateState?.onClick(true) == true) {
            return
        }
        if (!Flags.catalystMyDeviceInfoPrefScreen()) {
            super.onClick()
        }
    }
}