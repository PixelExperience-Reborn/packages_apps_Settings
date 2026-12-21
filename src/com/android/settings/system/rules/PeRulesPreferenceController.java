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

package com.android.settings.system.rules;

import android.content.Context;

import androidx.annotation.NonNull;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;
import com.android.settingslib.automation.AutomationRule;

import java.util.List;

/** The Rules row of System: how many rules are on. */
public class PeRulesPreferenceController extends BasePreferenceController {

    public PeRulesPreferenceController(@NonNull Context context, @NonNull String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public CharSequence getSummary() {
        final List<AutomationRule> rules = PeRules.load(mContext);
        if (rules.isEmpty()) {
            return mContext.getString(R.string.pe_rules_summary_none);
        }
        int on = 0;
        for (AutomationRule rule : rules) {
            if (rule.enabled && rule.isComplete()) {
                on++;
            }
        }
        return on == 0 ? mContext.getString(R.string.pe_rules_summary_off)
                : mContext.getResources().getQuantityString(R.plurals.pe_rules_summary_on, on,
                        on);
    }
}
