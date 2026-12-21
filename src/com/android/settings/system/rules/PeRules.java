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
import android.os.UserHandle;
import android.os.Vibrator;
import android.text.TextUtils;
import android.text.format.DateFormat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;
import com.android.settingslib.automation.AutomationRule;
import com.android.settingslib.automation.AutomationRules;

import java.text.DateFormatSymbols;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Loads and saves the rules and puts them into words. */
final class PeRules {

    /** Monday to Friday, as {@link AutomationRule#days} bits. */
    static final int WEEKDAYS = day(Calendar.MONDAY) | day(Calendar.TUESDAY)
            | day(Calendar.WEDNESDAY) | day(Calendar.THURSDAY) | day(Calendar.FRIDAY);
    static final int WEEKENDS = day(Calendar.SATURDAY) | day(Calendar.SUNDAY);

    private PeRules() {}

    static int day(int dayOfWeek) {
        return 1 << (dayOfWeek - 1);
    }

    @NonNull
    static List<AutomationRule> load(@NonNull Context context) {
        return AutomationRules.load(context.getContentResolver(), UserHandle.myUserId());
    }

    static void save(@NonNull Context context, @NonNull List<AutomationRule> rules) {
        AutomationRules.save(context.getContentResolver(), UserHandle.myUserId(), rules);
    }

    /** Puts {@code rule} in place of the rule with its id, or at the end. */
    static void put(@NonNull Context context, @NonNull AutomationRule rule) {
        final List<AutomationRule> rules = load(context);
        final AutomationRule old = AutomationRules.find(rules, rule.id);
        if (old != null) {
            rules.set(rules.indexOf(old), rule);
        } else {
            rules.add(rule);
        }
        save(context, rules);
    }

    static void remove(@NonNull Context context, @NonNull String id) {
        final List<AutomationRule> rules = load(context);
        final AutomationRule old = AutomationRules.find(rules, id);
        if (old != null) {
            rules.remove(old);
            save(context, rules);
        }
    }

    @NonNull
    static String getTriggerName(@NonNull Context context, @NonNull String trigger) {
        switch (trigger) {
            case AutomationRule.TRIGGER_WIFI:
                return context.getString(R.string.pe_rules_trigger_wifi);
            case AutomationRule.TRIGGER_BLUETOOTH:
                return context.getString(R.string.pe_rules_trigger_bluetooth);
            case AutomationRule.TRIGGER_HEADPHONES:
                return context.getString(R.string.pe_rules_trigger_headphones);
            case AutomationRule.TRIGGER_SCHEDULE:
                return context.getString(R.string.pe_rules_trigger_schedule);
            case AutomationRule.TRIGGER_CHARGING:
            default:
                return context.getString(R.string.pe_rules_trigger_charging);
        }
    }

    /** What sets the rule off, as the title of its row. */
    @NonNull
    static String getTitle(@NonNull Context context, @NonNull AutomationRule rule) {
        switch (rule.trigger) {
            case AutomationRule.TRIGGER_WIFI:
                return TextUtils.isEmpty(rule.wifiSsid)
                        ? getTriggerName(context, rule.trigger)
                        : context.getString(R.string.pe_rules_title_connected, rule.wifiSsid);
            case AutomationRule.TRIGGER_BLUETOOTH:
                final String device = !TextUtils.isEmpty(rule.bluetoothName)
                        ? rule.bluetoothName : rule.bluetoothAddress;
                return TextUtils.isEmpty(device)
                        ? getTriggerName(context, rule.trigger)
                        : context.getString(R.string.pe_rules_title_connected, device);
            case AutomationRule.TRIGGER_SCHEDULE:
                return context.getString(R.string.pe_rules_title_schedule,
                        formatTime(context, rule.startMinute),
                        formatTime(context, rule.endMinute), getDaysText(context, rule.days));
            default:
                return getTriggerName(context, rule.trigger);
        }
    }

    /** What the rule changes, as the summary of its row. */
    @NonNull
    static String getSummary(@NonNull Context context, @NonNull AutomationRule rule) {
        if (!rule.isComplete()) {
            return context.getString(R.string.pe_rules_incomplete);
        }
        final List<String> parts = new ArrayList<>();
        for (String action : AutomationRule.ACTIONS) {
            final Integer value = rule.actions.get(action);
            if (value != null) {
                parts.add(getDoesText(context, action, value));
            }
        }
        return TextUtils.join(context.getString(R.string.pe_rules_separator), parts);
    }

    @NonNull
    static String getActionName(@NonNull Context context, @NonNull String action) {
        switch (action) {
            case AutomationRule.ACTION_RINGER:
                return context.getString(R.string.pe_rules_action_ringer);
            case AutomationRule.ACTION_DND:
                return context.getString(R.string.pe_rules_action_dnd);
            case AutomationRule.ACTION_BATTERY_SAVER:
                return context.getString(R.string.pe_rules_action_battery_saver);
            case AutomationRule.ACTION_DARK_THEME:
                return context.getString(R.string.pe_rules_action_dark_theme);
            case AutomationRule.ACTION_AUTO_ROTATE:
                return context.getString(R.string.pe_rules_action_auto_rotate);
            case AutomationRule.ACTION_MEDIA_VOLUME:
            default:
                return context.getString(R.string.pe_rules_action_media_volume);
        }
    }

    /** The values offered for {@code action}; null means "don't change". */
    @NonNull
    static List<Integer> getChoices(@NonNull Context context, @NonNull String action) {
        final List<Integer> choices = new ArrayList<>();
        choices.add(null);
        switch (action) {
            case AutomationRule.ACTION_RINGER:
                choices.add(AutomationRule.RINGER_NORMAL);
                final Vibrator vibrator = context.getSystemService(Vibrator.class);
                if (vibrator != null && vibrator.hasVibrator()) {
                    choices.add(AutomationRule.RINGER_VIBRATE);
                }
                choices.add(AutomationRule.RINGER_SILENT);
                break;
            case AutomationRule.ACTION_MEDIA_VOLUME:
                choices.add(0);
                choices.add(25);
                choices.add(50);
                choices.add(75);
                choices.add(100);
                break;
            default:
                choices.add(1);
                choices.add(0);
                break;
        }
        return choices;
    }

    /** A value of {@code action} as a choice in its dialog. */
    @NonNull
    static String getChoiceText(@NonNull Context context, @NonNull String action,
            @Nullable Integer value) {
        if (value == null) {
            return context.getString(R.string.pe_rules_no_change);
        }
        switch (action) {
            case AutomationRule.ACTION_RINGER:
                return context.getString(value == AutomationRule.RINGER_SILENT
                        ? R.string.pe_rules_ringer_silent
                        : value == AutomationRule.RINGER_VIBRATE
                                ? R.string.pe_rules_ringer_vibrate
                                : R.string.pe_rules_ringer_sound);
            case AutomationRule.ACTION_MEDIA_VOLUME:
                return value == 0 ? context.getString(R.string.pe_rules_volume_mute)
                        : context.getString(R.string.pe_rules_percent, value);
            default:
                return context.getString(value != 0
                        ? R.string.pe_rules_turn_on : R.string.pe_rules_turn_off);
        }
    }

    /** A change the rule makes, as part of the summary of its row. */
    @NonNull
    private static String getDoesText(@NonNull Context context, @NonNull String action,
            int value) {
        switch (action) {
            case AutomationRule.ACTION_RINGER:
                return context.getString(value == AutomationRule.RINGER_SILENT
                        ? R.string.pe_rules_ringer_silent
                        : value == AutomationRule.RINGER_VIBRATE
                                ? R.string.pe_rules_ringer_vibrate
                                : R.string.pe_rules_does_ringer_sound);
            case AutomationRule.ACTION_MEDIA_VOLUME:
                return context.getString(R.string.pe_rules_does_volume, value);
            default:
                return context.getString(value != 0
                                ? R.string.pe_rules_does_on : R.string.pe_rules_does_off,
                        getActionName(context, action));
        }
    }

    @NonNull
    static String formatTime(@NonNull Context context, int minute) {
        final Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, minute / 60);
        calendar.set(Calendar.MINUTE, minute % 60);
        return DateFormat.getTimeFormat(context).format(calendar.getTime());
    }

    /** The days of the week in the order of the locale, as {@code Calendar.DAY_OF_WEEK}. */
    @NonNull
    static int[] getWeekOrder() {
        final int first = Calendar.getInstance().getFirstDayOfWeek();
        final int[] days = new int[7];
        for (int i = 0; i < 7; i++) {
            days[i] = (first - 1 + i) % 7 + 1;
        }
        return days;
    }

    @NonNull
    static String getDaysText(@NonNull Context context, int days) {
        days &= AutomationRule.EVERY_DAY;
        if (days == AutomationRule.EVERY_DAY) {
            return context.getString(R.string.pe_rules_days_every);
        }
        if (days == WEEKDAYS) {
            return context.getString(R.string.pe_rules_days_weekdays);
        }
        if (days == WEEKENDS) {
            return context.getString(R.string.pe_rules_days_weekends);
        }
        final String[] names = DateFormatSymbols.getInstance().getShortWeekdays();
        final List<String> chosen = new ArrayList<>();
        for (int day : getWeekOrder()) {
            if ((days & day(day)) != 0) {
                chosen.add(names[day]);
            }
        }
        return TextUtils.join(context.getString(R.string.pe_rules_list_separator), chosen);
    }
}
