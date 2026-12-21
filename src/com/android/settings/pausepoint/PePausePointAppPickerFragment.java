/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.pausepoint;

import android.app.settings.SettingsEnums;
import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.PreferenceScreen;

import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.widget.AppCheckBoxPreference;
import com.android.settingslib.utils.ThreadUtils;
import com.android.settingslib.widget.FooterPreference;
import com.android.settingslib.widget.TopIntroPreference;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** A list of the apps a launcher shows, each with a check box. */
public abstract class PePausePointAppPickerFragment extends SettingsPreferenceFragment {

    private static final class App {
        final String packageName;
        final CharSequence label;
        final Drawable icon;

        App(String packageName, CharSequence label, Drawable icon) {
            this.packageName = packageName;
            this.label = label;
            this.icon = icon;
        }
    }

    private boolean mLoaded;

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.MANAGE_APPLICATIONS;
    }

    /** The text above the list. */
    protected abstract int getIntroRes();

    /** The text below the list, or 0. */
    protected int getFooterRes() {
        return 0;
    }

    /** The apps checked now. */
    @NonNull
    protected abstract Set<String> getChecked(@NonNull Context context);

    /** Whether to list {@code packageName} at all. */
    protected boolean isListed(@NonNull Context context, @NonNull String packageName) {
        return true;
    }

    /** Checks or unchecks an app; returns false to keep the box as it was. */
    protected abstract boolean onCheckedChange(@NonNull Context context,
            @NonNull String packageName, boolean checked);

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState,
            @Nullable String rootKey) {
        final PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(
                getPrefContext());
        final TopIntroPreference intro = new TopIntroPreference(getPrefContext());
        intro.setKey("intro");
        intro.setTitle(getIntroRes());
        intro.setOrder(-1);
        screen.addPreference(intro);
        setPreferenceScreen(screen);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mLoaded) {
            refreshChecks();
            return;
        }
        final Context context = getPrefContext().getApplicationContext();
        ThreadUtils.postOnBackgroundThread(() -> {
            final List<App> apps = new ArrayList<>();
            for (LauncherActivityInfo info : PePausePoint.getLaunchableApps(context)) {
                final String packageName = info.getComponentName().getPackageName();
                if (isListed(context, packageName)) {
                    apps.add(new App(packageName, info.getLabel(), info.getBadgedIcon(0)));
                }
            }
            ThreadUtils.postOnMainThread(() -> showApps(apps));
        });
    }

    private void showApps(@NonNull List<App> apps) {
        if (getActivity() == null || getPreferenceScreen() == null) {
            return;
        }
        mLoaded = true;
        final PreferenceScreen screen = getPreferenceScreen();
        final Set<String> checked = getChecked(getPrefContext());
        int order = 0;
        for (App app : apps) {
            final AppCheckBoxPreference preference = new AppCheckBoxPreference(getPrefContext());
            preference.setKey(app.packageName);
            preference.setTitle(app.label);
            preference.setIcon(app.icon);
            preference.setPersistent(false);
            preference.setOrder(order++);
            preference.setChecked(checked.contains(app.packageName));
            preference.setOnPreferenceChangeListener((pref, value) -> onCheckedChange(
                    getPrefContext(), app.packageName, (Boolean) value));
            screen.addPreference(preference);
        }
        if (getFooterRes() != 0) {
            final FooterPreference footer = new FooterPreference(getPrefContext());
            footer.setKey("footer");
            footer.setTitle(getFooterRes());
            footer.setOrder(order);
            screen.addPreference(footer);
        }
    }

    private void refreshChecks() {
        final PreferenceScreen screen = getPreferenceScreen();
        final Set<String> checked = getChecked(getPrefContext());
        for (int i = 0; i < screen.getPreferenceCount(); i++) {
            if (screen.getPreference(i) instanceof AppCheckBoxPreference) {
                final AppCheckBoxPreference preference =
                        (AppCheckBoxPreference) screen.getPreference(i);
                preference.setChecked(checked.contains(preference.getKey()));
            }
        }
    }
}
