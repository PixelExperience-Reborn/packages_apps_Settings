/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.pausepoint;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;

/**
 * Brings the pause point back over an app when the time the user planned for it is up, as long
 * as the app is still the one in front and pause points are still on for it.
 */
public class PePausePointTimeUpReceiver extends BroadcastReceiver {
    private static final String TAG = "PePausePointTimeUp";

    private static final String ACTION_TIME_UP = "com.android.settings.pausepoint.TIME_UP";
    private static final String EXTRA_MINUTES = "minutes";
    private static final String EXTRA_SINCE = "since";

    /** Asks for the pause point over {@code packageName} in {@code minutes} from {@code now}. */
    static void schedule(@NonNull Context context, @NonNull String packageName, int minutes,
            long now) {
        final AlarmManager alarms = context.getSystemService(AlarmManager.class);
        final PendingIntent operation = pendingIntent(context, packageName, minutes, now);
        final long when = now + minutes * 60_000L;
        // Nothing needs to wake the device: the screen only matters while the user is on it.
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExact(AlarmManager.RTC, when, operation);
        } else {
            alarms.setWindow(AlarmManager.RTC, when, 60_000L, operation);
        }
    }

    static void cancel(@NonNull Context context, @NonNull String packageName) {
        context.getSystemService(AlarmManager.class).cancel(
                pendingIntent(context, packageName, 0, 0));
    }

    @NonNull
    private static PendingIntent pendingIntent(@NonNull Context context,
            @NonNull String packageName, int minutes, long since) {
        final Intent intent = new Intent(ACTION_TIME_UP)
                .setClass(context, PePausePointTimeUpReceiver.class)
                // One alarm per app: the data tells them apart, the extras do not.
                .setData(Uri.fromParts("package", packageName, null))
                .putExtra(EXTRA_MINUTES, minutes)
                .putExtra(EXTRA_SINCE, since);
        return PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @Override
    public void onReceive(@NonNull Context context, @NonNull Intent intent) {
        if (!ACTION_TIME_UP.equals(intent.getAction()) || intent.getData() == null) {
            return;
        }
        final String packageName = intent.getData().getSchemeSpecificPart();
        final int minutes = intent.getIntExtra(EXTRA_MINUTES, 0);
        final long since = intent.getLongExtra(EXTRA_SINCE, 0);
        if (TextUtils.isEmpty(packageName) || minutes <= 0) {
            return;
        }
        final PendingResult result = goAsync();
        new Thread(() -> {
            try {
                if (PePausePoint.isEnabled(context)
                        && PePausePoint.getPackages(context).contains(packageName)
                        && PePausePoint.isInForeground(context, packageName, since)) {
                    context.startActivity(new Intent(context, PePausePointActivity.class)
                            .putExtra(Intent.EXTRA_PACKAGE_NAME, packageName)
                            .putExtra(PePausePointActivity.EXTRA_TIME_UP_MINUTES, minutes)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                    | Intent.FLAG_ACTIVITY_CLEAR_TASK
                                    | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS));
                }
            } catch (RuntimeException e) {
                Log.w(TAG, "Cannot show the pause point for " + packageName, e);
            } finally {
                result.finish();
            }
        }, TAG).start();
    }
}
