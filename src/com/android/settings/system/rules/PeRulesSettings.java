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

import android.app.settings.SettingsEnums;
import android.content.Context;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.core.SubSettingLauncher;
import com.android.settingslib.PrimarySwitchPreference;
import com.android.settingslib.automation.AutomationRule;
import com.android.settingslib.automation.AutomationRules;
import com.android.settingslib.widget.FooterPreference;
import com.android.settingslib.widget.TopIntroPreference;

import java.util.List;

/**
 * The rules: each row says what sets a rule off and what it changes, opens the rule, and has a
 * switch to turn it on or off. SystemUI runs the rules.
 */
public class PeRulesSettings extends SettingsPreferenceFragment {

    private PreferenceCategory mList;

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.SETTINGS_SYSTEM_CATEGORY;
    }

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState,
            @Nullable String rootKey) {
        final Context context = getPrefContext();
        final PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        setPreferenceScreen(screen);

        final TopIntroPreference intro = new TopIntroPreference(context);
        intro.setKey("intro");
        intro.setTitle(R.string.pe_rules_intro);
        intro.setOrder(0);
        screen.addPreference(intro);

        mList = new PreferenceCategory(context);
        mList.setKey("rules");
        mList.setTitle(R.string.pe_rules_list_title);
        mList.setOrder(1);
        screen.addPreference(mList);

        final Preference create = new Preference(context);
        create.setKey("create");
        create.setTitle(R.string.pe_rules_create);
        create.setIcon(R.drawable.ic_add_24dp);
        create.setOrder(2);
        create.setOnPreferenceClickListener(preference -> {
            openRule(null);
            return true;
        });
        screen.addPreference(create);

        final FooterPreference footer = new FooterPreference(context);
        footer.setKey("footer");
        footer.setTitle(R.string.pe_rules_footer);
        footer.setOrder(3);
        screen.addPreference(footer);
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        final Context context = getPrefContext();
        final List<AutomationRule> rules = PeRules.load(context);
        mList.removeAll();
        mList.setVisible(!rules.isEmpty());
        int order = 0;
        for (AutomationRule rule : rules) {
            final PrimarySwitchPreference row = new PrimarySwitchPreference(context);
            row.setKey("rule_" + rule.id);
            row.setOrder(order++);
            row.setPersistent(false);
            row.setTitle(PeRules.getTitle(context, rule));
            row.setSummary(PeRules.getSummary(context, rule));
            row.setChecked(rule.enabled && rule.isComplete());
            row.setSwitchEnabled(rule.isComplete());
            final String id = rule.id;
            row.setOnPreferenceClickListener(preference -> {
                openRule(id);
                return true;
            });
            row.setOnPreferenceChangeListener((preference, value) -> {
                setRuleEnabled(id, (Boolean) value);
                return true;
            });
            mList.addPreference(row);
        }
    }

    private void setRuleEnabled(@NonNull String id, boolean enabled) {
        final Context context = getPrefContext();
        final List<AutomationRule> rules = PeRules.load(context);
        final AutomationRule rule = AutomationRules.find(rules, id);
        if (rule != null && rule.enabled != enabled) {
            rule.enabled = enabled;
            PeRules.save(context, rules);
        }
    }

    private void openRule(@Nullable String id) {
        final Bundle args = new Bundle();
        args.putString(PeRuleEditFragment.ARG_RULE_ID, id);
        new SubSettingLauncher(getPrefContext())
                .setDestination(PeRuleEditFragment.class.getName())
                .setArguments(args)
                .setTitleRes(id == null ? R.string.pe_rules_new : R.string.pe_rules_edit)
                .setSourceMetricsCategory(getMetricsCategory())
                .launch();
    }
}
