/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.pausepoint;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.os.Process;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.AtomicFile;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pause point state shared by the pause point screen and its settings.
 *
 * <p>Which apps pause and whether pause points are on live in {@link Settings.Secure}, where
 * the system reads them; the allowances written there let an app open without a pause for a
 * while. The rest (which pause points to use, the photo, the apps to divert to and the saved
 * reflections) only concerns Settings and stays in its private storage.
 */
public final class PePausePoint {
    private static final String TAG = "PePausePoint";

    /** Breathe slowly with an animated circle. */
    public static final String BREATHE = "breathe";
    /** See a photo the user picked, with a message. */
    public static final String REMIND = "remind";
    /** Open one of the apps the user picked instead. */
    public static final String DIVERT = "divert";
    /** Decide how long to stay; the screen comes back when the time is up. */
    public static final String PLAN = "plan";
    /** Note how one feels before opening the app. */
    public static final String REFLECT = "reflect";

    public static final List<String> TYPES =
            Collections.unmodifiableList(List.of(BREATHE, REMIND, DIVERT, PLAN, REFLECT));

    /** How long an app may open again without a pause once the user chose to open it. */
    public static final long GRACE_MILLIS = 5 * 60 * 1000L;
    /** The plans the user can pick, in minutes. */
    public static final int[] PLAN_MINUTES = {5, 15, 30};
    /** The extra time the user can take when a plan is over, in minutes. */
    public static final int EXTRA_MINUTES = 5;
    /** At most this many apps to divert to. */
    public static final int MAX_DIVERT_APPS = 4;

    private static final int MAX_REFLECTIONS = 200;
    private static final String PREFS = "pe_pause_point";
    private static final String PREF_TYPES = "types";
    private static final String PREF_DIVERT = "divert_packages";
    private static final String PREF_REMIND_MESSAGE = "remind_message";
    private static final String DIR = "pause_point";
    private static final String PHOTO_FILE = "remind_photo.jpg";
    private static final String REFLECTIONS_FILE = "reflections.json";
    private static final char LIST_SEPARATOR = ':';

    private PePausePoint() {}

    // Settings the system reads.

    public static boolean isEnabled(@NonNull Context context) {
        return Settings.Secure.getInt(context.getContentResolver(),
                Settings.Secure.PAUSE_POINT_ENABLED, 0) != 0;
    }

    public static void setEnabled(@NonNull Context context, boolean enabled) {
        Settings.Secure.putInt(context.getContentResolver(), Settings.Secure.PAUSE_POINT_ENABLED,
                enabled ? 1 : 0);
    }

    /** The apps that pause, in the order they were picked. */
    @NonNull
    public static Set<String> getPackages(@NonNull Context context) {
        return splitList(Settings.Secure.getString(context.getContentResolver(),
                Settings.Secure.PAUSE_POINT_PACKAGES));
    }

    public static void setPackages(@NonNull Context context, @NonNull Set<String> packages) {
        Settings.Secure.putString(context.getContentResolver(),
                Settings.Secure.PAUSE_POINT_PACKAGES,
                packages.isEmpty() ? null : joinList(packages));
    }

    /** Lets {@code packageName} open without a pause until {@code untilMillis}. */
    public static void allow(@NonNull Context context, @NonNull String packageName,
            long untilMillis) {
        final ContentResolver resolver = context.getContentResolver();
        final Map<String, Long> allowances = parseAllowances(Settings.Secure.getString(resolver,
                Settings.Secure.PAUSE_POINT_ALLOWANCES), System.currentTimeMillis());
        allowances.put(packageName, untilMillis);
        Settings.Secure.putString(resolver, Settings.Secure.PAUSE_POINT_ALLOWANCES,
                formatAllowances(allowances));
    }

    /** Ends the allowance of {@code packageName}, if any. */
    public static void disallow(@NonNull Context context, @NonNull String packageName) {
        final ContentResolver resolver = context.getContentResolver();
        final Map<String, Long> allowances = parseAllowances(Settings.Secure.getString(resolver,
                Settings.Secure.PAUSE_POINT_ALLOWANCES), System.currentTimeMillis());
        if (allowances.remove(packageName) != null) {
            Settings.Secure.putString(resolver, Settings.Secure.PAUSE_POINT_ALLOWANCES,
                    allowances.isEmpty() ? null : formatAllowances(allowances));
        }
    }

    /** Reads the allowances that have not ended by {@code now}. */
    @NonNull
    static Map<String, Long> parseAllowances(@Nullable String value, long now) {
        final Map<String, Long> allowances = new LinkedHashMap<>();
        for (String item : splitList(value)) {
            final int separator = item.indexOf('=');
            if (separator <= 0) {
                continue;
            }
            try {
                final long until = Long.parseLong(item.substring(separator + 1));
                if (until > now) {
                    allowances.put(item.substring(0, separator), until);
                }
            } catch (NumberFormatException e) {
                // Skip the broken entry.
            }
        }
        return allowances;
    }

    @NonNull
    static String formatAllowances(@NonNull Map<String, Long> allowances) {
        final StringBuilder value = new StringBuilder();
        for (Map.Entry<String, Long> entry : allowances.entrySet()) {
            if (value.length() > 0) {
                value.append(LIST_SEPARATOR);
            }
            value.append(entry.getKey()).append('=').append(entry.getValue());
        }
        return value.toString();
    }

    // Settings that only concern this app.

    /**
     * Settings keeps its data in device protected storage; the photo, the reflections and the
     * rest are personal, so they go to credential protected storage. Pause points only show
     * once the user unlocked.
     */
    @NonNull
    private static Context privateContext(@NonNull Context context) {
        return context.isCredentialProtectedStorage()
                ? context : context.createCredentialProtectedStorageContext();
    }

    private static SharedPreferences prefs(@NonNull Context context) {
        return privateContext(context).getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** The pause points the user chose; all of them until the user changes it. */
    @NonNull
    public static Set<String> getChosenTypes(@NonNull Context context) {
        final String value = prefs(context).getString(PREF_TYPES, null);
        if (value == null) {
            return new LinkedHashSet<>(TYPES);
        }
        final Set<String> types = splitList(value);
        types.retainAll(TYPES);
        return types;
    }

    public static void setTypeChosen(@NonNull Context context, @NonNull String type,
            boolean chosen) {
        final Set<String> types = getChosenTypes(context);
        if (chosen) {
            types.add(type);
        } else {
            types.remove(type);
        }
        // Keep the order of TYPES.
        final Set<String> ordered = new LinkedHashSet<>(TYPES);
        ordered.retainAll(types);
        prefs(context).edit().putString(PREF_TYPES, joinList(ordered)).apply();
    }

    /** The name of a pause point. */
    public static int getTitleRes(@NonNull String type) {
        switch (type) {
            case REMIND:
                return R.string.pe_pause_point_remind;
            case DIVERT:
                return R.string.pe_pause_point_divert;
            case PLAN:
                return R.string.pe_pause_point_plan;
            case REFLECT:
                return R.string.pe_pause_point_reflect;
            default:
                return R.string.pe_pause_point_breathe;
        }
    }

    /** What a pause point does. */
    public static int getSummaryRes(@NonNull String type) {
        switch (type) {
            case REMIND:
                return R.string.pe_pause_point_remind_summary;
            case DIVERT:
                return R.string.pe_pause_point_divert_summary;
            case PLAN:
                return R.string.pe_pause_point_plan_summary;
            case REFLECT:
                return R.string.pe_pause_point_reflect_summary;
            default:
                return R.string.pe_pause_point_breathe_summary;
        }
    }

    /** Whether the pause point has what it needs: a photo to remind, apps to divert to. */
    public static boolean isReady(@NonNull Context context, @NonNull String type) {
        switch (type) {
            case REMIND:
                return getRemindPhoto(context).isFile();
            case DIVERT:
                return !getDivertPackages(context).isEmpty();
            default:
                return true;
        }
    }

    /** The pause points that can show now; Breathe when none of the chosen ones can. */
    @NonNull
    public static List<String> getUsableTypes(@NonNull Context context) {
        final List<String> usable = new ArrayList<>();
        for (String type : getChosenTypes(context)) {
            if (isReady(context, type)) {
                usable.add(type);
            }
        }
        if (usable.isEmpty()) {
            usable.add(BREATHE);
        }
        return usable;
    }

    /** The apps to divert to that are still installed and can open. */
    @NonNull
    public static Set<String> getDivertPackages(@NonNull Context context) {
        final Set<String> packages = splitList(prefs(context).getString(PREF_DIVERT, null));
        packages.removeIf(name -> getLaunchIntent(context, name) == null);
        return packages;
    }

    public static void setDivertPackages(@NonNull Context context,
            @NonNull Set<String> packages) {
        prefs(context).edit().putString(PREF_DIVERT, joinList(packages)).apply();
    }

    @NonNull
    public static File getRemindPhoto(@NonNull Context context) {
        return new File(getDir(context), PHOTO_FILE);
    }

    @NonNull
    public static String getRemindMessage(@NonNull Context context) {
        final String message = prefs(context).getString(PREF_REMIND_MESSAGE, null);
        return TextUtils.isEmpty(message)
                ? context.getString(R.string.pe_pause_point_remind_default_message) : message;
    }

    @Nullable
    public static String getCustomRemindMessage(@NonNull Context context) {
        return prefs(context).getString(PREF_REMIND_MESSAGE, null);
    }

    public static void setRemindMessage(@NonNull Context context, @Nullable String message) {
        prefs(context).edit().putString(PREF_REMIND_MESSAGE,
                TextUtils.isEmpty(message) ? null : message.trim()).apply();
    }

    @NonNull
    static File getDir(@NonNull Context context) {
        final File dir = new File(privateContext(context).getFilesDir(), DIR);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            Log.w(TAG, "Cannot create " + dir);
        }
        return dir;
    }

    // Reflections.

    /** A note the user left before opening, or not opening, an app. */
    public static final class Reflection {
        public final long timeMillis;
        @NonNull public final String packageName;
        @NonNull public final List<String> feelings;
        @NonNull public final String note;
        public final boolean opened;

        Reflection(long timeMillis, @NonNull String packageName, @NonNull List<String> feelings,
                @NonNull String note, boolean opened) {
            this.timeMillis = timeMillis;
            this.packageName = packageName;
            this.feelings = feelings;
            this.note = note;
            this.opened = opened;
        }
    }

    /** The saved reflections, newest first. */
    @NonNull
    public static synchronized List<Reflection> getReflections(@NonNull Context context) {
        final List<Reflection> reflections = new ArrayList<>();
        final AtomicFile file = new AtomicFile(new File(getDir(context), REFLECTIONS_FILE));
        if (!file.exists()) {
            return reflections;
        }
        try (FileInputStream in = file.openRead()) {
            final JSONArray array = new JSONArray(new String(in.readAllBytes(),
                    StandardCharsets.UTF_8));
            for (int i = 0; i < array.length(); i++) {
                final JSONObject item = array.getJSONObject(i);
                final List<String> feelings = new ArrayList<>();
                final JSONArray names = item.optJSONArray("feelings");
                for (int j = 0; names != null && j < names.length(); j++) {
                    feelings.add(names.getString(j));
                }
                reflections.add(new Reflection(item.getLong("time"), item.getString("package"),
                        feelings, item.optString("note"), item.optBoolean("opened")));
            }
        } catch (IOException | JSONException e) {
            Log.w(TAG, "Cannot read the reflections", e);
        }
        return reflections;
    }

    /** Saves a reflection as the newest one, dropping the oldest past the limit. */
    public static synchronized void addReflection(@NonNull Context context,
            @NonNull String packageName, @NonNull List<String> feelings, @NonNull String note,
            boolean opened) {
        final List<Reflection> reflections = getReflections(context);
        reflections.add(0, new Reflection(System.currentTimeMillis(), packageName,
                new ArrayList<>(feelings), note.trim(), opened));
        while (reflections.size() > MAX_REFLECTIONS) {
            reflections.remove(reflections.size() - 1);
        }
        writeReflections(context, reflections);
    }

    public static synchronized void clearReflections(@NonNull Context context) {
        new AtomicFile(new File(getDir(context), REFLECTIONS_FILE)).delete();
    }

    private static void writeReflections(@NonNull Context context,
            @NonNull List<Reflection> reflections) {
        final AtomicFile file = new AtomicFile(new File(getDir(context), REFLECTIONS_FILE));
        FileOutputStream out = null;
        try {
            final JSONArray array = new JSONArray();
            for (Reflection reflection : reflections) {
                array.put(new JSONObject()
                        .put("time", reflection.timeMillis)
                        .put("package", reflection.packageName)
                        .put("feelings", new JSONArray(reflection.feelings))
                        .put("note", reflection.note)
                        .put("opened", reflection.opened));
            }
            out = file.startWrite();
            out.write(array.toString().getBytes(StandardCharsets.UTF_8));
            file.finishWrite(out);
        } catch (IOException | JSONException e) {
            Log.w(TAG, "Cannot save the reflections", e);
            if (out != null) {
                file.failWrite(out);
            }
        }
    }

    // Apps.

    /** The intent that opens {@code packageName} like a launcher would, or null. */
    @Nullable
    public static Intent getLaunchIntent(@NonNull Context context, @NonNull String packageName) {
        final Intent intent = context.getPackageManager().getLaunchIntentForPackage(packageName);
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        }
        return intent;
    }

    /**
     * The apps of this user that a launcher shows, one per package, sorted by name; Settings
     * itself is left out since its pause point screen cannot pause.
     */
    @NonNull
    public static List<LauncherActivityInfo> getLaunchableApps(@NonNull Context context) {
        final LauncherApps launcherApps = context.getSystemService(LauncherApps.class);
        final Map<String, LauncherActivityInfo> byPackage = new LinkedHashMap<>();
        for (LauncherActivityInfo info
                : launcherApps.getActivityList(null, Process.myUserHandle())) {
            final String packageName = info.getComponentName().getPackageName();
            if (!packageName.equals(context.getPackageName())) {
                byPackage.putIfAbsent(packageName, info);
            }
        }
        final List<LauncherActivityInfo> apps = new ArrayList<>(byPackage.values());
        final Collator collator = Collator.getInstance();
        apps.sort((a, b) -> collator.compare(String.valueOf(a.getLabel()),
                String.valueOf(b.getLabel())));
        return apps;
    }

    @NonNull
    public static CharSequence getAppLabel(@NonNull Context context,
            @NonNull String packageName) {
        try {
            return context.getPackageManager().getApplicationInfo(packageName, 0)
                    .loadLabel(context.getPackageManager());
        } catch (Exception e) {
            return packageName;
        }
    }

    /** Time {@code packageName} spent in the foreground since midnight. */
    public static long getForegroundMillisToday(@NonNull Context context,
            @NonNull String packageName) {
        final UsageStatsManager usage = context.getSystemService(UsageStatsManager.class);
        if (usage == null) {
            return 0;
        }
        final Calendar midnight = Calendar.getInstance();
        midnight.set(Calendar.HOUR_OF_DAY, 0);
        midnight.set(Calendar.MINUTE, 0);
        midnight.set(Calendar.SECOND, 0);
        midnight.set(Calendar.MILLISECOND, 0);
        final Map<String, UsageStats> stats = usage.queryAndAggregateUsageStats(
                midnight.getTimeInMillis(), System.currentTimeMillis());
        final UsageStats app = stats != null ? stats.get(packageName) : null;
        return app != null ? app.getTotalTimeInForeground() : 0;
    }

    /** Whether an activity of {@code packageName} is the one in front since {@code sinceMillis}. */
    public static boolean isInForeground(@NonNull Context context, @NonNull String packageName,
            long sinceMillis) {
        final UsageStatsManager usage = context.getSystemService(UsageStatsManager.class);
        if (usage == null) {
            return false;
        }
        final UsageEvents events = usage.queryEvents(sinceMillis, System.currentTimeMillis());
        if (events == null) {
            return false;
        }
        final UsageEvents.Event event = new UsageEvents.Event();
        boolean inFront = false;
        while (events.getNextEvent(event)) {
            switch (event.getEventType()) {
                case UsageEvents.Event.ACTIVITY_RESUMED:
                    inFront = packageName.equals(event.getPackageName());
                    break;
                case UsageEvents.Event.ACTIVITY_PAUSED:
                case UsageEvents.Event.ACTIVITY_STOPPED:
                    if (packageName.equals(event.getPackageName())) {
                        inFront = false;
                    }
                    break;
                case UsageEvents.Event.SCREEN_NON_INTERACTIVE:
                    inFront = false;
                    break;
                default:
                    break;
            }
        }
        return inFront;
    }

    // Lists.

    @NonNull
    static Set<String> splitList(@Nullable String value) {
        final Set<String> items = new LinkedHashSet<>();
        if (TextUtils.isEmpty(value)) {
            return items;
        }
        for (String item : TextUtils.split(value, String.valueOf(LIST_SEPARATOR))) {
            if (!item.trim().isEmpty()) {
                items.add(item.trim());
            }
        }
        return items;
    }

    @NonNull
    static String joinList(@NonNull Iterable<String> items) {
        return TextUtils.join(String.valueOf(LIST_SEPARATOR), items);
    }
}
