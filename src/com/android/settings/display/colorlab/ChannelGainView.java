/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.colorlab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;

import androidx.annotation.Nullable;

import com.android.settings.R;

import java.text.NumberFormat;

/**
 * The gain of one color channel, as a tile: the value in the channel color, its name and a
 * bar. Dragging sideways anywhere on the tile changes the value.
 */
public class ChannelGainView extends LabRangeView {

    private final Paint mBackground = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mValuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTrack = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mBar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mOutline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();
    private final NumberFormat mFormat = NumberFormat.getIntegerInstance();
    private final float mDensity;

    private CharSequence mLabel = "";

    public ChannelGainView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mDensity = getResources().getDisplayMetrics().density;
        mBackground.setColor(context.getColor(R.color.pe_lab_tile));
        mValuePaint.setTextAlign(Paint.Align.CENTER);
        mValuePaint.setTextSize(sp(24f));
        mValuePaint.setTypeface(Typeface.create("google-sans-medium", Typeface.NORMAL));
        mLabelPaint.setTextAlign(Paint.Align.CENTER);
        mLabelPaint.setTextSize(sp(13f));
        mLabelPaint.setTypeface(Typeface.create("google-sans-text", Typeface.NORMAL));
        mLabelPaint.setColor(context.getColor(R.color.pe_lab_on_surface_variant));
        mTrack.setColor(context.getColor(R.color.pe_lab_track));
        mOutline.setStyle(Paint.Style.STROKE);
        mOutline.setStrokeWidth(2f * mDensity);
    }

    private float sp(float size) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size,
                getResources().getDisplayMetrics());
    }

    /** Sets the channel name and color. */
    public void setChannel(CharSequence label, int color) {
        mLabel = label;
        mValuePaint.setColor(color);
        mBar.setColor(color);
        mOutline.setColor(color);
        setContentDescription(label);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final Paint.FontMetrics value = mValuePaint.getFontMetrics();
        final Paint.FontMetrics label = mLabelPaint.getFontMetrics();
        final float height = 14f * mDensity + (value.descent - value.ascent)
                + (label.descent - label.ascent) + 12f * mDensity + 6f * mDensity
                + 14f * mDensity;
        setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                resolveSize(Math.round(height), heightMeasureSpec));
    }

    @Override
    protected boolean isRelativeDrag() {
        return true;
    }

    @Override
    protected float getDragSpan() {
        // Across the whole range with about two tile widths.
        return getWidth() * 2f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float w = getWidth();
        final float h = getHeight();
        final float alpha = isEnabled() ? 1f : 0.38f;
        final int layer = canvas.saveLayerAlpha(0, 0, w, h, Math.round(alpha * 255));
        final float corner = 18f * mDensity;
        mRect.set(0, 0, w, h);
        canvas.drawRoundRect(mRect, corner, corner, mBackground);
        if (isPressed()) {
            // A drag in progress: outline the tile in its channel color.
            mRect.inset(mDensity, mDensity);
            canvas.drawRoundRect(mRect, corner, corner, mOutline);
        }

        final Paint.FontMetrics value = mValuePaint.getFontMetrics();
        final Paint.FontMetrics label = mLabelPaint.getFontMetrics();
        final float valueBaseline = 14f * mDensity - value.ascent;
        canvas.drawText(mFormat.format(getValue()), w / 2f, valueBaseline, mValuePaint);
        canvas.drawText(mLabel, 0, mLabel.length(), w / 2f,
                valueBaseline + value.descent - label.ascent, mLabelPaint);

        final float barHeight = 6f * mDensity;
        final float margin = 14f * mDensity;
        final float top = h - margin - barHeight;
        mRect.set(margin, top, w - margin, top + barHeight);
        canvas.drawRoundRect(mRect, barHeight / 2f, barHeight / 2f, mTrack);
        final float filled = margin + getFraction() * (w - 2 * margin);
        if (filled > margin + barHeight / 2f) {
            mRect.set(margin, top, filled, top + barHeight);
            canvas.drawRoundRect(mRect, barHeight / 2f, barHeight / 2f, mBar);
        }
        canvas.restoreToCount(layer);
    }

    @Override
    public void setPressed(boolean pressed) {
        super.setPressed(pressed);
        invalidate();
    }
}
