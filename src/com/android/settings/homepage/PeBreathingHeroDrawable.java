/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.homepage;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.PowerManager;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.android.settings.R;

/**
 * Background of the Wallpaper &amp; style banner of the homepage header, breathing: the
 * surface, the primary and tertiary glows, the ring and the disc of pe_home_hero_bg, in the
 * Monet colors of the current wallpaper (those of PeHeroBackground, the live card of the
 * Android version screen). Over one period the disc and the ring grow and
 * shrink (the ring a tenth of a period later), a thin ripple leaves the disc at the top of
 * each breath and fades, and the glows breathe in opposite phases.
 *
 * <p>It runs only while the banner is shown (the view passes its visibility on through
 * {@link #setVisible}) and animations are on; with animations off or battery saver on it
 * draws the still banner, which is also where every breath starts.
 */
public class PeBreathingHeroDrawable extends Drawable {
    @VisibleForTesting
    static final long PERIOD_MS = 4800;
    /** The ring follows the disc by this part of a period. */
    private static final float RING_LAG = 0.1f;
    /** The ripple leaves the disc at the top of its breath. */
    private static final float RIPPLE_OFFSET = 0.5f;
    /** CSS ease-in-out, between the rest and the top of a breath. */
    private static final Interpolator EASE = new PathInterpolator(0.42f, 0f, 0.58f, 1f);
    /** Quick start, long fade of the ripple. */
    private static final Interpolator RIPPLE = new PathInterpolator(0.2f, 0.6f, 0.35f, 1f);

    // Geometry of pe_home_hero_bg, in dp: corners, glows, and the ring (104 dp, 2 dp
    // stroke) and disc (56 dp) centred 80 dp from the end edge and 74 dp from the top.
    private static final float CORNER = 30f;
    private static final float GLOW_PRIMARY_RADIUS = 200f;
    private static final float GLOW_TERTIARY_RADIUS = 180f;
    private static final float CENTER_FROM_END = 80f;
    private static final float CENTER_FROM_TOP = 74f;
    private static final float RING_RADIUS = 51f;
    private static final float RING_STROKE = 2f;
    private static final float DISC_RADIUS = 28f;
    private static final float RIPPLE_STROKE = 1.5f;

    private final float mDensity;
    private final int mSurface;
    private final int mRing;
    private final int mRipple;
    private final RadialGradient mGlowPrimary;
    private final RadialGradient mGlowTertiary;
    @Nullable private final PowerManager mPowerManager;
    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mClip = new Path();
    private final ValueAnimator mAnimator = ValueAnimator.ofFloat(0f, 1f);

    private int mAlpha = 255;
    private boolean mAnimating;
    private float mPhase;
    /** Brings the first ripple in, so that the still banner turns live without a jump. */
    private float mWarm;

    public PeBreathingHeroDrawable(@NonNull Context context) {
        mDensity = context.getResources().getDisplayMetrics().density;
        mSurface = context.getColor(R.color.pe_firmware_hero_base);
        mRing = context.getColor(R.color.pe_home_ring);
        mRipple = context.getColor(R.color.pe_firmware_primary);
        mGlowPrimary = glow(context.getColor(R.color.pe_firmware_hero_primary),
                GLOW_PRIMARY_RADIUS * mDensity);
        mGlowTertiary = glow(context.getColor(R.color.pe_firmware_hero_tertiary),
                GLOW_TERTIARY_RADIUS * mDensity);
        mPowerManager = context.getSystemService(PowerManager.class);
        mStroke.setStyle(Paint.Style.STROKE);

        mAnimator.setDuration(PERIOD_MS);
        mAnimator.setRepeatCount(ValueAnimator.INFINITE);
        mAnimator.setInterpolator(null); // linear: the phase of the breath
        mAnimator.addUpdateListener(animation -> {
            if (getCallback() == null) {
                updateRunning();
                return;
            }
            mPhase = (float) animation.getAnimatedValue();
            // Kept once full, whether the play time counts from the start or each repeat.
            mWarm = Math.max(mWarm,
                    Math.min(1f, animation.getCurrentPlayTime() / (PERIOD_MS / 2f)));
            invalidateSelf();
        });
        // Not shown until a view shows it: it starts when the view passes it visible.
        super.setVisible(false, false);
    }

    /** A glow centred on (0, 0): its color fading to the same color, transparent. */
    private static RadialGradient glow(int color, float radius) {
        return new RadialGradient(0f, 0f, radius, color, color & 0x00ffffff,
                Shader.TileMode.CLAMP);
    }

    @Override
    public boolean setVisible(boolean visible, boolean restart) {
        final boolean changed = super.setVisible(visible, restart);
        updateRunning();
        return changed;
    }

    /** Starts or stops breathing after a change of battery saver or of the animations. */
    public void refresh() {
        updateRunning();
    }

    @VisibleForTesting
    boolean isAnimating() {
        return mAnimating;
    }

    private void updateRunning() {
        final boolean run = isVisible() && getCallback() != null
                && ValueAnimator.areAnimatorsEnabled()
                && (mPowerManager == null || !mPowerManager.isPowerSaveMode());
        if (run == mAnimating) {
            return;
        }
        mAnimating = run;
        mPhase = 0f;
        mWarm = 0f;
        if (run) {
            mAnimator.start();
        } else {
            mAnimator.cancel();
        }
        invalidateSelf();
    }

    /** 0 at rest, 1 at the top of the breath, eased both ways. */
    @VisibleForTesting
    static float breath(float phase) {
        return phase < 0.5f
                ? EASE.getInterpolation(phase * 2f)
                : 1f - EASE.getInterpolation(phase * 2f - 1f);
    }

    private static float wrap(float phase) {
        return phase - (float) Math.floor(phase);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final Rect bounds = getBounds();
        if (bounds.isEmpty()) {
            return;
        }
        final float w = bounds.width();
        final float h = bounds.height();
        final boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        final float b = mAnimating ? breath(mPhase) : 0f;
        final float ringBreath = mAnimating ? breath(wrap(mPhase - RING_LAG)) : 0f;

        final int save = canvas.save();
        canvas.translate(bounds.left, bounds.top);
        canvas.clipPath(mClip);

        mFill.setShader(null);
        mFill.setColor(mSurface);
        mFill.setAlpha(alpha(Color.alpha(mSurface) / 255f));
        canvas.drawRect(0f, 0f, w, h, mFill);

        // The glows: primary up at the end, tertiary rising from below, in opposite phases.
        drawGlow(canvas, mGlowPrimary, x(0.85f * w, w, rtl), 0.1f * h, 1f + 0.14f * b);
        drawGlow(canvas, mGlowTertiary, x(0.6f * w, w, rtl), 1.1f * h, 1f - 0.14f * b);

        final float cx = x(w - CENTER_FROM_END * mDensity, w, rtl);
        final float cy = CENTER_FROM_TOP * mDensity;
        if (mAnimating) {
            final float q = wrap(mPhase + RIPPLE_OFFSET);
            final float fade = q < 0.1f
                    ? RIPPLE.getInterpolation(q / 0.1f)
                    : 1f - RIPPLE.getInterpolation((q - 0.1f) / 0.9f);
            final float radius = DISC_RADIUS * mDensity * (1f + 1.7f * RIPPLE.getInterpolation(q));
            mStroke.setColor(mRipple);
            mStroke.setAlpha(alpha(0.85f * 0.55f * fade * mWarm));
            mStroke.setStrokeWidth(RIPPLE_STROKE * mDensity);
            canvas.drawCircle(cx, cy, radius, mStroke);
        }

        mStroke.setColor(mRing);
        mStroke.setAlpha(alpha(Color.alpha(mRing) / 255f));
        mStroke.setStrokeWidth(RING_STROKE * mDensity);
        canvas.drawCircle(cx, cy, RING_RADIUS * mDensity * (1f + 0.07f * ringBreath), mStroke);

        mFill.setColor(mRing);
        mFill.setAlpha(alpha(Color.alpha(mRing) / 255f));
        canvas.drawCircle(cx, cy, DISC_RADIUS * mDensity * (1f + 0.16f * b), mFill);

        canvas.restoreToCount(save);
    }

    private void drawGlow(Canvas canvas, Shader shader, float cx, float cy, float scale) {
        mFill.setShader(shader);
        mFill.setColor(Color.BLACK);
        mFill.setAlpha(mAlpha);
        final float radius = (shader == mGlowPrimary ? GLOW_PRIMARY_RADIUS : GLOW_TERTIARY_RADIUS)
                * mDensity;
        final int save = canvas.save();
        canvas.translate(cx, cy);
        canvas.scale(scale, scale);
        canvas.drawCircle(0f, 0f, radius, mFill);
        canvas.restoreToCount(save);
        mFill.setShader(null);
    }

    /** x measured from the left, mirrored for right-to-left layouts. */
    private static float x(float x, float width, boolean rtl) {
        return rtl ? width - x : x;
    }

    private int alpha(float fraction) {
        return Math.round(Math.max(0f, Math.min(1f, fraction)) * mAlpha);
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        final float corner = CORNER * mDensity;
        mClip.reset();
        mClip.addRoundRect(0f, 0f, bounds.width(), bounds.height(), corner, corner,
                Path.Direction.CW);
    }

    @Override
    public void getOutline(@NonNull Outline outline) {
        outline.setRoundRect(getBounds(), CORNER * mDensity);
    }

    @Override
    public boolean onLayoutDirectionChanged(int layoutDirection) {
        invalidateSelf();
        return true;
    }

    @Override
    public void setAlpha(int alpha) {
        if (mAlpha != alpha) {
            mAlpha = alpha;
            invalidateSelf();
        }
    }

    @Override
    public int getAlpha() {
        return mAlpha;
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        mFill.setColorFilter(colorFilter);
        mStroke.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
