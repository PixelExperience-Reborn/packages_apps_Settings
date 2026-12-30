/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.statusbar;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;

import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;

import com.android.settings.R;
import com.android.settings.system.batteryicon.PeBatteryIcon;
import com.android.settings.system.networktraffic.PeNetworkSpeedIcon;

import java.util.Map;

/**
 * The icons that lead the rows of Status bar icons: the glyph the status bar shows for the row,
 * on a rounded tile in the tonal colours of the theme (secondary container), like the icon list
 * of HyperOS in the Material colours of the device. The glyphs are read from SystemUI, the ones
 * PhoneStatusBarPolicy and the icon controllers put in the status bar, so a row looks like its
 * icon in the status bar, overlays included; a row whose glyph SystemUI lacks keeps the glyph of
 * its android:icon. The network speed row draws a speed over its unit, as the indicator does, and
 * the battery row the look chosen for the battery: SystemUI has no drawable for these two.
 */
final class PeStatusBarIconTiles {
    private static final String TAG = "PeStatusBarIconTiles";
    private static final String SYSTEMUI = "com.android.systemui";
    static final String KEY_BATTERY = "pe_battery_icon";
    static final String KEY_NETWORK_SPEED = "pe_network_traffic_enabled";

    /** Preference key: the drawable of SystemUI that the status bar shows for it. */
    private static final Map<String, String> SYSTEMUI_GLYPHS = Map.ofEntries(
            Map.entry("pe_status_bar_icon_bluetooth", "stat_sys_data_bluetooth_connected"),
            Map.entry("pe_status_bar_icon_vpn", "stat_sys_vpn_ic"),
            Map.entry("pe_status_bar_icon_hotspot", "stat_sys_hotspot"),
            Map.entry(Settings.Secure.STATUS_BAR_SHOW_MUTE_ICON, "stat_sys_ringer_silent"),
            Map.entry(Settings.Secure.STATUS_BAR_SHOW_VIBRATE_ICON, "stat_sys_ringer_vibrate"),
            Map.entry("pe_status_bar_icon_zen", "stat_sys_dnd"),
            Map.entry("pe_status_bar_icon_alarm_clock", "stat_sys_alarm"),
            Map.entry("pe_status_bar_icon_nfc", "stat_sys_nfc"),
            Map.entry("pe_status_bar_icon_headset", "stat_sys_headset"),
            Map.entry("pe_status_bar_icon_data_saver", "stat_sys_data_saver"),
            Map.entry("pe_status_bar_icon_managed_profile", "stat_sys_managed_profile_status"),
            Map.entry("pe_status_bar_icon_volte", "stat_sys_volte"),
            Map.entry("pe_status_bar_icon_airplane", "stat_sys_airplane_mode"));
    /**
     * Status bar icons that SystemUI takes from the framework: location (PrivacyType), Wi-Fi
     * (WifiIcons) and, for mobile, the full bars of the framework (SystemUI draws its own).
     */
    private static final Map<String, String> FRAMEWORK_GLYPHS = Map.of(
            "pe_status_bar_icon_location", "perm_group_location",
            "pe_status_bar_icon_wifi", "ic_wifi_signal_4",
            "pe_status_bar_icon_mobile", "ic_signal_cellular_4_4_bar");

    private PeStatusBarIconTiles() {}

    /** Gives the battery row the tile of its current look. */
    static void applyBattery(Context context, Preference preference) {
        preference.setIcon(tile(context, PeBatteryIcon.glyph(context)));
    }

    /** Gives the network speed row the tile of its current unit. */
    static void applyNetworkSpeed(Context context, Preference preference) {
        final Context systemUi = systemUiContext(context);
        preference.setIcon(tile(context, PeNetworkSpeedIcon.create(context,
                systemUi != null ? systemUi.getResources() : null)));
    }

    /** Gives every preference of {@code group} the tile of its status bar icon. */
    static void apply(Context context, PreferenceGroup group) {
        final Context systemUi = systemUiContext(context);
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            final Preference preference = group.getPreference(i);
            final Drawable glyph = glyph(context, systemUi, preference);
            if (glyph != null) {
                preference.setIcon(tile(context, glyph));
            }
        }
    }

    @Nullable
    private static Drawable glyph(Context context, @Nullable Context systemUi,
            Preference preference) {
        final String key = preference.getKey();
        Drawable glyph = null;
        if (KEY_BATTERY.equals(key)) {
            glyph = PeBatteryIcon.glyph(context);
        } else if (KEY_NETWORK_SPEED.equals(key)) {
            glyph = PeNetworkSpeedIcon.create(context,
                    systemUi != null ? systemUi.getResources() : null);
        } else if (FRAMEWORK_GLYPHS.containsKey(key)) {
            glyph = load(context, "android", FRAMEWORK_GLYPHS.get(key));
        } else if (systemUi != null && SYSTEMUI_GLYPHS.containsKey(key)) {
            glyph = load(systemUi, SYSTEMUI, SYSTEMUI_GLYPHS.get(key));
        }
        return glyph != null ? glyph : preference.getIcon();
    }

    /** The drawable {@code name} of {@code pkg}, inflated in {@code pkgContext}; null if none. */
    @Nullable
    private static Drawable load(Context pkgContext, String pkg, String name) {
        try {
            final int id = pkgContext.getResources().getIdentifier(name, "drawable", pkg);
            final Drawable drawable = id != 0 ? pkgContext.getDrawable(id) : null;
            // Some status bar icons are a glyph inset for the spacing of the status bar: the
            // glyph alone, so every tile shows its glyph at the same size.
            return drawable instanceof InsetDrawable inset && inset.getDrawable() != null
                    ? inset.getDrawable() : drawable;
        } catch (RuntimeException e) {
            Log.w(TAG, "Status bar icon " + pkg + ":" + name + " not loaded", e);
            return null;
        }
    }

    @Nullable
    private static Context systemUiContext(Context context) {
        try {
            return context.createPackageContext(SYSTEMUI, 0);
        } catch (PackageManager.NameNotFoundException e) {
            Log.w(TAG, "SystemUI not found, using the built-in icons");
            return null;
        }
    }

    /** {@code glyph} in the tonal colour, its longer side fitted to the glyph box, on a tile. */
    private static Drawable tile(Context context, Drawable glyph) {
        final Resources res = context.getResources();
        final int size = res.getDimensionPixelSize(R.dimen.pe_status_bar_icon_tile_size);
        final int box = res.getDimensionPixelSize(R.dimen.pe_status_bar_icon_glyph_size);

        final GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.RECTANGLE);
        background.setCornerRadius(res.getDimension(R.dimen.pe_status_bar_icon_tile_radius));
        background.setColor(context.getColor(R.color.pe_status_bar_icon_tile));

        final Drawable foreground = glyph.mutate();
        foreground.setTintList(ColorStateList.valueOf(context.getColor(
                R.color.pe_status_bar_icon_glyph)));
        foreground.setTintMode(PorterDuff.Mode.SRC_IN);
        int width = foreground.getIntrinsicWidth();
        int height = foreground.getIntrinsicHeight();
        if (width <= 0 || height <= 0) {
            width = height = box;
        } else {
            final float scale = (float) box / Math.max(width, height);
            width = Math.round(width * scale);
            height = Math.round(height * scale);
        }

        final LayerDrawable tile = new LayerDrawable(new Drawable[] {background, foreground});
        tile.setLayerSize(0, size, size);
        tile.setLayerSize(1, width, height);
        tile.setLayerGravity(1, Gravity.CENTER);
        return tile;
    }
}
