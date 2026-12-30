/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.batteryicon;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.provider.Settings;

import com.android.settings.R;

import java.util.List;

/**
 * The look of the battery level in the status bar, on the lock screen and in the shade: the
 * battery of the system, a ring or digits alone, and the place of the percentage. SystemUI
 * (statusbar/pipeline/battery) reads the same keys with the same defaults.
 *
 * <p>The switch of the percentage is the one Android always had, SHOW_BATTERY_PERCENT, so what the
 * user had chosen before stays; {@link #PERCENT_BESIDE_ICON} only tells where the digits are.
 */
public final class PeBatteryIcon {
    static final int STYLE_BATTERY = 0;
    static final int STYLE_RING = 1;
    static final int STYLE_PERCENT_ONLY = 2;

    static final int PERCENT_NONE = 0;
    static final int PERCENT_INSIDE = 1;
    static final int PERCENT_BESIDE = 2;

    /** Settings.Secure: one of the STYLE_ values; any other value is the battery. */
    private static final String STYLE = "pe_battery_icon_style";
    /** Settings.Secure: 1 for digits beside the icon, 0 for digits inside of it. */
    private static final String PERCENT_BESIDE_ICON = "pe_battery_percent_beside_icon";

    /** Height of a glyph that fills a tile; it is smaller if its width needs more room. */
    private static final float GLYPH_HEIGHT_DP = 24f;

    private PeBatteryIcon() {}

    /** Every setting the look depends on. */
    static List<Uri> uris() {
        return List.of(Settings.Secure.getUriFor(STYLE),
                Settings.Secure.getUriFor(PERCENT_BESIDE_ICON),
                Settings.System.getUriFor(Settings.System.SHOW_BATTERY_PERCENT));
    }

    static int style(Context context) {
        final int style = Settings.Secure.getInt(context.getContentResolver(), STYLE,
                STYLE_BATTERY);
        return style == STYLE_RING || style == STYLE_PERCENT_ONLY ? style : STYLE_BATTERY;
    }

    static void setStyle(Context context, int style) {
        Settings.Secure.putInt(context.getContentResolver(), STYLE, style);
    }

    /** Where the percentage is while there is an icon: STYLE_PERCENT_ONLY does not use it. */
    static int percent(Context context) {
        final ContentResolver resolver = context.getContentResolver();
        final boolean shownByDefault = context.getResources().getBoolean(
                com.android.internal.R.bool.config_defaultBatteryPercentageSetting);
        if (Settings.System.getInt(resolver, Settings.System.SHOW_BATTERY_PERCENT,
                shownByDefault ? 1 : 0) == 0) {
            return PERCENT_NONE;
        }
        return Settings.Secure.getInt(resolver, PERCENT_BESIDE_ICON, 0) != 0
                ? PERCENT_BESIDE : PERCENT_INSIDE;
    }

    static void setPercent(Context context, int percent) {
        final ContentResolver resolver = context.getContentResolver();
        if (percent != PERCENT_NONE) {
            // First the place, then the switch: the digits never appear in the wrong place.
            Settings.Secure.putInt(resolver, PERCENT_BESIDE_ICON,
                    percent == PERCENT_BESIDE ? 1 : 0);
        }
        Settings.System.putInt(resolver, Settings.System.SHOW_BATTERY_PERCENT,
                percent == PERCENT_NONE ? 0 : 1);
    }

    static int styleLabel(int style) {
        return switch (style) {
            case STYLE_RING -> R.string.pe_battery_icon_style_ring;
            case STYLE_PERCENT_ONLY -> R.string.pe_battery_icon_style_percent_only;
            default -> R.string.pe_battery_icon_style_battery;
        };
    }

    /**
     * The current look as a glyph for the icon tiles of the page, to be tinted. Digits beside the
     * icon are left out: together they would be too small for a tile.
     */
    public static Drawable glyph(Context context) {
        final int percent = percent(context);
        return new PeBatteryIconDrawable(context, style(context),
                percent == PERCENT_INSIDE ? PERCENT_INSIDE : PERCENT_NONE,
                PeBatteryIconDrawable.STATE_NORMAL, PeBatteryIconDrawable.SAMPLE_LEVEL,
                GLYPH_HEIGHT_DP, false /* light */);
    }

    /** The current look in words, e.g. "Ring, percentage inside". */
    static CharSequence summary(Context context) {
        final int style = style(context);
        final String label = context.getString(styleLabel(style));
        if (style == STYLE_PERCENT_ONLY) {
            return label;
        }
        return context.getString(switch (percent(context)) {
            case PERCENT_INSIDE -> R.string.pe_battery_icon_summary_inside;
            case PERCENT_BESIDE -> R.string.pe_battery_icon_summary_beside;
            default -> R.string.pe_battery_icon_summary_no_percent;
        }, label);
    }
}
