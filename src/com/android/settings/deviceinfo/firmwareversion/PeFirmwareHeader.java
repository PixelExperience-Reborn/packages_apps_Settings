/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.firmwareversion;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.SystemClock;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.os.UserManager;
import android.os.storage.StorageManager;
import android.system.Os;
import android.text.BidiFormatter;
import android.text.TextUtils;
import android.text.format.Formatter;
import android.util.Log;
import android.util.Size;
import android.view.Display;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.android.internal.app.PlatLogoActivity;
import com.android.internal.os.PowerProfile;
import com.android.settings.R;
import com.android.settings.Utils;
import com.android.settings.core.BasePreferenceController;
import com.android.settingslib.DeviceInfoUtils;
import com.android.settingslib.RestrictedLockUtils;
import com.android.settingslib.RestrictedLockUtilsInternal;
import com.android.settingslib.widget.SettingsThemeHelper;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fills the Android version screen (layout/pe_firmware_header) with the values of the
 * running system: the PixelExperience card over its live background, the device card and
 * the system card. The rows of the system card show what the AOSP rows of the screen show
 * (those stay, hidden, for the search and the device state) and do what they do.
 */
public final class PeFirmwareHeader {
    private static final String TAG = "PeFirmwareHeader";

    // Set by vendor/aosp/config/branding.mk.
    private static final String PROP_VERSION = "org.pixelexperience.version.display";
    private static final String PROP_BUILD_TYPE = "org.pixelexperience.build_type";
    // Release of PixelExperience Reborn, as 1.0: the version input of the build.
    private static final String PROP_RELEASE = "org.pixelexperience.version.release";
    private static final String PROP_MAINTAINER = "org.pixelexperience.maintainer";
    // The team, org.pixelexperience.team.<n> = name|role|https link (vendor/aosp).
    private static final String PROP_TEAM = "org.pixelexperience.team.";
    private static final int[][] TEAM_VIEWS = {
        {R.id.pe_team_0, R.id.pe_team_0_name, R.id.pe_team_0_role, R.id.pe_team_0_link},
        {R.id.pe_team_1, R.id.pe_team_1_name, R.id.pe_team_1_role, R.id.pe_team_1_link},
    };
    // Memory and storage in use are refreshed while the screen is shown.
    private static final long USAGE_REFRESH_MS = 3000;
    // Set by the device tree: what the system cannot find out by itself.
    private static final String PROP_DEVICE_ALT_NAME = "org.pixelexperience.device.alt_name";
    private static final String PROP_DEVICE_SOC = "org.pixelexperience.device.soc";
    private static final String PROP_DEVICE_DISPLAY = "org.pixelexperience.device.display";
    // Diagonal in inches, as 6.67.
    private static final String PROP_DEVICE_DISPLAY_SIZE =
            "org.pixelexperience.device.display.size";
    // Megapixels of the rear cameras, main first (as 64,8,2), and of the front camera.
    private static final String PROP_DEVICE_CAMERA_REAR = "org.pixelexperience.device.camera.rear";
    private static final String PROP_DEVICE_CAMERA_FRONT =
            "org.pixelexperience.device.camera.front";
    // Highest wired charging power in watts.
    private static final String PROP_DEVICE_CHARGING = "org.pixelexperience.device.charging";

    // As SecurityPatchLevelPreferenceController.
    private static final Uri SECURITY_BULLETINS =
            Uri.parse("https://source.android.com/docs/security/bulletin/");
    // As BasebandVersionPreferenceController.
    private static final String PROP_BASEBAND = "gsm.version.baseband";
    private static final String KEY_MODULE_VERSION = "module_version";

    // PixelExperience-Reborn-v<release>_<device>-<platform version>-<date>-<time>-<build type>
    // (vendor/aosp config/branding.mk): the release follows a "v", so the first match
    // is the platform version.
    private static final Pattern PLATFORM_VERSION = Pattern.compile("-(\\d+\\.\\d+)-");
    // Retail memory sizes in GB: the kernel reports less than the installed memory
    // (about 11.4 GiB of 12 GB), and 12 GB is not a power of two.
    private static final int[] RAM_SIZES_GB = {2, 3, 4, 6, 8, 10, 12, 16, 18, 20, 24, 32};
    private static final double GIB = 1024.0 * 1024.0 * 1024.0;

    /** Long press on a row copies its value: TalkBack says so. */
    private static final View.AccessibilityDelegate COPY_ACTION = new View.AccessibilityDelegate() {
        @Override
        public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(host, info);
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    AccessibilityNodeInfo.ACTION_LONG_CLICK,
                    host.getContext().getText(android.R.string.copy)));
        }
    };

    private PeFirmwareHeader() {}

    /** Binds the values to the header; {@code root} is R.id.pe_firmware_header. */
    public static void bind(Context context, @Nullable View root) {
        if (root == null) {
            return;
        }
        // With the expressive theme the settings list insets its items by itself
        // (SettingsPreferenceGroupAdapter): the cards keep only that inset then.
        if (SettingsThemeHelper.isExpressiveTheme(root.getContext())) {
            root.setPaddingRelative(0, root.getPaddingTop(), 0, root.getPaddingBottom());
        }
        bindPixelExperience(context, root);
        bindDevice(context, root);
        bindSystem(context, root);
    }

    private static void bindPixelExperience(Context context, View root) {
        View hero = root.findViewById(R.id.pe_hero);
        if (!(hero.getBackground() instanceof PeHeroBackground)) {
            hero.setBackground(new PeHeroBackground(hero.getContext()));
        }

        String version = platformVersion(SystemProperties.get(PROP_VERSION, ""));
        setTextOrHide(root.findViewById(R.id.pe_chip_version), version.isEmpty()
                ? Build.VERSION.RELEASE_OR_PREVIEW_DISPLAY : version);
        setTextOrHide(root.findViewById(R.id.pe_chip_type),
                SystemProperties.get(PROP_BUILD_TYPE, ""));
        String release = SystemProperties.get(PROP_RELEASE, "");
        setTextOrHide(root.findViewById(R.id.pe_chip_release), release.isEmpty()
                ? "" : context.getString(R.string.pe_firmware_release_chip, release));

        bindTeam(context, root);
    }

    /**
     * Three quick taps on the Android version open the Android easter egg, as on the Android
     * version row of AOSP (FirmwareVersionDetailPreferenceController), unless fun is
     * disallowed.
     */
    private static final class EasterEgg implements View.OnClickListener {
        private static final int TAPS = 3;
        private static final long DELAY_MS = 500;
        private final long[] mHits = new long[TAPS];

        @Override
        public void onClick(View v) {
            if (Utils.isMonkeyRunning()) {
                return;
            }
            System.arraycopy(mHits, 1, mHits, 0, mHits.length - 1);
            long now = SystemClock.uptimeMillis();
            mHits[mHits.length - 1] = now;
            if (mHits[0] < now - DELAY_MS) {
                return;
            }
            Arrays.fill(mHits, 0);
            Context context = v.getContext();
            UserManager userManager = context.getSystemService(UserManager.class);
            if (userManager != null
                    && userManager.hasUserRestriction(UserManager.DISALLOW_FUN)) {
                RestrictedLockUtils.EnforcedAdmin admin =
                        RestrictedLockUtilsInternal.checkIfRestrictionEnforced(
                                context, UserManager.DISALLOW_FUN, UserHandle.myUserId());
                if (admin != null && !RestrictedLockUtilsInternal.hasBaseUserRestriction(
                        context, UserManager.DISALLOW_FUN, UserHandle.myUserId())) {
                    RestrictedLockUtils.sendShowAdminSupportDetailsIntent(context, admin);
                }
                Log.d(TAG, "Fun is disallowed");
                return;
            }
            startActivity(context, new Intent(Intent.ACTION_MAIN)
                    .setClassName("android", PlatLogoActivity.class.getName()));
        }
    }

    /** The team members: name over role, the card opens the member's link. */
    private static void bindTeam(Context context, View root) {
        List<String[]> members = new ArrayList<>();
        for (int i = 0; i < TEAM_VIEWS.length; i++) {
            String[] member = SystemProperties.get(PROP_TEAM + i, "").split("\\|", -1);
            if (member.length == 3 && !member[0].isEmpty()) {
                members.add(member);
            }
        }
        String maintainer = SystemProperties.get(PROP_MAINTAINER, "");
        if (members.isEmpty() && !maintainer.isEmpty()) {
            members.add(new String[] {maintainer, "maintainer", ""});
        }
        root.findViewById(R.id.pe_team).setVisibility(members.isEmpty() ? View.GONE : View.VISIBLE);
        for (int i = 0; i < TEAM_VIEWS.length; i++) {
            View card = root.findViewById(TEAM_VIEWS[i][0]);
            if (i >= members.size()) {
                card.setVisibility(View.GONE);
                continue;
            }
            String[] member = members.get(i);
            String url = member[2];
            boolean link = url.startsWith("https://");
            card.setVisibility(View.VISIBLE);
            ((TextView) root.findViewById(TEAM_VIEWS[i][1])).setText(member[0]);
            ((TextView) root.findViewById(TEAM_VIEWS[i][2])).setText(role(context, member[1]));
            root.findViewById(TEAM_VIEWS[i][3]).setVisibility(link ? View.VISIBLE : View.GONE);
            card.setClickable(link);
            card.setOnClickListener(link
                    ? v -> startActivity(v.getContext(),
                            new Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    : null);
            card.setContentDescription(member[0] + ", " + role(context, member[1]));
        }
    }

    /** The role of a team member, always in English (not translated). */
    @VisibleForTesting
    static CharSequence role(Context context, String role) {
        switch (role) {
            case "founder":
                return context.getText(R.string.pe_team_founder);
            case "developer":
                return context.getText(R.string.pe_team_developer);
            case "maintainer":
                return context.getText(R.string.pe_team_maintainer);
            case "tester":
                return context.getText(R.string.pe_team_tester);
            default:
                return role;
        }
    }

    private static void bindDevice(Context context, View root) {
        ((TextView) root.findViewById(R.id.pe_device_name)).setText(Build.MODEL);
        String altName = SystemProperties.get(PROP_DEVICE_ALT_NAME, "");
        setTextOrHide(root.findViewById(R.id.pe_device_summary),
                TextUtils.isEmpty(altName) ? Build.DEVICE : altName + " · " + Build.DEVICE);

        bindUsage(context, root);

        String soc = SystemProperties.get(PROP_DEVICE_SOC, "");
        if (TextUtils.isEmpty(soc) && !Build.UNKNOWN.equals(Build.SOC_MODEL)) {
            soc = (Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL).trim();
        }
        setSpec(root, R.id.pe_spec_cpu, R.drawable.pe_ic_spec_cpu, R.string.pe_firmware_cpu,
                soc, null);
        String[] display = display(context);
        setSpec(root, R.id.pe_spec_display, R.drawable.pe_ic_spec_display,
                R.string.pe_firmware_display, display[0], display[1]);
        String[] camera = camera(context);
        setSpec(root, R.id.pe_spec_camera, R.drawable.pe_ic_spec_camera,
                R.string.pe_firmware_camera, camera[0], camera[1]);
        String[] battery = battery(context);
        setSpec(root, R.id.pe_spec_battery, R.drawable.pe_ic_spec_battery,
                R.string.pe_firmware_battery, battery[0], battery[1]);
    }

    /** "17.0" of the PixelExperience version, or "" when it has no platform version. */
    @VisibleForTesting
    static String platformVersion(String version) {
        Matcher m = PLATFORM_VERSION.matcher(version);
        return m.find() ? m.group(1) : "";
    }

    /** The baseband of every SIM slot, each version once ("a,a" on dual SIM is "a"). */
    public static String distinctBaseband(@Nullable String baseband) {
        if (TextUtils.isEmpty(baseband)) {
            return baseband;
        }
        LinkedHashSet<String> versions = new LinkedHashSet<>();
        for (String v : baseband.split(",")) {
            if (!v.trim().isEmpty()) {
                versions.add(v.trim());
            }
        }
        return TextUtils.join(", ", versions);
    }

    /** The smallest retail size (GB) not below the memory the kernel reports (GiB). */
    @VisibleForTesting
    static int retailMemoryGb(long totalBytes) {
        double gb = totalBytes / GIB;
        for (int size : RAM_SIZES_GB) {
            if (gb <= size) {
                return size;
            }
        }
        return (int) Math.ceil(gb);
    }

    /** Memory and storage in use, refreshed while the header is attached. */
    private static void bindUsage(Context context, View root) {
        View ram = root.findViewById(R.id.pe_usage_ram);
        ((ImageView) ram.findViewById(R.id.pe_tile_icon)).setImageResource(
                R.drawable.pe_ic_spec_memory);
        ((TextView) ram.findViewById(R.id.pe_tile_label)).setText(R.string.pe_firmware_ram);
        View storage = root.findViewById(R.id.pe_usage_storage);
        ((ImageView) storage.findViewById(R.id.pe_tile_icon)).setImageResource(
                R.drawable.pe_ic_spec_storage);
        ((TextView) storage.findViewById(R.id.pe_tile_label)).setText(
                R.string.pe_firmware_storage);

        Runnable refresh = (Runnable) root.getTag(R.id.pe_usage_ram);
        if (refresh == null) {
            refresh = new Runnable() {
                @Override
                public void run() {
                    if (root.isAttachedToWindow()) {
                        updateUsage(context, root);
                        root.postDelayed(this, USAGE_REFRESH_MS);
                    }
                }
            };
            root.setTag(R.id.pe_usage_ram, refresh);
            final Runnable loop = refresh;
            root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View v) {
                    v.removeCallbacks(loop);
                    v.post(loop);
                }

                @Override
                public void onViewDetachedFromWindow(View v) {
                    v.removeCallbacks(loop);
                }
            });
        }
        updateUsage(context, root);
        if (root.isAttachedToWindow()) {
            root.removeCallbacks(refresh);
            root.postDelayed(refresh, USAGE_REFRESH_MS);
        }
    }

    private static void updateUsage(Context context, View root) {
        ActivityManager am = context.getSystemService(ActivityManager.class);
        long ramTotal = 0;
        long ramUsed = 0;
        if (am != null) {
            ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(info);
            ramTotal = info.totalMem;
            ramUsed = info.totalMem - info.availMem;
        }
        // Not MemoryInfo.advertisedMem: without the DDR size from the bootloader Android
        // rounds the total memory up to a power of two, and shows 16 GB for 12 GB.
        setUsage(context, root.findViewById(R.id.pe_usage_ram),
                ramTotal > 0 ? retailMemoryGb(ramTotal) * 1_000_000_000L : 0, ramUsed, ramTotal);

        // As the storage settings: the rounded size of the primary storage, and what
        // is not free on /data.
        StorageManager sm = context.getSystemService(StorageManager.class);
        long storageTotal = sm != null ? sm.getPrimaryStorageSize() : 0;
        long storageUsed = storageTotal - Environment.getDataDirectory().getFreeSpace();
        setUsage(context, root.findViewById(R.id.pe_usage_storage),
                storageTotal, storageUsed, storageTotal);
        hideEmptyRow(root.findViewById(R.id.pe_usage_ram));
    }

    /** Size, share in use with its bar and what is in use; hidden when unknown. */
    private static void setUsage(Context context, View tile, long shownTotal, long used,
            long total) {
        if (shownTotal <= 0 || total <= 0 || used < 0) {
            tile.setVisibility(View.GONE);
            return;
        }
        tile.setVisibility(View.VISIBLE);
        int permille = (int) Math.min(1000, used * 1000 / total);
        ((TextView) tile.findViewById(R.id.pe_tile_value)).setText(
                Formatter.formatShortFileSize(context, shownTotal));
        ((TextView) tile.findViewById(R.id.pe_tile_percent)).setText(context.getString(
                R.string.pe_firmware_usage_percent, Math.round(permille / 10f)));
        ((ProgressBar) tile.findViewById(R.id.pe_tile_bar)).setProgress(permille);
        ((TextView) tile.findViewById(R.id.pe_tile_detail)).setText(context.getString(
                R.string.pe_firmware_usage_used, Formatter.formatShortFileSize(context, used)));
    }

    /** Size and panel ("6.67″ AMOLED"), then resolution and refresh rate. */
    private static String[] display(Context context) {
        String size = "";
        String inches = SystemProperties.get(PROP_DEVICE_DISPLAY_SIZE, "");
        if (!inches.isEmpty()) {
            try {
                NumberFormat format = NumberFormat.getNumberInstance(locale(context));
                format.setMaximumFractionDigits(2);
                size = context.getString(R.string.pe_firmware_display_size,
                        format.format(Double.parseDouble(inches)));
            } catch (NumberFormatException e) {
                Log.w(TAG, "Bad " + PROP_DEVICE_DISPLAY_SIZE + ": " + inches);
            }
        }
        String name = join(" ", size, SystemProperties.get(PROP_DEVICE_DISPLAY, ""));

        DisplayManager dm = context.getSystemService(DisplayManager.class);
        Display display = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
        int width = 0;
        int height = 0;
        float refreshRate = 0;
        if (display != null) {
            for (Display.Mode mode : display.getSupportedModes()) {
                width = Math.max(width, mode.getPhysicalWidth());
                height = Math.max(height, mode.getPhysicalHeight());
                refreshRate = Math.max(refreshRate, mode.getRefreshRate());
            }
        }
        String resolution = width > 0 && height > 0
                ? context.getString(R.string.pe_firmware_display_resolution,
                        Math.max(width, height), Math.min(width, height))
                : "";
        String refresh = refreshRate > 0
                ? context.getString(R.string.pe_firmware_display_refresh_rate,
                        Math.round(refreshRate))
                : "";
        return name.isEmpty()
                ? new String[] {resolution, refresh}
                : new String[] {name, join(" · ", resolution, refresh)};
    }

    /** Megapixels of the rear cameras ("64 + 8 + 2 MP"), then of the front one. */
    private static String[] camera(Context context) {
        String rear = megapixels(SystemProperties.get(PROP_DEVICE_CAMERA_REAR, ""));
        int front = SystemProperties.getInt(PROP_DEVICE_CAMERA_FRONT, 0);
        if (rear.isEmpty() || front <= 0) {
            long[] sensors = largestSensors(context);
            if (rear.isEmpty() && sensors[0] > 0) {
                rear = String.valueOf(Math.round(sensors[0] / 1e6));
            }
            if (front <= 0 && sensors[1] > 0) {
                front = (int) Math.round(sensors[1] / 1e6);
            }
        }
        return new String[] {
            rear.isEmpty() ? "" : context.getString(R.string.pe_firmware_camera_value, rear),
            front > 0 ? context.getString(R.string.pe_firmware_camera_front, front) : "",
        };
    }

    /** "64 + 8 + 2" of "64,8,2"; "" when an entry is not a whole number of megapixels. */
    @VisibleForTesting
    static String megapixels(String list) {
        List<String> values = new ArrayList<>();
        for (String value : list.split(",")) {
            value = value.trim();
            if (!value.matches("[1-9]\\d{0,3}")) {
                return "";
            }
            values.add(value);
        }
        return TextUtils.join(" + ", values);
    }

    /**
     * Pixels of the largest rear and front sensors. A quad Bayer sensor gives its full
     * resolution only in the maximum resolution mode: its default pixel array is binned
     * (16 MP of a 64 MP sensor).
     */
    private static long[] largestSensors(Context context) {
        long[] pixels = new long[2];
        CameraManager cm = context.getSystemService(CameraManager.class);
        if (cm == null) {
            return pixels;
        }
        try {
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics c = cm.getCameraCharacteristics(id);
                Integer facing = c.get(CameraCharacteristics.LENS_FACING);
                Size size = c.get(
                        CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE_MAXIMUM_RESOLUTION);
                if (size == null) {
                    size = c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE);
                }
                if (facing == null || size == null) {
                    continue;
                }
                long count = (long) size.getWidth() * size.getHeight();
                if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                    pixels[0] = Math.max(pixels[0], count);
                } else if (facing == CameraCharacteristics.LENS_FACING_FRONT) {
                    pixels[1] = Math.max(pixels[1], count);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Cannot read the camera sensors", e);
        }
        return pixels;
    }

    /** Capacity, then the highest charging power. */
    private static String[] battery(Context context) {
        double capacity = new PowerProfile(context).getBatteryCapacity();
        int watts = SystemProperties.getInt(PROP_DEVICE_CHARGING, 0);
        return new String[] {
            capacity > 0
                    ? context.getString(R.string.pe_firmware_battery_value, Math.round(capacity))
                    : "",
            watts > 0 ? context.getString(R.string.pe_firmware_charging, watts) : "",
        };
    }

    /** The system card: the values of the AOSP rows of this screen, one per line. */
    private static void bindSystem(Context context, View root) {
        PackageManager pm = context.getPackageManager();

        // The Android version; three quick taps open the Android easter egg.
        setRow(root, R.id.pe_sys_android_version, R.string.pe_firmware_android_version,
                Build.VERSION.RELEASE_OR_PREVIEW_DISPLAY, null, new EasterEgg(), false);

        // The date of the security patch; opens the Android security bulletins.
        Intent bulletins = new Intent(Intent.ACTION_VIEW, SECURITY_BULLETINS);
        setRow(root, R.id.pe_sys_security_patch, R.string.pe_firmware_security_patch,
                DeviceInfoUtils.getSecurityPatch(), null,
                pm.queryIntentActivities(bulletins, 0).isEmpty() ? null : bulletins);

        // The Google Play system update; opens its versions or its updates.
        MainlineModuleVersionPreferenceController module =
                new MainlineModuleVersionPreferenceController(context, KEY_MODULE_VERSION);
        setRow(root, R.id.pe_sys_module_version, R.string.pe_firmware_google_play,
                module.getAvailabilityStatus() == BasePreferenceController.AVAILABLE
                        ? module.getSummary() : null,
                null, moduleUpdateIntent(pm));

        // The build ID; the whole build name once the row is expanded.
        setRow(root, R.id.pe_sys_build, R.string.pe_firmware_build, Build.ID,
                BidiFormatter.getInstance().unicodeWrap(Build.DISPLAY), null);

        // The modem firmware, without its build details until the row is expanded.
        String baseband = Utils.isMobileDataCapable(context) || Utils.isVoiceCapable(context)
                ? distinctBaseband(SystemProperties.get(PROP_BASEBAND,
                        context.getString(R.string.device_info_default)))
                : null;
        setRow(root, R.id.pe_sys_baseband, R.string.pe_firmware_modem,
                baseband != null ? beforeDash(baseband) : null, baseband, null);

        // The kernel version; its build and date once the row is expanded.
        setRow(root, R.id.pe_sys_kernel, R.string.pe_firmware_kernel,
                beforeDash(Os.uname().release),
                DeviceInfoUtils.getFormattedKernelVersion(context), null);
    }

    /** As MainlineModuleVersionPreferenceController#updateState, null when none. */
    @Nullable
    private static Intent moduleUpdateIntent(PackageManager pm) {
        for (Intent intent : new Intent[] {
                MainlineModuleVersionPreferenceController.MODULE_UPDATE_V2_INTENT,
                MainlineModuleVersionPreferenceController.MODULE_UPDATE_INTENT}) {
            if (pm.resolveActivity(intent, 0) != null) {
                return new Intent(intent);
            }
        }
        return null;
    }

    /** "MPSS.DE.2.0.c1" of "MPSS.DE.2.0.c1-00140-WAIPIO_GEN_PACK-1", "5.10.236" of a kernel. */
    @VisibleForTesting
    static String beforeDash(String value) {
        int dash = value.indexOf('-');
        return dash > 0 ? value.substring(0, dash) : value;
    }

    /**
     * A row of the system card, hidden without a value. With an intent the row opens it,
     * else with a longer value it shows that value under it on a tap. A long press copies
     * the longer value, or the value.
     */
    private static void setRow(View root, int rowId, int labelRes, @Nullable CharSequence value,
            @Nullable CharSequence full, @Nullable Intent intent) {
        setRow(root, rowId, labelRes, value, full,
                intent != null ? v -> startActivity(v.getContext(), intent) : null,
                intent != null);
    }

    /** As above, with a tap handled by {@code click} and a chevron when it opens a page. */
    private static void setRow(View root, int rowId, int labelRes, @Nullable CharSequence value,
            @Nullable CharSequence full, @Nullable View.OnClickListener click, boolean opens) {
        View row = root.findViewById(rowId);
        if (TextUtils.isEmpty(value)) {
            row.setVisibility(View.GONE);
            return;
        }
        row.setVisibility(View.VISIBLE);
        CharSequence label = row.getContext().getText(labelRes);
        ((TextView) row.findViewById(R.id.pe_row_label)).setText(label);
        ((TextView) row.findViewById(R.id.pe_row_value)).setText(value);
        row.findViewById(R.id.pe_row_chevron).setVisibility(opens ? View.VISIBLE : View.GONE);

        TextView fullView = row.findViewById(R.id.pe_row_full);
        boolean expandable = click == null && !TextUtils.isEmpty(full)
                && !TextUtils.equals(full, value);
        fullView.setText(full);
        if (!expandable) {
            fullView.setVisibility(View.GONE);
        }
        if (click != null) {
            row.setOnClickListener(click);
        } else if (expandable) {
            row.setOnClickListener(v -> fullView.setVisibility(
                    fullView.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        } else {
            row.setOnClickListener(null);
            row.setClickable(false);
        }
        CharSequence copied = expandable ? full : value;
        row.setOnLongClickListener(v -> {
            copy(v.getContext(), label, copied);
            return true;
        });
        row.setAccessibilityDelegate(COPY_ACTION);
    }

    /** Copies to the clipboard; the system shows that it was copied. */
    private static void copy(Context context, CharSequence label, CharSequence text) {
        ClipboardManager clipboard = context.getSystemService(ClipboardManager.class);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text));
        }
    }

    private static void startActivity(Context context, Intent intent) {
        if (!isActivity(context)) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Log.w(TAG, "Cannot open " + intent, e);
        }
    }

    private static boolean isActivity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) {
                return true;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return false;
    }

    private static Locale locale(Context context) {
        return context.getResources().getConfiguration().getLocales().get(0);
    }

    private static String join(String separator, String first, String second) {
        if (first.isEmpty()) {
            return second;
        }
        return second.isEmpty() ? first : first + separator + second;
    }

    private static void setTextOrHide(TextView view, @Nullable CharSequence text) {
        view.setText(text);
        view.setVisibility(TextUtils.isEmpty(text) ? View.GONE : View.VISIBLE);
    }

    /** A spec tile: icon, name, value and detail; hidden without a value. */
    private static void setSpec(View root, int tileId, int iconRes, int labelRes,
            @Nullable String value, @Nullable String detail) {
        View tile = root.findViewById(tileId);
        if (TextUtils.isEmpty(value)) {
            tile.setVisibility(View.GONE);
        } else {
            tile.setVisibility(View.VISIBLE);
            ((ImageView) tile.findViewById(R.id.pe_tile_icon)).setImageResource(iconRes);
            ((TextView) tile.findViewById(R.id.pe_tile_label)).setText(labelRes);
            ((TextView) tile.findViewById(R.id.pe_tile_value)).setText(value);
            setTextOrHide(tile.findViewById(R.id.pe_tile_detail), detail);
        }
        hideEmptyRow(tile);
    }

    /** Hides the row of two tiles once both of them are hidden. */
    private static void hideEmptyRow(View tile) {
        ViewGroup row = (ViewGroup) tile.getParent();
        boolean empty = true;
        for (int i = 0; i < row.getChildCount(); i++) {
            if (row.getChildAt(i).getVisibility() != View.GONE) {
                empty = false;
                break;
            }
        }
        row.setVisibility(empty ? View.GONE : View.VISIBLE);
    }
}
