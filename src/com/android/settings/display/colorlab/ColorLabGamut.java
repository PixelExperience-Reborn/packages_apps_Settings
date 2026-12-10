/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.colorlab;

import static android.hardware.display.ColorDisplayManager.COLOR_MODE_AUTOMATIC;
import static android.hardware.display.ColorDisplayManager.COLOR_MODE_BOOSTED;
import static android.hardware.display.ColorDisplayManager.COLOR_MODE_NATURAL;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Color;

/**
 * Chromaticity data the color screen draws: the spectral locus, the gamuts of the color modes
 * and the colors of white points, all in CIE 1931 xy.
 */
public final class ColorLabGamut {

    /** What the display shows in a color mode, as the gamut diagram draws it. */
    public enum Kind {
        /** Content mapped to sRGB, wide-gamut content to DCI-P3. */
        MANAGED,
        /** As {@link #MANAGED}, with more saturation. */
        BOOSTED,
        /** The panel's own primaries, no mapping. */
        NATIVE,
    }

    /** CIE 1931 2° spectral locus from 380 to 700 nm. */
    static final float[][] SPECTRAL_LOCUS = {
            {0.1741f, 0.0050f}, {0.1714f, 0.0051f}, {0.1644f, 0.0109f}, {0.1566f, 0.0177f},
            {0.1440f, 0.0297f}, {0.1241f, 0.0578f}, {0.1096f, 0.0868f}, {0.0913f, 0.1327f},
            {0.0687f, 0.2007f}, {0.0454f, 0.2950f}, {0.0235f, 0.4127f}, {0.0082f, 0.5384f},
            {0.0039f, 0.6548f}, {0.0139f, 0.7502f}, {0.0389f, 0.8120f}, {0.0743f, 0.8338f},
            {0.1142f, 0.8262f}, {0.1547f, 0.8059f}, {0.1929f, 0.7816f}, {0.2296f, 0.7543f},
            {0.2658f, 0.7243f}, {0.3016f, 0.6923f}, {0.3373f, 0.6589f}, {0.3731f, 0.6245f},
            {0.4087f, 0.5896f}, {0.4441f, 0.5547f}, {0.4788f, 0.5202f}, {0.5125f, 0.4866f},
            {0.5448f, 0.4544f}, {0.5752f, 0.4242f}, {0.6029f, 0.3965f}, {0.6270f, 0.3725f},
            {0.6658f, 0.3340f}, {0.6915f, 0.3083f}, {0.7079f, 0.2920f}, {0.7190f, 0.2809f},
            {0.7260f, 0.2740f}, {0.7347f, 0.2653f},
    };

    /** Red, green and blue primaries of sRGB. */
    public static final float[] SRGB = {0.64f, 0.33f, 0.30f, 0.60f, 0.15f, 0.06f};
    /** Red, green and blue primaries of DCI-P3 (Display P3). */
    public static final float[] DISPLAY_P3 = {0.68f, 0.32f, 0.265f, 0.69f, 0.15f, 0.06f};

    private ColorLabGamut() {
    }

    /** Returns how the diagram shows {@code colorMode}. */
    public static Kind getKind(Context context, int colorMode) {
        for (int mode : context.getResources().getIntArray(
                com.android.internal.R.array.config_displayCalibrationNativeColorModes)) {
            if (mode == colorMode) {
                return Kind.NATIVE;
            }
        }
        if (colorMode == COLOR_MODE_BOOSTED) {
            return Kind.BOOSTED;
        }
        return Kind.MANAGED;
    }

    /** Whether the mode has a description of its own; vendor modes other than native do not. */
    public static boolean isDescribed(Context context, int colorMode) {
        return colorMode == COLOR_MODE_NATURAL || colorMode == COLOR_MODE_BOOSTED
                || colorMode == COLOR_MODE_AUTOMATIC || getKind(context, colorMode) == Kind.NATIVE;
    }

    /**
     * Returns the xy primaries of the panel, from the XYZ values the framework uses for the
     * white balance of native modes, or {@code null} if they are malformed.
     */
    public static float[] getPanelPrimaries(Context context) {
        final Resources res = context.getResources();
        final String[] values = res.getStringArray(
                com.android.internal.R.array.config_displayWhiteBalanceDisplayPrimaries);
        if (values == null || values.length != 12) {
            return null;
        }
        final float[] xy = new float[6];
        try {
            for (int i = 0; i < 3; i++) {
                final float x = Float.parseFloat(values[i * 3]);
                final float y = Float.parseFloat(values[i * 3 + 1]);
                final float z = Float.parseFloat(values[i * 3 + 2]);
                final float sum = x + y + z;
                if (!(sum > 0f)) {
                    return null;
                }
                xy[i * 2] = x / sum;
                xy[i * 2 + 1] = y / sum;
            }
        } catch (NumberFormatException e) {
            return null;
        }
        return xy;
    }

    /**
     * Returns a displayable color for the chromaticity: the brightest sRGB color of that hue,
     * for drawing only (colors outside sRGB are clipped).
     */
    public static int xyToColor(float x, float y) {
        final float bigY = 1f;
        final float bigX = x * bigY / y;
        final float bigZ = (1f - x - y) * bigY / y;
        float r = 3.2406f * bigX - 1.5372f * bigY - 0.4986f * bigZ;
        float g = -0.9689f * bigX + 1.8758f * bigY + 0.0415f * bigZ;
        float b = 0.0557f * bigX - 0.2040f * bigY + 1.0570f * bigZ;
        r = Math.max(r, 0f);
        g = Math.max(g, 0f);
        b = Math.max(b, 0f);
        final float max = Math.max(r, Math.max(g, b));
        if (max <= 0f) {
            return Color.BLACK;
        }
        return Color.rgb(encode(r / max), encode(g / max), encode(b / max));
    }

    /** Tints a neutral grey with exaggerated channel gains, to show the direction of a white. */
    public static int gainsToColor(float[] gains, float strength) {
        final float[] c = new float[3];
        for (int i = 0; i < 3; i++) {
            c[i] = Math.max(0f, Math.min(1f, 1f - strength * (1f - gains[i])));
        }
        final float max = Math.max(c[0], Math.max(c[1], c[2]));
        return Color.rgb(encode(c[0] / max), encode(c[1] / max), encode(c[2] / max));
    }

    private static int encode(float linear) {
        final float c = linear <= 0.0031308f
                ? 12.92f * linear
                : (float) (1.055 * Math.pow(linear, 1 / 2.4) - 0.055);
        return Math.round(255f * Math.max(0f, Math.min(1f, c)));
    }
}
