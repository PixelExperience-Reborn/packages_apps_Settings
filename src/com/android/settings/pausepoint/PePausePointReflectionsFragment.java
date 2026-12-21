/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.pausepoint;

import android.app.AlertDialog;
import android.app.settings.SettingsEnums;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.format.DateUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settingslib.utils.ThreadUtils;
import com.android.settingslib.widget.FooterPreference;

import java.util.ArrayList;
import java.util.List;

/** The reflections saved on the Reflect pause point, newest first, kept on this phone only. */
public class PePausePointReflectionsFragment extends SettingsPreferenceFragment {

    private PreferenceCategory mList;
    private Preference mClear;
    private FooterPreference mEmpty;

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.MANAGE_APPLICATIONS;
    }

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState,
            @Nullable String rootKey) {
        final Context context = getPrefContext();
        final PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        setPreferenceScreen(screen);

        mList = new PreferenceCategory(context);
        mList.setKey("list");
        mList.setOrder(0);
        screen.addPreference(mList);

        mClear = new Preference(context);
        mClear.setKey("clear");
        mClear.setTitle(R.string.pe_pause_point_reflections_clear);
        mClear.setOrder(1);
        mClear.setOnPreferenceClickListener(preference -> {
            confirmClear();
            return true;
        });
        screen.addPreference(mClear);

        mEmpty = new FooterPreference(context);
        mEmpty.setKey("footer");
        mEmpty.setTitle(R.string.pe_pause_point_reflections_footer);
        mEmpty.setOrder(2);
        screen.addPreference(mEmpty);
    }

    @Override
    public void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        final Context context = getPrefContext().getApplicationContext();
        ThreadUtils.postOnBackgroundThread(() -> {
            final List<PePausePoint.Reflection> reflections =
                    PePausePoint.getReflections(context);
            ThreadUtils.postOnMainThread(() -> show(reflections));
        });
    }

    private void show(@NonNull List<PePausePoint.Reflection> reflections) {
        if (getActivity() == null) {
            return;
        }
        final Context context = getPrefContext();
        final PackageManager pm = context.getPackageManager();
        mList.removeAll();
        mList.setVisible(!reflections.isEmpty());
        mClear.setVisible(!reflections.isEmpty());
        int order = 0;
        for (PePausePoint.Reflection reflection : reflections) {
            final Preference item = new Preference(context);
            item.setKey("reflection_" + order);
            item.setOrder(order++);
            item.setSelectable(false);
            item.setPersistent(false);
            item.setTitle(feelingsText(context, reflection));
            final CharSequence when = DateUtils.formatDateTime(context, reflection.timeMillis,
                    DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME
                            | DateUtils.FORMAT_ABBREV_MONTH);
            final String label = PePausePoint.getAppLabel(context, reflection.packageName)
                    .toString();
            final String status = context.getString(reflection.opened
                    ? R.string.pe_pause_point_reflections_opened
                    : R.string.pe_pause_point_reflections_not_opened, label);
            final StringBuilder summary = new StringBuilder();
            if (!TextUtils.isEmpty(reflection.note)) {
                summary.append(reflection.note).append('\n');
            }
            summary.append(status).append(" · ").append(when);
            item.setSummary(summary.toString());
            try {
                item.setIcon(pm.getApplicationIcon(reflection.packageName));
            } catch (PackageManager.NameNotFoundException e) {
                // Uninstalled since: no icon.
            }
            mList.addPreference(item);
        }
    }

    @NonNull
    private static CharSequence feelingsText(@NonNull Context context,
            @NonNull PePausePoint.Reflection reflection) {
        final List<String> names = new ArrayList<>();
        for (String feeling : reflection.feelings) {
            for (int i = 0; i < PePausePointActivity.FEELINGS.length; i++) {
                if (PePausePointActivity.FEELINGS[i].equals(feeling)) {
                    names.add(context.getString(PePausePointActivity.FEELING_LABELS[i]));
                }
            }
        }
        return names.isEmpty() ? context.getString(R.string.pe_pause_point_reflections_note)
                : TextUtils.join(context.getString(R.string.pe_pause_point_list_separator),
                        names);
    }

    private void confirmClear() {
        new AlertDialog.Builder(getPrefContext())
                .setTitle(R.string.pe_pause_point_reflections_clear_title)
                .setMessage(R.string.pe_pause_point_reflections_clear_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.pe_pause_point_reflections_clear, (dialog, which) -> {
                    final Context context = getPrefContext().getApplicationContext();
                    ThreadUtils.postOnBackgroundThread(() -> {
                        PePausePoint.clearReflections(context);
                        ThreadUtils.postOnMainThread(this::load);
                    });
                })
                .show();
    }
}
