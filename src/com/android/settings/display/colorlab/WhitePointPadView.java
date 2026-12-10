/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.colorlab;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorSpace;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.hardware.display.DisplayCalibration;
import android.os.Bundle;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewOutlineProvider;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.annotation.Nullable;

import com.android.settings.R;

import java.text.NumberFormat;

/**
 * The white balance pad: color temperature from warm (left) to cool (right), evenly in mired as
 * the eye sees it, and tint from magenta (top) to green (bottom). The background shows, in an
 * exaggerated way, where each point moves white.
 *
 * <p>A sideways swipe or a touch on the thumb moves it; a vertical swipe elsewhere scrolls the
 * screen. The thumb snaps to the standard white near it.
 */
public class WhitePointPadView extends View {

    /** Notified of changes of the white point. */
    public interface OnWhitePointChangeListener {
        /** The user moved the white point. */
        void onWhitePointChanged(int cct, int tint);

        /** The user let go of the pad. */
        void onTrackingStopped();
    }

    private static final float ASPECT = 0.58f;
    private static final float MIRED_WARM =
            DisplayCalibration.cctToMired(DisplayCalibration.CCT_MIN);
    private static final float MIRED_COOL =
            DisplayCalibration.cctToMired(DisplayCalibration.CCT_MAX);
    /** How much the background exaggerates the channel gains. */
    private static final float BACKGROUND_STRENGTH = 2.4f;
    private static final int ACCESSIBILITY_CCT_STEP = 100;
    private static final int ACCESSIBILITY_TINT_STEP = 5;

    private final float mDensity;
    private final int mTouchSlop;
    private final float mThumbTouchRadius;
    private final float mSnapRadius;

    private final Paint mBackground = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint mGrid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mAxis = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mLabel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mThumbRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mThumbGap = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mThumbCenter = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mThumbShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect mSrc = new Rect();
    private final RectF mDst = new RectF();
    private final int mSurface;

    private final String mWarmer;
    private final String mCooler;
    private final String mMagenta;
    private final String mGreen;

    @Nullable
    private Bitmap mBitmap;

    private int mCct = DisplayCalibration.CCT_DEFAULT;
    private int mTint = DisplayCalibration.TINT_DEFAULT;

    private boolean mDragging;
    private boolean mOnThumb;
    private float mDownX;
    private float mDownY;
    private float mOffsetX;
    private float mOffsetY;

    @Nullable
    private OnWhitePointChangeListener mListener;

    public WhitePointPadView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mDensity = getResources().getDisplayMetrics().density;
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        mThumbTouchRadius = 28f * mDensity;
        mSnapRadius = 10f * mDensity;
        mSurface = context.getColor(R.color.pe_lab_tile);

        final int onSurface = context.getColor(R.color.pe_lab_on_surface);
        mGrid.setColor(onSurface);
        mGrid.setAlpha(0x14);
        mGrid.setStrokeWidth(mDensity);
        mAxis.setColor(onSurface);
        mAxis.setAlpha(0x2e);
        mAxis.setStrokeWidth(mDensity);

        mLabel.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12f,
                getResources().getDisplayMetrics()));
        mLabel.setTypeface(Typeface.create("google-sans-text-medium", Typeface.NORMAL));
        mLabel.setColor(onSurface);
        mLabel.setAlpha(0xcc);

        mThumbShadow.setColor(Color.BLACK);
        mThumbShadow.setAlpha(0x33);
        mThumbRing.setColor(onSurface);
        mThumbGap.setColor(context.getColor(R.color.pe_lab_card));
        mThumbCenter.setColor(context.getColor(R.color.pe_lab_accent));

        mWarmer = context.getString(R.string.pe_color_lab_warmer);
        mCooler = context.getString(R.string.pe_color_lab_cooler);
        mMagenta = context.getString(R.string.pe_color_lab_magenta);
        mGreen = context.getString(R.string.pe_color_lab_green_tint);

        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), 24f * mDensity);
            }
        });
        setClipToOutline(true);
        setFocusable(true);
        setClickable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        updateContentDescription();
    }

    public void setOnWhitePointChangeListener(@Nullable OnWhitePointChangeListener listener) {
        mListener = listener;
    }

    public int getCct() {
        return mCct;
    }

    public int getTint() {
        return mTint;
    }

    /** Sets the white point without notifying the listener. */
    public void setWhitePoint(int cct, int tint) {
        final int clampedCct = DisplayCalibration.clampCct(cct);
        final int clampedTint = DisplayCalibration.clampTint(tint);
        if (clampedCct != mCct || clampedTint != mTint) {
            mCct = clampedCct;
            mTint = clampedTint;
            updateContentDescription();
            invalidate();
        }
    }

    /** Formats a value as the screen shows it: with a sign, 0 without. */
    public static String formatSigned(int value) {
        final String number = NumberFormat.getIntegerInstance().format(Math.abs(value));
        if (value > 0) {
            return "+" + number;
        }
        if (value < 0) {
            return "−" + number;
        }
        return number;
    }

    private void updateContentDescription() {
        setContentDescription(getContext().getString(R.string.pe_color_lab_pad_description,
                mCct, formatSigned(mTint)));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec);
        final int minHeight = Math.round(160f * mDensity);
        setMeasuredDimension(width, resolveSize(Math.max(minHeight, Math.round(width * ASPECT)),
                heightMeasureSpec));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (mBitmap == null && w > 0 && h > 0) {
            mBitmap = createBackground();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mBitmap != null) {
            mBitmap.recycle();
            mBitmap = null;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (mBitmap == null && getWidth() > 0 && getHeight() > 0) {
            mBitmap = createBackground();
        }
    }

    /**
     * Paints, at a low resolution smoothed when drawn, the color each point moves white
     * towards, fading into the surface around the standard white.
     */
    private Bitmap createBackground() {
        final int bw = 48;
        final int bh = 28;
        final ColorSpace.Rgb srgb = (ColorSpace.Rgb) ColorSpace.get(ColorSpace.Named.SRGB);
        final float defaultFx = fractionOfCct(DisplayCalibration.CCT_DEFAULT);
        final float defaultFy = fractionOfTint(DisplayCalibration.TINT_DEFAULT);
        final float reach = (float) Math.hypot(Math.max(defaultFx, 1f - defaultFx),
                Math.max(defaultFy, 1f - defaultFy));
        final int[] pixels = new int[bw * bh];
        for (int j = 0; j < bh; j++) {
            final float fy = (j + 0.5f) / bh;
            final int tint = Math.round(DisplayCalibration.TINT_MAX
                    - fy * (DisplayCalibration.TINT_MAX - DisplayCalibration.TINT_MIN));
            for (int i = 0; i < bw; i++) {
                final float fx = (i + 0.5f) / bw;
                final int cct = cctAt(fx);
                final int color = ColorLabGamut.gainsToColor(
                        DisplayCalibration.whiteBalanceGains(cct, tint, srgb),
                        BACKGROUND_STRENGTH);
                final float distance = (float) Math.hypot(fx - defaultFx, fy - defaultFy) / reach;
                final float amount = 0.12f + 0.78f * (float) Math.pow(Math.min(1f, distance), 0.8);
                pixels[j * bw + i] = blend(mSurface, color, amount);
            }
        }
        return Bitmap.createBitmap(pixels, bw, bh, Bitmap.Config.ARGB_8888);
    }

    private static int blend(int from, int to, float amount) {
        final float keep = 1f - amount;
        return Color.rgb(
                Math.round(Color.red(from) * keep + Color.red(to) * amount),
                Math.round(Color.green(from) * keep + Color.green(to) * amount),
                Math.round(Color.blue(from) * keep + Color.blue(to) * amount));
    }

    /** Horizontal position of a temperature, 0 (warm) to 1 (cool), linear in mired. */
    private static float fractionOfCct(int cct) {
        return (MIRED_WARM - DisplayCalibration.cctToMired(cct)) / (MIRED_WARM - MIRED_COOL);
    }

    /** Vertical position of a tint, 0 (magenta) to 1 (green). */
    private static float fractionOfTint(int tint) {
        return (DisplayCalibration.TINT_MAX - tint)
                / (float) (DisplayCalibration.TINT_MAX - DisplayCalibration.TINT_MIN);
    }

    private static int cctAt(float fraction) {
        final float clamped = Math.max(0f, Math.min(1f, fraction));
        return DisplayCalibration.clampCct(DisplayCalibration.miredToCct(
                MIRED_WARM - clamped * (MIRED_WARM - MIRED_COOL)));
    }

    private static int tintAt(float fraction) {
        final float clamped = Math.max(0f, Math.min(1f, fraction));
        return DisplayCalibration.clampTint(Math.round(DisplayCalibration.TINT_MAX
                - clamped * (DisplayCalibration.TINT_MAX - DisplayCalibration.TINT_MIN)));
    }

    private float thumbX() {
        return fractionOfCct(mCct) * getWidth();
    }

    private float thumbY() {
        return fractionOfTint(mTint) * getHeight();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float w = getWidth();
        final float h = getHeight();
        if (mBitmap != null) {
            mSrc.set(0, 0, mBitmap.getWidth(), mBitmap.getHeight());
            mDst.set(0, 0, w, h);
            canvas.drawBitmap(mBitmap, mSrc, mDst, mBackground);
        }

        for (int i = 1; i < 4; i++) {
            canvas.drawLine(w * i / 4f, 0, w * i / 4f, h, mGrid);
            canvas.drawLine(0, h * i / 4f, w, h * i / 4f, mGrid);
        }
        final float axisX = fractionOfCct(DisplayCalibration.CCT_DEFAULT) * w;
        final float axisY = fractionOfTint(DisplayCalibration.TINT_DEFAULT) * h;
        canvas.drawLine(axisX, 0, axisX, h, mAxis);
        canvas.drawLine(0, axisY, w, axisY, mAxis);

        final float margin = 14f * mDensity;
        final Paint.FontMetrics metrics = mLabel.getFontMetrics();
        final float centerOffset = -(metrics.ascent + metrics.descent) / 2f;
        mLabel.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(mMagenta, w / 2f, margin - metrics.ascent, mLabel);
        canvas.drawText(mGreen, w / 2f, h - margin - metrics.descent, mLabel);
        mLabel.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(mWarmer, margin, h / 2f + centerOffset, mLabel);
        mLabel.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(mCooler, w - margin, h / 2f + centerOffset, mLabel);

        final float tx = thumbX();
        final float ty = thumbY();
        final float scale = mDragging ? 1.15f : 1f;
        canvas.drawCircle(tx, ty + mDensity, 15f * mDensity * scale, mThumbShadow);
        canvas.drawCircle(tx, ty, 14f * mDensity * scale, mThumbRing);
        canvas.drawCircle(tx, ty, 11f * mDensity * scale, mThumbGap);
        canvas.drawCircle(tx, ty, 7f * mDensity * scale, mThumbCenter);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                mDownX = event.getX();
                mDownY = event.getY();
                mDragging = false;
                mOnThumb = Math.hypot(mDownX - thumbX(), mDownY - thumbY()) <= mThumbTouchRadius;
                if (mOnThumb) {
                    // Keep the thumb where it is under the finger.
                    mOffsetX = thumbX() - mDownX;
                    mOffsetY = thumbY() - mDownY;
                    startDragging();
                } else {
                    mOffsetX = 0f;
                    mOffsetY = 0f;
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (!mDragging) {
                    final float dx = Math.abs(event.getX() - mDownX);
                    final float dy = Math.abs(event.getY() - mDownY);
                    if (dx > mTouchSlop && dx > dy) {
                        startDragging();
                    } else if (dy > mTouchSlop) {
                        // A scroll of the screen.
                        return false;
                    }
                }
                if (mDragging) {
                    moveTo(event.getX() + mOffsetX, event.getY() + mOffsetY);
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
                if (!mDragging) {
                    // A tap puts the white point there.
                    moveTo(event.getX(), event.getY());
                }
                stopDragging();
                return true;
            case MotionEvent.ACTION_CANCEL:
                stopDragging();
                return true;
        }
        return false;
    }

    private void startDragging() {
        mDragging = true;
        final ViewParent parent = getParent();
        if (parent != null) {
            parent.requestDisallowInterceptTouchEvent(true);
        }
        invalidate();
    }

    private void stopDragging() {
        mDragging = false;
        invalidate();
        if (mListener != null) {
            mListener.onTrackingStopped();
        }
    }

    private void moveTo(float x, float y) {
        final float w = getWidth();
        final float h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        int cct = cctAt(x / w);
        int tint = tintAt(y / h);
        final float defaultX = fractionOfCct(DisplayCalibration.CCT_DEFAULT) * w;
        final float defaultY = fractionOfTint(DisplayCalibration.TINT_DEFAULT) * h;
        if (Math.hypot(x - defaultX, y - defaultY) <= mSnapRadius) {
            cct = DisplayCalibration.CCT_DEFAULT;
            tint = DisplayCalibration.TINT_DEFAULT;
        }
        setFromUser(cct, tint);
    }

    private void setFromUser(int cct, int tint) {
        cct = DisplayCalibration.clampCct(cct);
        tint = DisplayCalibration.clampTint(tint);
        if (cct == mCct && tint == mTint) {
            return;
        }
        final boolean wasDefault = mCct == DisplayCalibration.CCT_DEFAULT
                && mTint == DisplayCalibration.TINT_DEFAULT;
        mCct = cct;
        mTint = tint;
        if (!wasDefault && cct == DisplayCalibration.CCT_DEFAULT
                && tint == DisplayCalibration.TINT_DEFAULT) {
            performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK);
        }
        updateContentDescription();
        invalidate();
        if (mListener != null) {
            mListener.onWhitePointChanged(mCct, mTint);
        }
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!isEnabled()) {
            return;
        }
        if (mCct > DisplayCalibration.CCT_MIN) {
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    R.id.pe_color_lab_action_warmer, mWarmer));
        }
        if (mCct < DisplayCalibration.CCT_MAX) {
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    R.id.pe_color_lab_action_cooler, mCooler));
        }
        if (mTint < DisplayCalibration.TINT_MAX) {
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    R.id.pe_color_lab_action_magenta, mMagenta));
        }
        if (mTint > DisplayCalibration.TINT_MIN) {
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    R.id.pe_color_lab_action_green, mGreen));
        }
    }

    @Override
    public boolean performAccessibilityAction(int action, @Nullable Bundle arguments) {
        if (isEnabled()) {
            int cct = mCct;
            int tint = mTint;
            if (action == R.id.pe_color_lab_action_warmer) {
                cct -= ACCESSIBILITY_CCT_STEP;
            } else if (action == R.id.pe_color_lab_action_cooler) {
                cct += ACCESSIBILITY_CCT_STEP;
            } else if (action == R.id.pe_color_lab_action_magenta) {
                tint += ACCESSIBILITY_TINT_STEP;
            } else if (action == R.id.pe_color_lab_action_green) {
                tint -= ACCESSIBILITY_TINT_STEP;
            } else {
                return super.performAccessibilityAction(action, arguments);
            }
            setFromUser(cct, tint);
            if (mListener != null) {
                mListener.onTrackingStopped();
            }
            return true;
        }
        return super.performAccessibilityAction(action, arguments);
    }
}
