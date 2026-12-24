/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.biometrics.face;

import android.animation.ArgbEvaluator;
import android.content.Context;
import android.graphics.Color;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import com.airbnb.lottie.LottieAnimationView;
import com.airbnb.lottie.LottieProperty;
import com.airbnb.lottie.model.KeyPath;
import com.airbnb.lottie.value.LottieFrameInfo;
import com.airbnb.lottie.value.LottieValueCallback;

/**
 * Gives the blue accents of the expressive face education animation the accent color of the
 * system, so that the animation follows the wallpaper colors like the rest of Settings. Each blue
 * becomes the accent shade of the same lightness, so the contrast of the animation stays as it was
 * drawn; greys and the green of the check mark keep their colors.
 */
final class FaceEducationAnimationColors {

    /** Accent shades of the system, from light to dark, and their lightness (L*). */
    private static final int[] ACCENT_SHADES = {
            android.R.color.system_accent1_100,
            android.R.color.system_accent1_200,
            android.R.color.system_accent1_300,
            android.R.color.system_accent1_400,
            android.R.color.system_accent1_500,
            android.R.color.system_accent1_600,
            android.R.color.system_accent1_700,
            android.R.color.system_accent1_800,
    };
    private static final float[] ACCENT_LIGHTNESS = {90f, 80f, 70f, 60f, 50f, 40f, 30f, 20f};

    private FaceEducationAnimationColors() {
    }

    static void apply(@NonNull Context context, @NonNull LottieAnimationView view) {
        final int[] accents = new int[ACCENT_SHADES.length];
        for (int i = 0; i < accents.length; i++) {
            accents[i] = context.getColor(ACCENT_SHADES[i]);
        }
        final ArgbEvaluator evaluator = new ArgbEvaluator();
        final LottieValueCallback<Integer> recolor = new LottieValueCallback<Integer>() {
            @Override
            public Integer getValue(LottieFrameInfo<Integer> frameInfo) {
                final Integer start = frameInfo.getStartValue();
                final Integer end = frameInfo.getEndValue();
                if (start == null || end == null) {
                    return start != null ? map(start, accents) : end != null ? map(end, accents)
                            : Color.TRANSPARENT;
                }
                return (Integer) evaluator.evaluate(frameInfo.getInterpolatedKeyframeProgress(),
                        map(start, accents), map(end, accents));
            }
        };
        final KeyPath everything = new KeyPath("**");
        view.addValueCallback(everything, LottieProperty.COLOR, recolor);
        view.addValueCallback(everything, LottieProperty.STROKE_COLOR, recolor);
    }

    /** {@code color} with a blue replaced by the accent shade of the same lightness. */
    @VisibleForTesting
    static int map(int color, @NonNull int[] accents) {
        final float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        if (hsv[0] < 200f || hsv[0] > 240f || hsv[1] < 0.45f) {
            return color;
        }
        final float lightness = lightness(color);
        int best = 0;
        for (int i = 1; i < ACCENT_LIGHTNESS.length; i++) {
            if (Math.abs(ACCENT_LIGHTNESS[i] - lightness)
                    < Math.abs(ACCENT_LIGHTNESS[best] - lightness)) {
                best = i;
            }
        }
        return (color & 0xff000000) | (accents[best] & 0x00ffffff);
    }

    /** CIE L* of an sRGB color, 0 (black) to 100 (white). */
    @VisibleForTesting
    static float lightness(int color) {
        final double y = linear(Color.red(color)) * 0.2126 + linear(Color.green(color)) * 0.7152
                + linear(Color.blue(color)) * 0.0722;
        final double f = y > 216.0 / 24389.0 ? Math.cbrt(y) : (24389.0 / 27.0 * y + 16.0) / 116.0;
        return (float) (116.0 * f - 16.0);
    }

    private static double linear(int channel) {
        final double c = channel / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
