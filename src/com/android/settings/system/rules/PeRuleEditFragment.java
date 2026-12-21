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

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.app.settings.SettingsEnums;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.ArrayMap;
import android.util.Log;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settingslib.automation.AutomationRule;
import com.android.settingslib.automation.AutomationRules;
import com.android.settingslib.utils.ThreadUtils;
import com.android.settingslib.widget.FooterPreference;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.Collator;
import java.text.DateFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Makes or changes a rule: when it runs, what it changes, and whether the changes are put back
 * when it stops. A new rule is saved once it has a trigger and something to change; after that
 * every change is saved at once.
 */
public class PeRuleEditFragment extends SettingsPreferenceFragment {
    private static final String TAG = "PeRuleEditFragment";

    static final String ARG_RULE_ID = "rule_id";
    private static final String STATE_RULE = "rule";
    private static final String STATE_SAVED = "saved";
    private static final String STATE_TOUCHED = "touched";

    private static final int MAX_SSID_LENGTH = 32;

    private AutomationRule mRule;
    /** Whether the rule is in the saved list. */
    private boolean mSaved;
    /** Whether anything was chosen for a new rule. */
    private boolean mTouched;

    private Preference mTrigger;
    private Preference mWifi;
    private Preference mBluetooth;
    private Preference mStart;
    private Preference mEnd;
    private Preference mDays;
    private final Map<String, Preference> mActions = new ArrayMap<>();
    private SwitchPreferenceCompat mRestore;
    private Preference mDelete;
    private FooterPreference mHint;

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.SETTINGS_SYSTEM_CATEGORY;
    }

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState,
            @Nullable String rootKey) {
        loadRule(savedInstanceState);
        final Context context = getPrefContext();
        final PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        setPreferenceScreen(screen);

        final PreferenceCategory when = new PreferenceCategory(context);
        when.setKey("when");
        when.setTitle(R.string.pe_rules_when);
        when.setOrder(0);
        screen.addPreference(when);
        mTrigger = addRow(when, "trigger", R.string.pe_rules_trigger, this::chooseTrigger);
        mWifi = addRow(when, "wifi", R.string.pe_rules_wifi_network, this::chooseWifi);
        mBluetooth = addRow(when, "bluetooth", R.string.pe_rules_bluetooth_device,
                this::chooseBluetooth);
        mStart = addRow(when, "start", R.string.pe_rules_start, () -> pickTime(true));
        mEnd = addRow(when, "end", R.string.pe_rules_end, () -> pickTime(false));
        mDays = addRow(when, "days", R.string.pe_rules_days, this::chooseDays);

        final PreferenceCategory then = new PreferenceCategory(context);
        then.setKey("then");
        then.setTitle(R.string.pe_rules_then);
        then.setOrder(1);
        screen.addPreference(then);
        for (String action : AutomationRule.ACTIONS) {
            final Preference row = addRow(then, "action_" + action, 0,
                    () -> chooseValue(action));
            row.setTitle(PeRules.getActionName(context, action));
            mActions.put(action, row);
        }

        mRestore = new SwitchPreferenceCompat(context);
        mRestore.setKey("restore");
        mRestore.setTitle(R.string.pe_rules_restore);
        mRestore.setSummary(R.string.pe_rules_restore_summary);
        mRestore.setPersistent(false);
        mRestore.setOrder(2);
        mRestore.setOnPreferenceChangeListener((preference, value) -> {
            mRule.restore = (Boolean) value;
            changed();
            return true;
        });
        screen.addPreference(mRestore);

        mDelete = new Preference(context);
        mDelete.setKey("delete");
        mDelete.setTitle(R.string.pe_rules_delete);
        mDelete.setIcon(R.drawable.ic_delete);
        mDelete.setOrder(3);
        mDelete.setOnPreferenceClickListener(preference -> {
            confirmDelete();
            return true;
        });
        screen.addPreference(mDelete);

        mHint = new FooterPreference(context);
        mHint.setKey("hint");
        mHint.setTitle(R.string.pe_rules_hint);
        mHint.setOrder(4);
        screen.addPreference(mHint);

        update();
    }

    private void loadRule(@Nullable Bundle savedInstanceState) {
        if (savedInstanceState != null && savedInstanceState.containsKey(STATE_RULE)) {
            try {
                mRule = AutomationRule.fromJson(
                        new JSONObject(savedInstanceState.getString(STATE_RULE)));
                mSaved = savedInstanceState.getBoolean(STATE_SAVED);
                mTouched = savedInstanceState.getBoolean(STATE_TOUCHED);
                return;
            } catch (JSONException e) {
                Log.w(TAG, "Couldn't restore the rule", e);
            }
        }
        final Bundle args = getArguments();
        final String id = args != null ? args.getString(ARG_RULE_ID) : null;
        final AutomationRule saved = id != null
                ? AutomationRules.find(PeRules.load(getPrefContext()), id) : null;
        mSaved = saved != null;
        mRule = saved != null ? saved : new AutomationRule();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        try {
            outState.putString(STATE_RULE, mRule.toJson().toString());
            outState.putBoolean(STATE_SAVED, mSaved);
            outState.putBoolean(STATE_TOUCHED, mTouched);
        } catch (JSONException e) {
            Log.w(TAG, "Couldn't keep the rule", e);
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        if (!mSaved && mTouched && getActivity() != null && getActivity().isFinishing()) {
            Toast.makeText(getPrefContext(), R.string.pe_rules_not_saved, Toast.LENGTH_SHORT)
                    .show();
        }
    }

    @NonNull
    private Preference addRow(@NonNull PreferenceCategory category, @NonNull String key,
            int titleRes, @NonNull Runnable onClick) {
        final Preference row = new Preference(getPrefContext());
        row.setKey(key);
        if (titleRes != 0) {
            row.setTitle(titleRes);
        }
        row.setPersistent(false);
        row.setOrder(category.getPreferenceCount());
        row.setOnPreferenceClickListener(preference -> {
            onClick.run();
            return true;
        });
        category.addPreference(row);
        return row;
    }

    /** Saves the rule if it may be saved, and shows it. */
    private void changed() {
        mTouched = true;
        if (mSaved || mRule.isComplete()) {
            PeRules.put(getPrefContext(), mRule);
            mSaved = true;
        }
        update();
    }

    private void update() {
        final Context context = getPrefContext();
        final String trigger = mRule.trigger;
        mTrigger.setSummary(PeRules.getTriggerName(context, trigger));

        mWifi.setVisible(AutomationRule.TRIGGER_WIFI.equals(trigger));
        mWifi.setSummary(TextUtils.isEmpty(mRule.wifiSsid)
                ? context.getString(R.string.pe_rules_choose) : mRule.wifiSsid);

        mBluetooth.setVisible(AutomationRule.TRIGGER_BLUETOOTH.equals(trigger));
        mBluetooth.setSummary(!TextUtils.isEmpty(mRule.bluetoothName) ? mRule.bluetoothName
                : !TextUtils.isEmpty(mRule.bluetoothAddress) ? mRule.bluetoothAddress
                        : context.getString(R.string.pe_rules_choose));

        final boolean schedule = AutomationRule.TRIGGER_SCHEDULE.equals(trigger);
        mStart.setVisible(schedule);
        mEnd.setVisible(schedule);
        mDays.setVisible(schedule);
        mStart.setSummary(PeRules.formatTime(context, mRule.startMinute));
        final String end = PeRules.formatTime(context, mRule.endMinute);
        mEnd.setSummary(mRule.endMinute <= mRule.startMinute
                ? context.getString(R.string.pe_rules_end_next_day, end) : end);
        mDays.setSummary(PeRules.getDaysText(context, mRule.days));

        for (Map.Entry<String, Preference> row : mActions.entrySet()) {
            row.getValue().setSummary(PeRules.getChoiceText(context, row.getKey(),
                    mRule.actions.get(row.getKey())));
        }
        mRestore.setChecked(mRule.restore);
        mDelete.setVisible(mSaved);
        mHint.setVisible(!mRule.isComplete());
    }

    private void chooseTrigger() {
        final Context context = getPrefContext();
        final List<String> triggers = AutomationRule.TRIGGERS;
        final CharSequence[] names = new CharSequence[triggers.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = PeRules.getTriggerName(context, triggers.get(i));
        }
        new AlertDialog.Builder(context)
                .setTitle(R.string.pe_rules_trigger)
                .setSingleChoiceItems(names, triggers.indexOf(mRule.trigger), (dialog, which) -> {
                    dialog.dismiss();
                    final String trigger = triggers.get(which);
                    if (trigger.equals(mRule.trigger)) {
                        return;
                    }
                    mRule.trigger = trigger;
                    changed();
                    if (AutomationRule.TRIGGER_WIFI.equals(trigger)
                            && TextUtils.isEmpty(mRule.wifiSsid)) {
                        chooseWifi();
                    } else if (AutomationRule.TRIGGER_BLUETOOTH.equals(trigger)
                            && TextUtils.isEmpty(mRule.bluetoothAddress)) {
                        chooseBluetooth();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void chooseWifi() {
        final Context context = getPrefContext().getApplicationContext();
        ThreadUtils.postOnBackgroundThread(() -> {
            final List<String> networks = getWifiNetworks(context);
            ThreadUtils.postOnMainThread(() -> showWifiNetworks(networks));
        });
    }

    /** The saved networks, the connected one first. */
    @SuppressWarnings("deprecation")
    @NonNull
    private static List<String> getWifiNetworks(@NonNull Context context) {
        final List<String> networks = new ArrayList<>();
        final WifiManager wifiManager = context.getSystemService(WifiManager.class);
        if (wifiManager == null) {
            return networks;
        }
        try {
            final List<WifiConfiguration> configs = wifiManager.getConfiguredNetworks();
            for (WifiConfiguration config : configs) {
                final String ssid = AutomationRule.normalizeSsid(config.SSID);
                if (ssid != null && !networks.contains(ssid)) {
                    networks.add(ssid);
                }
            }
            networks.sort(Collator.getInstance());
            final WifiInfo info = wifiManager.getConnectionInfo();
            final String connected = info != null
                    ? AutomationRule.normalizeSsid(info.getSSID()) : null;
            if (connected != null) {
                networks.remove(connected);
                networks.add(0, connected);
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Couldn't read the Wi-Fi networks", e);
        }
        return networks;
    }

    private void showWifiNetworks(@NonNull List<String> networks) {
        if (getActivity() == null) {
            return;
        }
        final CharSequence[] items = new CharSequence[networks.size() + 1];
        for (int i = 0; i < networks.size(); i++) {
            items[i] = networks.get(i);
        }
        items[networks.size()] = getString(R.string.pe_rules_wifi_enter);
        new AlertDialog.Builder(getPrefContext())
                .setTitle(R.string.pe_rules_wifi_network)
                .setSingleChoiceItems(items, networks.indexOf(mRule.wifiSsid),
                        (dialog, which) -> {
                            dialog.dismiss();
                            if (which == networks.size()) {
                                enterWifiName();
                                return;
                            }
                            mRule.wifiSsid = networks.get(which);
                            changed();
                        })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void enterWifiName() {
        final Context context = getPrefContext();
        final EditText name = new EditText(context);
        name.setSingleLine(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        name.setHint(R.string.pe_rules_wifi_name_hint);
        name.setFilters(new InputFilter[] {new InputFilter.LengthFilter(MAX_SSID_LENGTH)});
        if (!TextUtils.isEmpty(mRule.wifiSsid)) {
            name.setText(mRule.wifiSsid);
            name.setSelection(name.length());
        }
        final FrameLayout frame = new FrameLayout(context);
        final int padding = context.getResources().getDimensionPixelSize(
                R.dimen.pe_rules_dialog_padding);
        frame.setPadding(padding, padding / 2, padding, 0);
        frame.addView(name);
        new AlertDialog.Builder(context)
                .setTitle(R.string.pe_rules_wifi_enter)
                .setView(frame)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    final String ssid = name.getText().toString();
                    if (!TextUtils.isEmpty(ssid.trim())) {
                        mRule.wifiSsid = ssid;
                        changed();
                    }
                })
                .show();
    }

    private void chooseBluetooth() {
        final Context context = getPrefContext();
        final List<BluetoothDevice> devices = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        try {
            final BluetoothManager manager = context.getSystemService(BluetoothManager.class);
            final BluetoothAdapter adapter = manager != null ? manager.getAdapter() : null;
            final Set<BluetoothDevice> bonded = adapter != null ? adapter.getBondedDevices()
                    : null;
            if (bonded != null) {
                devices.addAll(bonded);
            }
            final Collator collator = Collator.getInstance();
            devices.sort((a, b) -> collator.compare(deviceName(a), deviceName(b)));
            for (BluetoothDevice device : devices) {
                names.add(deviceName(device));
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Couldn't read the Bluetooth devices", e);
        }
        if (devices.isEmpty()) {
            new AlertDialog.Builder(context)
                    .setTitle(R.string.pe_rules_bluetooth_device)
                    .setMessage(R.string.pe_rules_bluetooth_none)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        int checked = -1;
        for (int i = 0; i < devices.size(); i++) {
            if (devices.get(i).getAddress().equalsIgnoreCase(mRule.bluetoothAddress)) {
                checked = i;
            }
        }
        new AlertDialog.Builder(context)
                .setTitle(R.string.pe_rules_bluetooth_device)
                .setSingleChoiceItems(names.toArray(new CharSequence[0]), checked,
                        (dialog, which) -> {
                            dialog.dismiss();
                            mRule.bluetoothAddress = devices.get(which).getAddress();
                            mRule.bluetoothName = names.get(which);
                            changed();
                        })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @NonNull
    private static String deviceName(@NonNull BluetoothDevice device) {
        String name = device.getAlias();
        if (TextUtils.isEmpty(name)) {
            name = device.getName();
        }
        return TextUtils.isEmpty(name) ? device.getAddress() : name;
    }

    private void pickTime(boolean start) {
        final int minute = start ? mRule.startMinute : mRule.endMinute;
        new TimePickerDialog(getPrefContext(), (view, hourOfDay, minuteOfHour) -> {
            if (start) {
                mRule.startMinute = hourOfDay * 60 + minuteOfHour;
            } else {
                mRule.endMinute = hourOfDay * 60 + minuteOfHour;
            }
            changed();
        }, minute / 60, minute % 60, DateFormat.is24HourFormat(getPrefContext())).show();
    }

    private void chooseDays() {
        final int[] order = PeRules.getWeekOrder();
        final String[] weekdays = DateFormatSymbols.getInstance().getWeekdays();
        final CharSequence[] names = new CharSequence[order.length];
        final boolean[] checked = new boolean[order.length];
        for (int i = 0; i < order.length; i++) {
            names[i] = weekdays[order[i]];
            checked[i] = (mRule.days & PeRules.day(order[i])) != 0;
        }
        new AlertDialog.Builder(getPrefContext())
                .setTitle(R.string.pe_rules_days)
                .setMultiChoiceItems(names, checked,
                        (dialog, which, isChecked) -> checked[which] = isChecked)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    int days = 0;
                    for (int i = 0; i < order.length; i++) {
                        if (checked[i]) {
                            days |= PeRules.day(order[i]);
                        }
                    }
                    if (days == 0) {
                        Toast.makeText(getPrefContext(), R.string.pe_rules_days_none,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    mRule.days = days;
                    changed();
                })
                .show();
    }

    private void chooseValue(@NonNull String action) {
        final Context context = getPrefContext();
        final List<Integer> choices = PeRules.getChoices(context, action);
        final Integer current = mRule.actions.get(action);
        if (!choices.contains(current)) {
            // A value made elsewhere, such as 40% media volume: keep it on offer.
            choices.add(1, current);
        }
        final CharSequence[] names = new CharSequence[choices.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = PeRules.getChoiceText(context, action, choices.get(i));
        }
        new AlertDialog.Builder(context)
                .setTitle(PeRules.getActionName(context, action))
                .setSingleChoiceItems(names, choices.indexOf(current), (dialog, which) -> {
                    dialog.dismiss();
                    mRule.setAction(action, choices.get(which));
                    changed();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(getPrefContext())
                .setTitle(R.string.pe_rules_delete_title)
                .setMessage(R.string.pe_rules_delete_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.pe_rules_delete, (dialog, which) -> {
                    PeRules.remove(getPrefContext(), mRule.id);
                    mSaved = false;
                    mTouched = false;
                    finish();
                })
                .show();
    }
}
