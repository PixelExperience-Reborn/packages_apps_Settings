/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.pausepoint;

import android.content.Context;

import androidx.annotation.NonNull;

import com.android.settings.R;

import java.util.Set;

/** Picks the apps that show a pause point before they open. */
public class PePausePointAppsFragment extends PePausePointAppPickerFragment {

    @Override
    protected int getIntroRes() {
        return R.string.pe_pause_point_apps_intro;
    }

    @NonNull
    @Override
    protected Set<String> getChecked(@NonNull Context context) {
        return PePausePoint.getPackages(context);
    }

    @Override
    protected boolean onCheckedChange(@NonNull Context context, @NonNull String packageName,
            boolean checked) {
        final Set<String> packages = PePausePoint.getPackages(context);
        if (checked) {
            packages.add(packageName);
        } else {
            packages.remove(packageName);
            PePausePoint.disallow(context, packageName);
            PePausePointTimeUpReceiver.cancel(context, packageName);
        }
        PePausePoint.setPackages(context, packages);
        return true;
    }
}
