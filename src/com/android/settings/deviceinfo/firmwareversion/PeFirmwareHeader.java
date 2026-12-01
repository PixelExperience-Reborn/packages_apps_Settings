/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.firmwareversion;

import android.app.ActivityManager;
import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.SystemProperties;
import android.os.storage.StorageManager;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.format.Formatter;
import android.util.Log;
import android.util.Size;
import android.view.Display;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.android.internal.os.PowerProfile;
import com.android.settings.R;

import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fills the PixelExperience card and the device card at the top of the Android version
 * screen (layout/pe_firmware_header) with the values of the running system.
 */
public final class PeFirmwareHeader {
    private static final String TAG = "PeFirmwareHeader";

    // Set by vendor/aosp/config/branding.mk.
    private static final String PROP_VERSION = "org.pixelexperience.version.display";
    private static final String PROP_BUILD_TYPE = "org.pixelexperience.build_type";
    private static final String PROP_BUILD_DATE_UTC = "org.pixelexperience.build_date_utc";
    private static final String PROP_MAINTAINER = "org.pixelexperience.maintainer";
    // Set by the device tree: what the system cannot find out by itself.
    private static final String PROP_DEVICE_ALT_NAME = "org.pixelexperience.device.alt_name";
    private static final String PROP_DEVICE_SOC = "org.pixelexperience.device.soc";
    private static final String PROP_DEVICE_DISPLAY = "org.pixelexperience.device.display";

    // PixelExperience_<device>-<platform version>-<date>-<time>-<build type>
    private static final Pattern PLATFORM_VERSION = Pattern.compile("-(\\d+\\.\\d+)-");
    // Retail memory sizes in GB: the kernel reports less than the installed memory
    // (about 11.4 GiB of 12 GB), and 12 GB is not a power of two.
    private static final int[] RAM_SIZES_GB = {2, 3, 4, 6, 8, 10, 12, 16, 18, 20, 24, 32};
    private static final double GIB = 1024.0 * 1024.0 * 1024.0;

    private PeFirmwareHeader() {}

    /** Binds the values to the header; {@code root} is R.id.pe_firmware_header. */
    public static void bind(Context context, @Nullable View root) {
        if (root == null) {
            return;
        }
        bindPixelExperience(context, root);
        bindDevice(context, root);
    }

    private static void bindPixelExperience(Context context, View root) {
        setTextOrHide(root, R.id.pe_chip_version,
                platformVersion(SystemProperties.get(PROP_VERSION, "")));
        setTextOrHide(root, R.id.pe_chip_type, SystemProperties.get(PROP_BUILD_TYPE, ""));
        setTextOrHide(root, R.id.pe_chip_android, context.getString(
                R.string.pe_firmware_android_chip, Build.VERSION.RELEASE_OR_PREVIEW_DISPLAY));

        // Only the build date: the security updates are rows of the screen below.
        long buildDate = SystemProperties.getLong(PROP_BUILD_DATE_UTC, 0);
        setTextOrHide(root, R.id.pe_meta, buildDate > 0
                ? context.getString(R.string.pe_firmware_build_date,
                        formatDate(new Date(buildDate * 1000L)))
                : "");

        String maintainer = SystemProperties.get(PROP_MAINTAINER, "");
        View row = root.findViewById(R.id.pe_maintainer);
        if (TextUtils.isEmpty(maintainer)) {
            row.setVisibility(View.GONE);
        } else {
            row.setVisibility(View.VISIBLE);
            ((TextView) root.findViewById(R.id.pe_maintainer_name)).setText(maintainer);
            ((TextView) root.findViewById(R.id.pe_maintainer_avatar)).setText(
                    initials(maintainer));
        }
    }

    private static void bindDevice(Context context, View root) {
        ((TextView) root.findViewById(R.id.pe_device_name)).setText(Build.MODEL);
        String altName = SystemProperties.get(PROP_DEVICE_ALT_NAME, "");
        setTextOrHide(root, R.id.pe_device_summary,
                TextUtils.isEmpty(altName) ? Build.DEVICE : altName + " · " + Build.DEVICE);

        String soc = SystemProperties.get(PROP_DEVICE_SOC, "");
        if (TextUtils.isEmpty(soc) && !Build.UNKNOWN.equals(Build.SOC_MODEL)) {
            soc = (Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL).trim();
        }
        setSpec(root, R.id.pe_spec_cpu, R.id.pe_spec_cpu_value, soc);
        setSpec(root, R.id.pe_spec_ram, R.id.pe_spec_ram_value, memory(context));
        setSpec(root, R.id.pe_spec_storage, R.id.pe_spec_storage_value, storage(context));
        setSpec(root, R.id.pe_spec_display, R.id.pe_spec_display_value, display(context));
        setSpec(root, R.id.pe_spec_battery, R.id.pe_spec_battery_value, battery(context));
        setSpec(root, R.id.pe_spec_camera, R.id.pe_spec_camera_value, camera(context));
    }

    /** "17.0" of the PixelExperience version, or "" when it has no platform version. */
    @VisibleForTesting
    static String platformVersion(String version) {
        Matcher m = PLATFORM_VERSION.matcher(version);
        return m.find() ? m.group(1) : "";
    }

    /** Up to two letters or digits of the maintainer name, for the avatar. */
    @VisibleForTesting
    static String initials(String name) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length() && sb.length() < 2; i++) {
            char c = name.charAt(i);
            if (Character.isLetter(c)) {
                sb.append(Character.toUpperCase(c));
            }
        }
        return sb.length() > 0 ? sb.toString() : name.substring(0, Math.min(2, name.length()));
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

    private static String memory(Context context) {
        ActivityManager am = context.getSystemService(ActivityManager.class);
        if (am == null) {
            return "";
        }
        // Not MemoryInfo.advertisedMem: without the DDR size from the bootloader Android
        // rounds the total memory up to a power of two, and shows 16 GB for 12 GB.
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(info);
        return info.totalMem > 0
                ? Formatter.formatShortFileSize(context,
                        retailMemoryGb(info.totalMem) * 1_000_000_000L)
                : "";
    }

    private static String storage(Context context) {
        StorageManager sm = context.getSystemService(StorageManager.class);
        if (sm == null) {
            return "";
        }
        long bytes = sm.getPrimaryStorageSize();
        return bytes > 0 ? Formatter.formatShortFileSize(context, bytes) : "";
    }

    private static String display(Context context) {
        DisplayManager dm = context.getSystemService(DisplayManager.class);
        Display display = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
        if (display == null) {
            return "";
        }
        int width = 0;
        int height = 0;
        float refreshRate = 0;
        for (Display.Mode mode : display.getSupportedModes()) {
            width = Math.max(width, mode.getPhysicalWidth());
            height = Math.max(height, mode.getPhysicalHeight());
            refreshRate = Math.max(refreshRate, mode.getRefreshRate());
        }
        if (width == 0 || height == 0) {
            return "";
        }
        String resolution = context.getString(R.string.pe_firmware_display_resolution,
                Math.max(width, height), Math.min(width, height));
        String refresh = context.getString(R.string.pe_firmware_display_refresh_rate,
                Math.round(refreshRate));
        String panel = SystemProperties.get(PROP_DEVICE_DISPLAY, "");
        return resolution + "\n" + (TextUtils.isEmpty(panel) ? refresh : refresh + " · " + panel);
    }

    private static String battery(Context context) {
        double capacity = new PowerProfile(context).getBatteryCapacity();
        return capacity > 0
                ? context.getString(R.string.pe_firmware_battery_value, Math.round(capacity))
                : "";
    }

    /** Resolution of the largest rear camera sensor. */
    private static String camera(Context context) {
        CameraManager cm = context.getSystemService(CameraManager.class);
        if (cm == null) {
            return "";
        }
        long pixels = 0;
        try {
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics c = cm.getCameraCharacteristics(id);
                Integer facing = c.get(CameraCharacteristics.LENS_FACING);
                Size size = c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK
                        && size != null) {
                    pixels = Math.max(pixels, (long) size.getWidth() * size.getHeight());
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Cannot read the camera sensors", e);
        }
        return pixels > 0
                ? context.getString(R.string.pe_firmware_camera_value,
                        (int) Math.round(pixels / 1e6))
                : "";
    }

    private static String formatDate(Date date) {
        String pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "dMMMMyyyy");
        return DateFormat.format(pattern, date).toString();
    }

    private static void setTextOrHide(View root, int id, @Nullable CharSequence text) {
        TextView view = root.findViewById(id);
        view.setText(text);
        view.setVisibility(TextUtils.isEmpty(text) ? View.GONE : View.VISIBLE);
    }

    private static void setSpec(View root, int tileId, int valueId, @Nullable String value) {
        ((TextView) root.findViewById(valueId)).setText(value);
        root.findViewById(tileId).setVisibility(
                TextUtils.isEmpty(value) ? View.GONE : View.VISIBLE);
    }
}
