/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.pausepoint;

import android.content.Context;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.android.settings.R;

import java.util.Set;

/**
 * Picks the apps the Divert pause point offers instead; the apps that pause themselves are
 * left out.
 */
public class PePausePointDivertFragment extends PePausePointAppPickerFragment {

    @Override
    protected int getIntroRes() {
        return R.string.pe_pause_point_divert_intro;
    }

    @Override
    protected int getFooterRes() {
        return R.string.pe_pause_point_divert_footer;
    }

    @NonNull
    @Override
    protected Set<String> getChecked(@NonNull Context context) {
        return PePausePoint.getDivertPackages(context);
    }

    @Override
    protected boolean isListed(@NonNull Context context, @NonNull String packageName) {
        return !PePausePoint.getPackages(context).contains(packageName);
    }

    @Override
    protected boolean onCheckedChange(@NonNull Context context, @NonNull String packageName,
            boolean checked) {
        final Set<String> packages = PePausePoint.getDivertPackages(context);
        if (checked) {
            if (packages.size() >= PePausePoint.MAX_DIVERT_APPS) {
                Toast.makeText(context, context.getResources().getQuantityString(
                        R.plurals.pe_pause_point_divert_max, PePausePoint.MAX_DIVERT_APPS,
                        PePausePoint.MAX_DIVERT_APPS), Toast.LENGTH_SHORT).show();
                return false;
            }
            packages.add(packageName);
        } else {
            packages.remove(packageName);
        }
        PePausePoint.setDivertPackages(context, packages);
        return true;
    }
}
