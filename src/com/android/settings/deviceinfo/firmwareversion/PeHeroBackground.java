/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.firmwareversion;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.android.settings.R;

/**
 * Live background of the PixelExperience card: the primary and tertiary containers of the
 * wallpaper colors drift slowly over the card color as soft spots, one turn every
 * {@link #PERIOD_MS}. The card shows it while it is on screen and animations are on; with
 * animations off it stays still, as the former static gradient (drawable/pe_firmware_hero_bg).
 */
final class PeHeroBackground extends Drawable implements Animatable {
    @VisibleForTesting
    static final long PERIOD_MS = 12_000;
    // As the corners of drawable/pe_firmware_hero_bg.
    private static final float CORNER_RADIUS_DP = 28;
    // The gradients are drawn with this radius, then scaled to each spot.
    private static final float SHADER_RADIUS = 100;
    private static final double TAU = Math.PI * 2;

    /** A soft elliptic spot of one color; radii are fractions of the card size. */
    private static final class Spot {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Matrix matrix = new Matrix();
        final float radiusX;
        final float radiusY;

        Spot(int color, float alpha, float radiusX, float radiusY, float fadeOut) {
            int center = (color & 0x00ffffff) | (Math.round(alpha * 255) << 24);
            // Fade to the same color, fully transparent: no grey rim
            paint.setShader(new RadialGradient(0, 0, SHADER_RADIUS,
                    new int[] {center, color & 0x00ffffff}, new float[] {0, fadeOut},
                    Shader.TileMode.CLAMP));
            this.radiusX = radiusX;
            this.radiusY = radiusY;
        }
    }

    private final Paint mBasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Tertiary from the bottom end corner, primary from the top start corner, and a faint
    // tertiary in between; drawn last to first, the tertiary one on top.
    private final Spot mTertiary;
    private final Spot mPrimary;
    private final Spot mMiddle;
    private final float mCornerRadius;
    private final RectF mRect = new RectF();
    private final ValueAnimator mAnimator = ValueAnimator.ofFloat(0f, 1f);
    private float mPhase;

    PeHeroBackground(Context context) {
        mCornerRadius = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, CORNER_RADIUS_DP,
                context.getResources().getDisplayMetrics());
        mBasePaint.setColor(context.getColor(R.color.pe_firmware_hero_base));
        int primary = context.getColor(R.color.pe_firmware_hero_primary);
        int tertiary = context.getColor(R.color.pe_firmware_hero_tertiary);
        mTertiary = new Spot(tertiary, 0.95f, 0.95f, 0.80f, 0.62f);
        mPrimary = new Spot(primary, 1f, 1.15f, 0.75f, 0.70f);
        mMiddle = new Spot(tertiary, 0.35f, 0.70f, 0.60f, 0.60f);

        mAnimator.setDuration(PERIOD_MS);
        mAnimator.setRepeatCount(ValueAnimator.INFINITE);
        mAnimator.setInterpolator(new LinearInterpolator());
        mAnimator.addUpdateListener(animation -> {
            mPhase = (float) animation.getAnimatedValue();
            invalidateSelf();
        });
        // Hidden until the card is attached and shown: View then makes it visible, which
        // starts the animation (see setVisible).
        super.setVisible(false, false);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect bounds = getBounds();
        if (bounds.isEmpty()) {
            return;
        }
        mRect.set(bounds);
        canvas.drawRoundRect(mRect, mCornerRadius, mCornerRadius, mBasePaint);

        double w = TAU * mPhase;
        place(mMiddle, 0.50 + 0.30 * Math.cos(w + 2), 0.55 + 0.20 * Math.sin(w + 1), bounds);
        place(mPrimary, 0.18 + 0.22 * Math.sin(w), 0.12 + 0.16 * Math.cos(w), bounds);
        place(mTertiary, 0.80 + 0.18 * Math.cos(w), 0.88 + 0.10 * Math.sin(2 * w), bounds);
        canvas.drawRoundRect(mRect, mCornerRadius, mCornerRadius, mMiddle.paint);
        canvas.drawRoundRect(mRect, mCornerRadius, mCornerRadius, mPrimary.paint);
        canvas.drawRoundRect(mRect, mCornerRadius, mCornerRadius, mTertiary.paint);
    }

    /** Moves the spot to (x, y), fractions of the card from its start and top edges. */
    private void place(Spot spot, double x, double y, Rect bounds) {
        if (getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) {
            x = 1 - x;
        }
        float width = bounds.width();
        float height = bounds.height();
        spot.matrix.setScale(spot.radiusX * width / SHADER_RADIUS,
                spot.radiusY * height / SHADER_RADIUS);
        spot.matrix.postTranslate(bounds.left + (float) x * width,
                bounds.top + (float) y * height);
        spot.paint.getShader().setLocalMatrix(spot.matrix);
    }

    @Override
    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (visible) {
            start();
        } else {
            stop();
        }
        return changed;
    }

    /** Runs the drift from where it stopped; with animations off the card stays still. */
    @Override
    public void start() {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        if (mAnimator.isPaused()) {
            mAnimator.resume();
        } else if (!mAnimator.isStarted()) {
            mAnimator.start();
        }
    }

    @Override
    public void stop() {
        if (mAnimator.isStarted()) {
            mAnimator.pause();
        }
    }

    @Override
    public boolean isRunning() {
        return mAnimator.isStarted() && !mAnimator.isPaused();
    }

    @VisibleForTesting
    float getPhase() {
        return mPhase;
    }

    @Override
    public void setAlpha(int alpha) {
        // The card is drawn as it is: its colors already come from the wallpaper
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        // As setAlpha
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
