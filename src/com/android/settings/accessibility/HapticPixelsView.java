/*
 * Copyright (C) 2026 PixelExperience-Reborn
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.accessibility;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import com.android.settings.R;

/**
 * A grid of dots that a vibration runs through as a wave, from where the user touched it.
 *
 * <p>The wave follows the pulses of the vibration it shows, at the strength the user chose for
 * it: dots grow and take the accent color as the wave passes. Short touch effects are shown
 * slowed down, longer patterns in real time. With animations off, one frame of the wave is
 * shown and stays.
 */
public class HapticPixelsView extends View {
    static final int COLUMNS = 17;
    static final int ROWS = 7;

    /** How fast the wave travels, in dp per millisecond of the animation. */
    private static final float WAVE_SPEED_DP_PER_MS = 0.55f;
    /** Distance in dp over which the wave loses half its strength. */
    private static final float WAVE_FALLOFF_DP = 260f;
    /** Extra time for the wave to reach the far dots. */
    private static final long WAVE_TAIL_MS = 700;
    /**
     * The shortest a pulse is drawn, in ms of the animation: a tap of a few ms would otherwise
     * be over between two frames and never be seen. Only the drawing is stretched.
     */
    static final float MIN_PULSE_MS = 96;
    /** How long a held pulse takes to come in and to die away, in ms of the animation. */
    private static final float HELD_EDGE_MS = 40;

    /**
     * A pulse of a vibration: when it starts and how long it lasts, in ms. A tap swells and fades
     * within its length; a held pulse rises from one strength to another, then stays.
     */
    static final class Pulse {
        final float mStart;
        final float mLength;
        final float mFrom;
        final float mTo;
        /** For a held pulse, the part of its length it takes to reach {@link #mTo}. */
        final float mRise;
        final boolean mHeld;

        /** A tap that peaks at {@code amplitude}. */
        Pulse(float start, float length, float amplitude) {
            this(start, length, amplitude, amplitude, 0, false);
        }

        private Pulse(float start, float length, float from, float to, float rise,
                boolean held) {
            mStart = start;
            mLength = length;
            mFrom = from;
            mTo = to;
            mRise = rise;
            mHeld = held;
        }

        /**
         * A held pulse that goes from {@code from} to {@code to} over its first {@code rise} ms,
         * slowly at first, as ramping vibrations do, then stays at {@code to}.
         */
        static Pulse held(float start, float length, float from, float to, float rise) {
            return new Pulse(start, length, from, to, Math.min(1, rise / length), true);
        }

        float peak() {
            return Math.max(mFrom, mTo);
        }

        /** The strength {@code into} ms into the pulse, which is drawn over {@code length} ms. */
        float envelope(float into, float length) {
            final float progress = into / length;
            if (!mHeld) {
                return (float) Math.pow(Math.sin(Math.PI * progress), 0.7) * mFrom;
            }
            final float risen = mRise > 0 ? Math.min(1, progress / mRise) : 1;
            final float edge = Math.min(1, Math.min(into, length - into) / HELD_EDGE_MS);
            return (mFrom + (mTo - mFrom) * risen * risen) * edge;
        }
    }

    /**
     * The pulses of a vibration as the grid shows them: the vibration's first {@code window} ms
     * take {@code duration} ms of animation, and the dots swing at {@code carrierHz}.
     */
    static final class Pattern {
        final Pulse[] mPulses;
        final float mWindow;
        final float mDuration;
        final float mCarrierHz;

        Pattern(float window, float duration, float carrierHz, Pulse... pulses) {
            mPulses = pulses;
            mWindow = window;
            mDuration = duration;
            mCarrierHz = carrierHz;
        }

        /** How many times slower than the vibration the animation runs. */
        int slowdown() {
            return Math.max(1, Math.round(mDuration / mWindow));
        }
    }

    /** Called when the user touches the grid, with the point as fractions of the grid. */
    interface OnTapListener {
        void onTap(float x, float y);
    }

    private final Paint mDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mGrid = new RectF();
    private final float mDensity;
    private final int mIdleColor;
    private final int mActiveColor;

    @Nullable private OnTapListener mListener;
    @Nullable private ValueAnimator mAnimator;
    @Nullable private Pattern mPattern;
    private float mGain;
    /** Time in the animation, in ms; negative when no wave runs. */
    private float mTime = -1;
    private boolean mStill;
    private float mOriginX = 0.5f;
    private float mOriginY = 0.5f;
    private boolean mTouchOrigin;

    public HapticPixelsView(@NonNull Context context) {
        this(context, null);
    }

    public HapticPixelsView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mDensity = getResources().getDisplayMetrics().density;
        mIdleColor = context.getColor(R.color.pe_lab_track);
        mActiveColor = context.getColor(R.color.pe_lab_accent);
        mRingPaint.setStyle(Paint.Style.STROKE);
        mRingPaint.setStrokeWidth(2 * mDensity);
        mRingPaint.setColor(mActiveColor);
        setClickable(true);
        setFocusable(true);
    }

    void setOnTapListener(@Nullable OnTapListener listener) {
        mListener = listener;
    }

    /**
     * Runs the wave of a vibration from a point of the grid (fractions of its size), at a
     * strength from 0 (nothing runs) to 1.
     */
    void play(@NonNull Pattern pattern, float gain, float originX, float originY) {
        stop();
        mPattern = pattern;
        mGain = gain;
        mOriginX = originX;
        mOriginY = originY;
        if (gain <= 0 || pattern.mPulses.length == 0) {
            invalidate();
            return;
        }
        if (!ValueAnimator.areAnimatorsEnabled()) {
            // One frame of the wave, as it is in the middle of the first pulse.
            final Pulse first = pattern.mPulses[0];
            final float start = first.mStart / pattern.mWindow * pattern.mDuration;
            final float length = Math.max(MIN_PULSE_MS,
                    first.mLength / pattern.mWindow * pattern.mDuration);
            mStill = true;
            mTime = start + length / 2 + 160;
            invalidate();
            return;
        }
        mStill = false;
        final float end = pattern.mDuration + WAVE_TAIL_MS;
        mAnimator = ValueAnimator.ofFloat(0, end);
        mAnimator.setDuration((long) end);
        mAnimator.setInterpolator(new LinearInterpolator());
        mAnimator.addUpdateListener(animation -> {
            mTime = (float) animation.getAnimatedValue();
            invalidate();
        });
        mAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (mAnimator == animation) {
                    mAnimator = null;
                    mTime = -1;
                    invalidate();
                }
            }
        });
        mAnimator.start();
    }

    /** Stops the wave; a still frame stays until the next one. */
    void stop() {
        if (mAnimator != null) {
            final ValueAnimator animator = mAnimator;
            mAnimator = null;
            animator.cancel();
        }
        mTime = -1;
        mStill = false;
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // The grid sits under the name of the vibration and above the speed label.
        final float side = 24 * mDensity;
        mGrid.set(side, 86 * mDensity, w - side, h - 46 * mDensity);
        if (mGrid.height() < mDensity) {
            mGrid.set(side, 0, w - side, h);
        }
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (mGrid.isEmpty()) {
            return;
        }
        final float originX = mGrid.left + mOriginX * mGrid.width();
        final float originY = mGrid.top + mOriginY * mGrid.height();
        final float stepX = mGrid.width() / (COLUMNS - 1);
        final float stepY = mGrid.height() / (ROWS - 1);
        final float baseRadius = 3 * mDensity;
        final boolean running = mTime >= 0 && mPattern != null;
        for (int row = 0; row < ROWS; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                final float x = mGrid.left + column * stepX;
                final float y = mGrid.top + row * stepY;
                float level = 0;
                if (running) {
                    final float distance = (float) Math.hypot(x - originX, y - originY) / mDensity;
                    final float swing = signal(mTime - distance / WAVE_SPEED_DP_PER_MS, false);
                    level = Math.min(1, Math.abs(swing) * mGain / (1 + distance / WAVE_FALLOFF_DP));
                }
                mDotPaint.setColor(ColorUtils.blendARGB(mIdleColor, mActiveColor, level));
                canvas.drawCircle(x, y, baseRadius * (1 + 1.7f * level), mDotPaint);
            }
        }
        if (running) {
            final float envelope = signal(mTime, true) * mGain;
            if (envelope > 0) {
                mRingPaint.setAlpha(Math.round(255 * Math.min(1, envelope)));
                canvas.drawCircle(originX, originY,
                        14 * mDensity * (0.6f + envelope * 0.8f), mRingPaint);
            }
        }
    }

    /**
     * The swing of a dot reached by the wave at {@code time} ms of the animation, or with
     * {@code envelope} its strength without the swing.
     */
    private float signal(float time, boolean envelope) {
        final Pattern pattern = mPattern;
        if (time < 0 || pattern == null) {
            return 0;
        }
        float strength = 0;
        float swing = 0;
        for (Pulse pulse : pattern.mPulses) {
            final float start = pulse.mStart / pattern.mWindow * pattern.mDuration;
            final float length = Math.max(MIN_PULSE_MS,
                    pulse.mLength / pattern.mWindow * pattern.mDuration);
            final float into = time - start;
            if (into >= 0 && into <= length) {
                final float value = pulse.envelope(into, length);
                strength = Math.max(strength, value);
                swing += value * (float) Math.sin(
                        2 * Math.PI * pattern.mCarrierHz * (time - start) / 1000);
            }
        }
        return envelope || mStill ? strength : swing;
    }

    @Override
    public boolean onTouchEvent(@NonNull MotionEvent event) {
        if (!isEnabled()) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                setPressed(true);
                return true;
            case MotionEvent.ACTION_UP:
                setPressed(false);
                if (!mGrid.isEmpty()) {
                    mOriginX = clamp((event.getX() - mGrid.left) / mGrid.width());
                    mOriginY = clamp((event.getY() - mGrid.top) / mGrid.height());
                    mTouchOrigin = true;
                }
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                setPressed(false);
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        final boolean handled = super.performClick();
        if (!mTouchOrigin) {
            // A click without a touch (accessibility, keyboard) starts from the middle.
            mOriginX = 0.5f;
            mOriginY = 0.5f;
        }
        mTouchOrigin = false;
        if (mListener != null) {
            mListener.onTap(mOriginX, mOriginY);
        }
        return handled;
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return Button.class.getName();
    }

    private static float clamp(float value) {
        return Math.max(0, Math.min(1, value));
    }
}
