/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.pausepoint;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.PathInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;

/**
 * A circle that grows while the user breathes in and shrinks while the user breathes out,
 * with two soft rings that trail it.
 */
public class PeBreathView extends View {

    /** Told when a breath changes direction and when all breaths are done. */
    public interface Listener {
        void onBreathIn();

        void onBreathOut();

        void onDone();
    }

    private static final long BREATH_IN_MILLIS = 4000;
    private static final long BREATH_OUT_MILLIS = 5000;
    private static final float SMALLEST = 0.42f;

    private final Paint mCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float mProgress;
    @Nullable private ValueAnimator mAnimator;
    @Nullable private Listener mListener;
    private int mBreathsLeft;
    private boolean mBreathingIn;

    public PeBreathView(@NonNull Context context) {
        this(context, null);
    }

    public PeBreathView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mCorePaint.setColor(MaterialColors.getColor(this,
                com.google.android.material.R.attr.colorPrimaryContainer));
        mRingPaint.setColor(MaterialColors.getColor(this,
                com.google.android.material.R.attr.colorPrimary));
        mRingPaint.setStyle(Paint.Style.STROKE);
        mRingPaint.setStrokeWidth(getResources().getDisplayMetrics().density * 2);
    }

    /** Starts {@code breaths} breaths, each in then out. */
    public void start(int breaths, @Nullable Listener listener) {
        stop();
        mListener = listener;
        mBreathsLeft = breaths;
        if (!ValueAnimator.areAnimatorsEnabled()) {
            // Animations are off: show the full circle and let the caller wait instead.
            mProgress = 1f;
            invalidate();
            return;
        }
        breathIn();
    }

    public void stop() {
        if (mAnimator != null) {
            mAnimator.removeAllListeners();
            mAnimator.cancel();
            mAnimator = null;
        }
    }

    private void breathIn() {
        mBreathingIn = true;
        if (mListener != null) {
            mListener.onBreathIn();
        }
        animateTo(1f, BREATH_IN_MILLIS);
    }

    private void breathOut() {
        mBreathingIn = false;
        if (mListener != null) {
            mListener.onBreathOut();
        }
        animateTo(0f, BREATH_OUT_MILLIS);
    }

    private void animateTo(float target, long duration) {
        mAnimator = ValueAnimator.ofFloat(mProgress, target);
        mAnimator.setDuration(duration);
        mAnimator.setInterpolator(new PathInterpolator(0.45f, 0f, 0.55f, 1f));
        mAnimator.addUpdateListener(animation -> {
            mProgress = (float) animation.getAnimatedValue();
            invalidate();
        });
        mAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (mBreathingIn) {
                    breathOut();
                } else if (--mBreathsLeft > 0) {
                    breathIn();
                } else {
                    mAnimator = null;
                    if (mListener != null) {
                        mListener.onDone();
                    }
                }
            }
        });
        mAnimator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        final float cx = getWidth() / 2f;
        final float cy = getHeight() / 2f;
        final float max = Math.min(cx, cy) - mRingPaint.getStrokeWidth();
        final float scale = SMALLEST + (1f - SMALLEST) * mProgress;
        final float radius = max * scale * 0.82f;
        mRingPaint.setAlpha((int) (60 + 60 * mProgress));
        canvas.drawCircle(cx, cy, Math.min(max, radius * 1.1f + max * 0.04f), mRingPaint);
        mRingPaint.setAlpha((int) (30 + 40 * mProgress));
        canvas.drawCircle(cx, cy, Math.min(max, radius * 1.22f + max * 0.06f), mRingPaint);
        canvas.drawCircle(cx, cy, radius, mCorePaint);
    }
}
