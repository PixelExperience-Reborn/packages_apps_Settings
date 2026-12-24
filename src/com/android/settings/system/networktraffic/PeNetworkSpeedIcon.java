/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.networktraffic;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * The icon of the network speed row of Status bar icons: a speed over its unit, two lines like
 * the indicator of the status bar, in the unit the user chose (pe_network_traffic_unit) and the
 * words SystemUI shows for it. Drawn in the colour given by setTint.
 */
public final class PeNetworkSpeedIcon extends Drawable {
    private static final String SYSTEMUI = "com.android.systemui";
    private static final String SAMPLE = "1.2";
    /** Sizes in dp: the icon, the speed and the unit. */
    private static final float SIZE = 24f;
    private static final float NUMBER_TEXT = 11f;
    private static final float UNIT_TEXT = 7.5f;

    private final Paint mNumberPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mUnitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String mUnit;
    private final int mSize;
    private ColorStateList mTint = ColorStateList.valueOf(0xFFFFFFFF);

    private PeNetworkSpeedIcon(Context context, String unit) {
        final float density = context.getResources().getDisplayMetrics().density;
        mUnit = unit;
        mSize = Math.round(SIZE * density);
        for (Paint paint : new Paint[] {mNumberPaint, mUnitPaint}) {
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setFontFeatureSettings("tnum");
        }
        mNumberPaint.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false));
        mNumberPaint.setTextSize(NUMBER_TEXT * density);
        mUnitPaint.setTypeface(Typeface.create(Typeface.DEFAULT, 600, false));
        mUnitPaint.setTextSize(UNIT_TEXT * density);
        // A long unit ("Мбит/с") is narrowed to the width of the icon.
        final float width = mUnitPaint.measureText(mUnit);
        if (width > mSize) {
            mUnitPaint.setTextScaleX(mSize / width);
        }
        applyTint();
    }

    /** The icon in the current unit, its words read from {@code systemUi} when given. */
    public static Drawable create(Context context, @Nullable Resources systemUi) {
        final boolean bits = PeNetworkTraffic.get(context, PeNetworkTraffic.UNIT) == 1;
        String unit = bits ? "Mb/s" : "MB/s";
        if (systemUi != null) {
            final int id = systemUi.getIdentifier(
                    bits ? "pe_network_traffic_mbits" : "pe_network_traffic_mbytes", "string",
                    SYSTEMUI);
            if (id != 0) {
                unit = systemUi.getString(id);
            }
        }
        return new PeNetworkSpeedIcon(context, unit);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final Rect bounds = getBounds();
        final float scale = bounds.height() / (float) mSize;
        canvas.save();
        canvas.translate(bounds.exactCenterX(), bounds.top);
        canvas.scale(scale, scale);
        // Two lines centred in the icon: the cap height of the speed, a gap, the unit.
        final float numberCap = mNumberPaint.getTextSize() * 0.72f;
        final float unitCap = mUnitPaint.getTextSize() * 0.72f;
        final float gap = mSize * 0.12f;
        final float top = (mSize - numberCap - gap - unitCap) / 2f;
        canvas.drawText(SAMPLE, 0, top + numberCap, mNumberPaint);
        canvas.drawText(mUnit, 0, top + numberCap + gap + unitCap, mUnitPaint);
        canvas.restore();
    }

    @Override
    public void setTintList(@Nullable ColorStateList tint) {
        mTint = tint != null ? tint : ColorStateList.valueOf(0xFFFFFFFF);
        applyTint();
        invalidateSelf();
    }

    @Override
    public boolean isStateful() {
        return mTint.isStateful();
    }

    @Override
    protected boolean onStateChange(@NonNull int[] state) {
        applyTint();
        return true;
    }

    private void applyTint() {
        final int color = mTint.getColorForState(getState(), mTint.getDefaultColor());
        mNumberPaint.setColor(color);
        mUnitPaint.setColor(color);
    }

    @Override
    public void setAlpha(int alpha) {
        mNumberPaint.setAlpha(alpha);
        mUnitPaint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        mNumberPaint.setColorFilter(colorFilter);
        mUnitPaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public int getIntrinsicWidth() {
        return mSize;
    }

    @Override
    public int getIntrinsicHeight() {
        return mSize;
    }
}
