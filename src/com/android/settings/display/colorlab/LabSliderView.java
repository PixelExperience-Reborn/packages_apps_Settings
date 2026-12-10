/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.colorlab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;

import androidx.annotation.Nullable;

import com.android.settings.R;

/**
 * A slider of the color screen: a rounded track, either a color gradient (hue) or filled up
 * to the value (saturation), a tick at the default value and a pill thumb.
 */
public class LabSliderView extends LabRangeView {

    private final Paint mTrack = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mThumb = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mHalo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTick = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();

    private final float mTrackHeight;
    private final float mThumbWidth;
    private final float mThumbHeight;
    private final float mInset;

    @Nullable
    private int[] mGradient;

    public LabSliderView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        final float density = getResources().getDisplayMetrics().density;
        mTrackHeight = 14f * density;
        mThumbWidth = 4f * density;
        mThumbHeight = 30f * density;
        mInset = 8f * density;
        mTrack.setColor(context.getColor(R.color.pe_lab_track));
        mFill.setColor(context.getColor(R.color.pe_lab_accent));
        mThumb.setColor(context.getColor(R.color.pe_lab_on_surface));
        mHalo.setColor(context.getColor(R.color.pe_lab_card));
        mTick.setColor(context.getColor(R.color.pe_lab_on_surface_variant));
        mTick.setAlpha(0x80);
    }

    /** Draws the track as a gradient of these colors instead of a fill. */
    public void setGradient(@Nullable int[] colors) {
        mGradient = colors;
        mTrack.setShader(null);
        invalidate();
    }

    @Override
    protected boolean isRelativeDrag() {
        return false;
    }

    @Override
    protected int valueAt(float x) {
        final float usable = getWidth() - 2 * mInset;
        final float fraction = usable > 0 ? (x - mInset) / usable : 0f;
        return getMin() + Math.round(Math.max(0f, Math.min(1f, fraction))
                * (getMax() - getMin()));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        mTrack.setShader(null);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float w = getWidth();
        final float cy = getHeight() / 2f;
        final float left = mInset;
        final float right = w - mInset;
        final float radius = mTrackHeight / 2f;
        final float alpha = isEnabled() ? 1f : 0.38f;
        final int layer = canvas.saveLayerAlpha(0, 0, w, getHeight(), Math.round(alpha * 255));

        mRect.set(left - radius, cy - radius, right + radius, cy + radius);
        if (mGradient != null && mTrack.getShader() == null) {
            mTrack.setShader(new LinearGradient(left, 0, right, 0, mGradient, null,
                    Shader.TileMode.CLAMP));
        }
        canvas.drawRoundRect(mRect, radius, radius, mTrack);

        final float thumbX = left + getFraction() * (right - left);
        if (mGradient == null) {
            // Filled up to the value, with a gap around the thumb.
            final float gap = mThumbWidth * 1.5f;
            if (thumbX - gap > left - radius) {
                mRect.set(left - radius, cy - radius, thumbX - gap, cy + radius);
                canvas.drawRoundRect(mRect, radius, radius, mFill);
            }
        }

        // The default value.
        final float range = getMax() - getMin();
        final float defaultX = left + (getDefaultValue() - getMin()) / range * (right - left);
        if (Math.abs(defaultX - thumbX) > mThumbWidth * 2) {
            canvas.drawCircle(defaultX, cy, 2f * getResources().getDisplayMetrics().density,
                    mTick);
        }

        // Thumb with a halo in the card color, so it reads over any color.
        final float haloWidth = mThumbWidth + 6f * getResources().getDisplayMetrics().density;
        mRect.set(thumbX - haloWidth / 2f, cy - mThumbHeight / 2f - 3f,
                thumbX + haloWidth / 2f, cy + mThumbHeight / 2f + 3f);
        canvas.drawRoundRect(mRect, haloWidth / 2f, haloWidth / 2f, mHalo);
        mRect.set(thumbX - mThumbWidth / 2f, cy - mThumbHeight / 2f,
                thumbX + mThumbWidth / 2f, cy + mThumbHeight / 2f);
        canvas.drawRoundRect(mRect, mThumbWidth / 2f, mThumbWidth / 2f,
                mGradient != null ? mThumb : mFill);
        canvas.restoreToCount(layer);
    }
}
