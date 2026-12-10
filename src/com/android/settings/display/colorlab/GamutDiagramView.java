/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.colorlab;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.PathInterpolator;

import androidx.annotation.Nullable;

import com.android.settings.R;

/**
 * The CIE 1931 chromaticity diagram of the color screen: the spectral locus, the gamut the
 * selected mode shows (solid), the other gamut for comparison (dashed) and the white point.
 *
 * <p>Touching and holding the diagram compares: the listener is told to show the screen without
 * the user's calibration until the finger lifts.
 */
public class GamutDiagramView extends View {

    /** Told when a comparison starts and ends. */
    public interface OnCompareListener {
        void onCompareChanged(boolean comparing);
    }

    /** Plotted range of x and y. */
    private static final float RANGE_X = 0.75f;
    private static final float RANGE_Y = 0.85f;
    /** Height of the view as a fraction of its width. */
    private static final float ASPECT = 0.82f;
    private static final long MORPH_DURATION_MS = 250;
    private static final long ACCESSIBILITY_COMPARE_MS = 3000;
    /** Space around a gamut name in its background, in dp. */
    private static final float LABEL_PADDING_X = 6f;
    private static final float LABEL_PADDING_Y = 2f;

    private final float mDensity;
    private final int mTouchSlop;

    private final Paint mLocusFill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint mVeil = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mLocusOutline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mDashed = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mHalo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mDashedHalo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mLabel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mLabelBackground = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mActiveLabelBounds = new RectF();
    private final RectF mOtherLabelBounds = new RectF();
    private final Paint mWhiteFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mWhiteRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mWhiteHalo = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path mLocusPath = new Path();
    private final Path mTriangle = new Path();
    private final Matrix mShaderMatrix = new Matrix();

    @Nullable
    private Bitmap mLocusBitmap;

    private float mScale;
    private float mOriginX;
    private float mOriginY;

    private final float[] mActive = new float[6];
    private final float[] mActiveFrom = new float[6];
    private final float[] mActiveTo = new float[6];
    @Nullable
    private float[] mOther;
    private CharSequence mActiveLabel = "";
    @Nullable
    private CharSequence mOtherLabel;
    private boolean mHasGamut;
    @Nullable
    private ValueAnimator mMorph;

    private float mWhiteX = 0.3127f;
    private float mWhiteY = 0.3290f;

    @Nullable
    private OnCompareListener mCompareListener;
    private boolean mComparing;
    private float mDownX;
    private float mDownY;

    private final Runnable mStartCompare = () -> setComparing(true, true);
    private final Runnable mStopCompare = () -> setComparing(false, false);

    public GamutDiagramView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mDensity = getResources().getDisplayMetrics().density;
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        final int line = context.getColor(R.color.pe_lab_diagram_line);
        final int halo = context.getColor(R.color.pe_lab_diagram_halo);

        mVeil.setColor(context.getColor(R.color.pe_lab_diagram_veil));
        mLocusOutline.setStyle(Paint.Style.STROKE);
        mLocusOutline.setStrokeWidth(mDensity);
        mLocusOutline.setStrokeJoin(Paint.Join.ROUND);
        mLocusOutline.setColor(context.getColor(R.color.pe_lab_outline));

        mLine.setStyle(Paint.Style.STROKE);
        mLine.setStrokeWidth(2f * mDensity);
        mLine.setStrokeJoin(Paint.Join.ROUND);
        mLine.setColor(line);
        mHalo.set(mLine);
        mHalo.setStrokeWidth(5f * mDensity);
        mHalo.setColor(halo);

        final DashPathEffect dash = new DashPathEffect(
                new float[] {5f * mDensity, 4f * mDensity}, 0f);
        mDashed.setStyle(Paint.Style.STROKE);
        mDashed.setStrokeWidth(1.5f * mDensity);
        mDashed.setPathEffect(dash);
        mDashed.setColor(line);
        mDashedHalo.set(mDashed);
        mDashedHalo.setStrokeWidth(4f * mDensity);
        mDashedHalo.setColor(halo);

        mLabel.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12f,
                getResources().getDisplayMetrics()));
        mLabel.setTypeface(Typeface.create("google-sans-text-medium", Typeface.NORMAL));
        mLabel.setColor(line);
        // Under a name, so that no line runs through it.
        mLabelBackground.setColor((halo & 0x00ffffff) | 0xe6000000);

        mWhiteHalo.setColor(halo);
        mWhiteRing.setStyle(Paint.Style.STROKE);
        mWhiteRing.setStrokeWidth(2f * mDensity);
        mWhiteRing.setColor(line);
        mWhiteFill.setColor(ColorLabGamut.xyToColor(mWhiteX, mWhiteY));

        setFocusable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    public void setOnCompareListener(@Nullable OnCompareListener listener) {
        mCompareListener = listener;
    }

    public boolean isComparing() {
        return mComparing;
    }

    /** Ends a comparison in progress, as if the finger lifted. */
    public void stopComparing() {
        removeCallbacks(mStartCompare);
        setComparing(false, false);
    }

    /**
     * Sets the gamut the display shows and, if not {@code null}, the other gamut to draw for
     * comparison. Each is the xy of the red, green and blue primaries.
     */
    public void setGamuts(float[] active, CharSequence activeLabel, @Nullable float[] other,
            @Nullable CharSequence otherLabel, boolean animate) {
        mActiveLabel = activeLabel;
        mOther = other;
        mOtherLabel = otherLabel;
        if (mMorph != null) {
            mMorph.cancel();
            mMorph = null;
        }
        if (!mHasGamut || !animate || !isLaidOut() || !ValueAnimator.areAnimatorsEnabled()) {
            System.arraycopy(active, 0, mActive, 0, 6);
            mHasGamut = true;
            invalidate();
            return;
        }
        System.arraycopy(mActive, 0, mActiveFrom, 0, 6);
        System.arraycopy(active, 0, mActiveTo, 0, 6);
        final ValueAnimator morph = ValueAnimator.ofFloat(0f, 1f);
        morph.setDuration(MORPH_DURATION_MS);
        morph.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
        morph.addUpdateListener(animation -> {
            final float t = (float) animation.getAnimatedValue();
            for (int i = 0; i < 6; i++) {
                mActive[i] = mActiveFrom[i] + (mActiveTo[i] - mActiveFrom[i]) * t;
            }
            invalidate();
        });
        mMorph = morph;
        morph.start();
    }

    /** Sets the chromaticity of the white point the display uses. */
    public void setWhitePoint(float x, float y) {
        if (x != mWhiteX || y != mWhiteY) {
            mWhiteX = x;
            mWhiteY = y;
            mWhiteFill.setColor(ColorLabGamut.xyToColor(x, y));
            invalidate();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec);
        setMeasuredDimension(width, resolveSize(Math.round(width * ASPECT), heightMeasureSpec));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        final float pad = 8f * mDensity;
        mScale = Math.max(0f, Math.min((w - 2 * pad) / RANGE_X, (h - 2 * pad) / RANGE_Y));
        mOriginX = (w - RANGE_X * mScale) / 2f;
        mOriginY = (h + RANGE_Y * mScale) / 2f;

        mLocusPath.reset();
        final float[][] locus = ColorLabGamut.SPECTRAL_LOCUS;
        for (int i = 0; i < locus.length; i++) {
            final float px = toX(locus[i][0]);
            final float py = toY(locus[i][1]);
            if (i == 0) {
                mLocusPath.moveTo(px, py);
            } else {
                mLocusPath.lineTo(px, py);
            }
        }
        mLocusPath.close();
        updateLocusShader();
    }

    /**
     * Colors the inside of the locus from a small bitmap of the chromaticities, smoothed by
     * bitmap filtering when it is drawn at the size of the view.
     */
    private void updateLocusShader() {
        if (mLocusBitmap != null) {
            mLocusBitmap.recycle();
            mLocusBitmap = null;
        }
        mLocusFill.setShader(null);
        if (mScale <= 0f) {
            return;
        }
        final int bw = Math.max(16, Math.min(192, Math.round(RANGE_X * mScale / 3f)));
        final int bh = Math.max(16, Math.round(bw * RANGE_Y / RANGE_X));
        final int[] pixels = new int[bw * bh];
        for (int j = 0; j < bh; j++) {
            final float y = Math.max(0.005f, RANGE_Y * (1f - (j + 0.5f) / bh));
            for (int i = 0; i < bw; i++) {
                final float x = RANGE_X * (i + 0.5f) / bw;
                pixels[j * bw + i] = ColorLabGamut.xyToColor(x, y);
            }
        }
        mLocusBitmap = Bitmap.createBitmap(pixels, bw, bh, Bitmap.Config.ARGB_8888);
        final BitmapShader shader = new BitmapShader(mLocusBitmap, Shader.TileMode.CLAMP,
                Shader.TileMode.CLAMP);
        mShaderMatrix.setScale(RANGE_X * mScale / bw, RANGE_Y * mScale / bh);
        mShaderMatrix.postTranslate(mOriginX, mOriginY - RANGE_Y * mScale);
        shader.setLocalMatrix(mShaderMatrix);
        mLocusFill.setShader(shader);
    }

    private float toX(float x) {
        return mOriginX + x * mScale;
    }

    private float toY(float y) {
        return mOriginY - y * mScale;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mScale <= 0f) {
            return;
        }
        canvas.drawPath(mLocusPath, mLocusFill);
        if (mVeil.getAlpha() != 0) {
            canvas.drawPath(mLocusPath, mVeil);
        }
        canvas.drawPath(mLocusPath, mLocusOutline);

        if (mOther != null) {
            buildTriangle(mOther);
            canvas.drawPath(mTriangle, mDashedHalo);
            canvas.drawPath(mTriangle, mDashed);
        }
        if (mHasGamut) {
            buildTriangle(mActive);
            canvas.drawPath(mTriangle, mHalo);
            canvas.drawPath(mTriangle, mLine);
        }
        if (mHasGamut) {
            placeLabel(mActiveLabel, mActive, mActiveLabelBounds);
        }
        if (mOther != null && mOtherLabel != null) {
            placeLabel(mOtherLabel, mOther, mOtherLabelBounds);
            if (mHasGamut && RectF.intersects(mActiveLabelBounds, mOtherLabelBounds)) {
                // Green primaries close together: the other name goes above.
                mOtherLabelBounds.offset(0f, mActiveLabelBounds.top - 2f * mDensity
                        - mOtherLabelBounds.bottom);
            }
            drawLabel(canvas, mOtherLabel, mOtherLabelBounds);
        }
        if (mHasGamut) {
            drawLabel(canvas, mActiveLabel, mActiveLabelBounds);
        }

        final float wx = toX(mWhiteX);
        final float wy = toY(mWhiteY);
        canvas.drawCircle(wx, wy, 9f * mDensity, mWhiteHalo);
        canvas.drawCircle(wx, wy, 5.5f * mDensity, mWhiteFill);
        canvas.drawCircle(wx, wy, 6.5f * mDensity, mWhiteRing);
    }

    private void buildTriangle(float[] primaries) {
        mTriangle.reset();
        mTriangle.moveTo(toX(primaries[0]), toY(primaries[1]));
        mTriangle.lineTo(toX(primaries[2]), toY(primaries[3]));
        mTriangle.lineTo(toX(primaries[4]), toY(primaries[5]));
        mTriangle.close();
    }

    /**
     * Places the name of a gamut over its green primary, where the gamuts are furthest apart:
     * that primary is the top of the triangle, so the name covers none of its lines.
     */
    private void placeLabel(CharSequence label, float[] primaries, RectF bounds) {
        final Paint.FontMetrics metrics = mLabel.getFontMetrics();
        final float width = mLabel.measureText(label, 0, label.length())
                + 2f * LABEL_PADDING_X * mDensity;
        final float height = metrics.descent - metrics.ascent + 2f * LABEL_PADDING_Y * mDensity;
        final float left = Math.min(toX(primaries[2]) + 2f * mDensity,
                getWidth() - getPaddingRight() - width);
        final float top = Math.max(0f, toY(primaries[3]) - 4f * mDensity - height);
        bounds.set(left, top, left + width, top + height);
    }

    private void drawLabel(Canvas canvas, CharSequence label, RectF bounds) {
        final float radius = bounds.height() / 2f;
        canvas.drawRoundRect(bounds, radius, radius, mLabelBackground);
        final Paint.FontMetrics metrics = mLabel.getFontMetrics();
        canvas.drawText(label, 0, label.length(), bounds.left + LABEL_PADDING_X * mDensity,
                bounds.centerY() - (metrics.ascent + metrics.descent) / 2f, mLabel);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = event.getX();
                mDownY = event.getY();
                removeCallbacks(mStopCompare);
                postDelayed(mStartCompare, ViewConfiguration.getLongPressTimeout());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!mComparing && (Math.abs(event.getX() - mDownX) > mTouchSlop
                        || Math.abs(event.getY() - mDownY) > mTouchSlop)) {
                    // A scroll, not a hold.
                    removeCallbacks(mStartCompare);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(mStartCompare);
                setComparing(false, false);
                return true;
        }
        return false;
    }

    private void setComparing(boolean comparing, boolean fromTouch) {
        if (mComparing == comparing) {
            return;
        }
        mComparing = comparing;
        if (comparing) {
            if (fromTouch) {
                final ViewParent parent = getParent();
                if (parent != null) {
                    parent.requestDisallowInterceptTouchEvent(true);
                }
            }
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        } else {
            removeCallbacks(mStopCompare);
        }
        if (mCompareListener != null) {
            mCompareListener.onCompareChanged(comparing);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(mStartCompare);
        setComparing(false, false);
        if (mMorph != null) {
            mMorph.cancel();
            mMorph = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (!hasWindowFocus) {
            // A dialog or the shade took the touch stream: never leave the comparison on.
            removeCallbacks(mStartCompare);
            setComparing(false, false);
        }
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (isEnabled()) {
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                    AccessibilityNodeInfo.ACTION_LONG_CLICK,
                    getContext().getString(R.string.pe_color_lab_compare_action)));
        }
    }

    @Override
    public boolean performAccessibilityAction(int action, @Nullable Bundle arguments) {
        if (action == AccessibilityNodeInfo.ACTION_LONG_CLICK && isEnabled()) {
            setComparing(true, false);
            removeCallbacks(mStopCompare);
            postDelayed(mStopCompare, ACCESSIBILITY_COMPARE_MS);
            return true;
        }
        return super.performAccessibilityAction(action, arguments);
    }
}
