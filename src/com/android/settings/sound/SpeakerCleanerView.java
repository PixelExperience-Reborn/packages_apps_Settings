/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.sound;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import com.android.settings.R;

import java.util.Random;

/**
 * The picture of the speaker cleaner: a phone held upright, its speaker at the bottom.
 *
 * <p>Before a run the phone rocks slowly between two curved arrows, the way to shake it. During a
 * run it shakes fast, sound waves leave its speaker, drops of water fly out of the grille, and a
 * ring around it fills with the progress. After a run its screen shows a check mark. With
 * animations off (Remove animations) the phone stands still and only the ring moves.
 */
public class SpeakerCleanerView extends View {
    // Sizes in dp.
    private static final float PHONE_W = 76;
    private static final float PHONE_H = 150;
    private static final float PHONE_CORNER = 16;
    private static final float ARROW_RADIUS = 96;
    private static final float RING_RADIUS = 118;
    private static final float RING_WIDTH = 6;

    private static final float IDLE_SWING_DEG = 7;
    private static final float IDLE_PERIOD_S = 1.8f;
    private static final float SHAKE_SWING_DEG = 9;
    private static final float SHAKE_PERIOD_S = 0.36f;
    private static final float WAVE_PERIOD_S = 0.6f;
    private static final float MIX_S = 0.25f;

    private static final float DROPS_PER_S = 24;
    private static final float DROP_LIFE_S = 0.8f;
    private static final float GRAVITY_DP = 520;
    private static final int MAX_DROPS = 40;
    // x, y, vx, vy (px, px/s), age (s), radius (px)
    private static final int DROP_FIELDS = 6;

    private final float mDp;
    private final Paint mBody = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mOutline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mScreen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mGlyph = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mGrille = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mAccent = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTrack = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mDrop = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();
    private final Path mPath = new Path();
    private final Random mRandom = new Random();
    private final float[] mDrops = new float[MAX_DROPS * DROP_FIELDS];

    private boolean mRunning;
    private boolean mDone;
    private float mProgress;
    /** 0 before a run, 1 during it, eased in between. */
    private float mMix;
    private float mIdlePhase;
    private float mShakePhase;
    private float mWavePhase;
    private float mSpawn;
    private int mDropCount;
    private long mLastFrameNanos;

    public SpeakerCleanerView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mDp = getResources().getDisplayMetrics().density;
        mBody.setColor(context.getColor(R.color.pe_lab_track));
        mOutline.setColor(context.getColor(R.color.pe_lab_on_surface_variant));
        mOutline.setStyle(Paint.Style.STROKE);
        mOutline.setStrokeWidth(2.5f * mDp);
        mScreen.setColor(context.getColor(R.color.pe_lab_selected));
        mGlyph.setColor(context.getColor(R.color.pe_lab_on_selected));
        mGlyph.setStrokeWidth(3 * mDp);
        mGlyph.setStrokeCap(Paint.Cap.ROUND);
        mGlyph.setStrokeJoin(Paint.Join.ROUND);
        mGrille.setColor(context.getColor(R.color.pe_lab_on_surface_variant));
        mAccent.setColor(context.getColor(R.color.pe_lab_accent));
        mAccent.setStyle(Paint.Style.STROKE);
        mAccent.setStrokeCap(Paint.Cap.ROUND);
        mAccent.setStrokeJoin(Paint.Join.ROUND);
        mTrack.setColor(context.getColor(R.color.pe_lab_outline));
        mTrack.setStyle(Paint.Style.STROKE);
        mTrack.setStrokeWidth(RING_WIDTH * mDp);
        mDrop.setColor(context.getColor(R.color.pe_lab_accent));
    }

    void setRunning(boolean running) {
        if (mRunning != running) {
            mRunning = running;
            if (running) {
                mDone = false;
            }
            invalidate();
        }
    }

    void setDone(boolean done) {
        if (mDone != done) {
            mDone = done;
            invalidate();
        }
    }

    void setProgress(float progress) {
        if (mProgress != progress) {
            mProgress = progress;
            invalidate();
        }
    }

    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        mLastFrameNanos = 0;
        if (isVisible) {
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final boolean motion = ValueAnimator.areAnimatorsEnabled();
        final long now = System.nanoTime();
        final float dt = mLastFrameNanos == 0 ? 0 : Math.min(0.05f, (now - mLastFrameNanos) / 1e9f);
        mLastFrameNanos = now;
        step(dt, motion);

        final float cx = getWidth() / 2f;
        final float cy = getHeight() / 2f;
        // After a run the phone stands still to show the check mark.
        final float idleSwing = mDone ? 0 : IDLE_SWING_DEG;
        final float angle = motion ? (1 - mMix) * idleSwing * sin(mIdlePhase)
                + mMix * SHAKE_SWING_DEG * sin(mShakePhase) : 0;

        drawRing(canvas, cx, cy);
        drawArrows(canvas, cx, cy);
        drawDrops(canvas);

        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate(angle);
        drawWaves(canvas, motion);
        drawPhone(canvas);
        canvas.restore();

        final boolean still = mDone && !mRunning && mMix == 0 && mDropCount == 0;
        if (motion && isShown() && !still) {
            postInvalidateOnAnimation();
        }
    }

    private void step(float dt, boolean motion) {
        final float target = mRunning ? 1 : 0;
        mMix = target > mMix ? Math.min(target, mMix + dt / MIX_S)
                : Math.max(target, mMix - dt / MIX_S);
        if (!motion) {
            mMix = target;
            mDropCount = 0;
            return;
        }
        mIdlePhase = (mIdlePhase + dt / IDLE_PERIOD_S) % 1f;
        mShakePhase = (mShakePhase + dt / SHAKE_PERIOD_S) % 1f;
        mWavePhase = (mWavePhase + dt / WAVE_PERIOD_S) % 1f;

        // Move and age the drops, dropping the spent ones.
        int kept = 0;
        for (int i = 0; i < mDropCount; i++) {
            final int from = i * DROP_FIELDS;
            final float age = mDrops[from + 4] + dt;
            if (age >= DROP_LIFE_S) {
                continue;
            }
            final int to = kept++ * DROP_FIELDS;
            mDrops[to + 3] = mDrops[from + 3] + GRAVITY_DP * mDp * dt;
            mDrops[to + 2] = mDrops[from + 2];
            mDrops[to] = mDrops[from] + mDrops[to + 2] * dt;
            mDrops[to + 1] = mDrops[from + 1] + mDrops[to + 3] * dt;
            mDrops[to + 4] = age;
            mDrops[to + 5] = mDrops[from + 5];
        }
        mDropCount = kept;

        if (!mRunning) {
            mSpawn = 0;
            return;
        }
        mSpawn += dt * DROPS_PER_S;
        final float angle = (float) Math.toRadians(SHAKE_SWING_DEG * sin(mShakePhase));
        while (mSpawn >= 1 && mDropCount < MAX_DROPS) {
            mSpawn -= 1;
            // Out of the grille, along the phone's down direction, spread to the sides.
            final double dir = angle + Math.toRadians((mRandom.nextFloat() - 0.5f) * 100);
            final float speed = (110 + mRandom.nextFloat() * 70) * mDp;
            final float gx = (mRandom.nextFloat() - 0.5f) * PHONE_W * 0.4f * mDp;
            final float gy = PHONE_H / 2 * mDp;
            final int at = mDropCount++ * DROP_FIELDS;
            final double cos = Math.cos(angle);
            final double sin = Math.sin(angle);
            mDrops[at] = getWidth() / 2f + (float) (gx * cos - gy * sin);
            mDrops[at + 1] = getHeight() / 2f + (float) (gx * sin + gy * cos);
            mDrops[at + 2] = (float) (-Math.sin(dir) * speed);
            mDrops[at + 3] = (float) (Math.cos(dir) * speed);
            mDrops[at + 4] = 0;
            mDrops[at + 5] = (3 + mRandom.nextFloat() * 2) * mDp;
        }
        if (mSpawn > 1) {
            mSpawn = 1;
        }
    }

    private void drawRing(Canvas canvas, float cx, float cy) {
        if (mMix <= 0 && mProgress <= 0) {
            return;
        }
        final float r = RING_RADIUS * mDp;
        mRect.set(cx - r, cy - r, cx + r, cy + r);
        final int alpha = Math.round(255 * Math.max(mMix, mDone ? 1 : 0));
        mTrack.setAlpha(alpha);
        canvas.drawOval(mRect, mTrack);
        if (mProgress > 0) {
            mAccent.setStrokeWidth(RING_WIDTH * mDp);
            mAccent.setAlpha(alpha);
            canvas.drawArc(mRect, -90, 360 * mProgress, false, mAccent);
        }
    }

    /** Two curved double arrows, above and below the phone, that show how to rock it. */
    private void drawArrows(Canvas canvas, float cx, float cy) {
        final float fade = (1 - mMix) * (mDone ? 0 : 1);
        if (fade <= 0) {
            return;
        }
        mAccent.setAlpha(Math.round(255 * fade));
        mAccent.setStrokeWidth(3 * mDp);
        final float r = ARROW_RADIUS * mDp;
        mRect.set(cx - r, cy - r, cx + r, cy + r);
        for (float middle : new float[] {-90, 90}) {
            canvas.drawArc(mRect, middle - 22, 44, false, mAccent);
            arrowHead(canvas, cx, cy, r, middle - 22, -1);
            arrowHead(canvas, cx, cy, r, middle + 22, 1);
        }
    }

    /** A chevron at the given end of an arc, pointing along it. */
    private void arrowHead(Canvas canvas, float cx, float cy, float r, float deg, int way) {
        final double a = Math.toRadians(deg);
        final float x = cx + (float) (r * Math.cos(a));
        final float y = cy + (float) (r * Math.sin(a));
        // The tangent in the direction the arc runs out.
        final float tx = (float) -Math.sin(a) * way;
        final float ty = (float) Math.cos(a) * way;
        final float len = 8 * mDp;
        mPath.reset();
        mPath.moveTo(x - tx * len + ty * len * 0.75f, y - ty * len - tx * len * 0.75f);
        mPath.lineTo(x, y);
        mPath.lineTo(x - tx * len - ty * len * 0.75f, y - ty * len + tx * len * 0.75f);
        canvas.drawPath(mPath, mAccent);
    }

    private void drawDrops(Canvas canvas) {
        for (int i = 0; i < mDropCount; i++) {
            final int at = i * DROP_FIELDS;
            mDrop.setAlpha(Math.round(255 * (1 - mDrops[at + 4] / DROP_LIFE_S)));
            canvas.drawCircle(mDrops[at], mDrops[at + 1], mDrops[at + 5], mDrop);
        }
    }

    /** Sound waves leaving the grille, in the phone's frame. */
    private void drawWaves(Canvas canvas, boolean motion) {
        if (mMix <= 0) {
            return;
        }
        final float gy = PHONE_H / 2 * mDp;
        mAccent.setStrokeWidth(2.5f * mDp);
        for (int i = 0; i < 3; i++) {
            final float phase = motion ? (mWavePhase + i / 3f) % 1f : (i + 1) / 4f;
            final float r = (10 + phase * 26) * mDp;
            mAccent.setAlpha(Math.round(255 * mMix * (1 - phase)));
            mRect.set(-r, gy - r, r, gy + r);
            canvas.drawArc(mRect, 50, 80, false, mAccent);
        }
    }

    private void drawPhone(Canvas canvas) {
        final float w = PHONE_W / 2 * mDp;
        final float h = PHONE_H / 2 * mDp;
        final float corner = PHONE_CORNER * mDp;
        mRect.set(-w, -h, w, h);
        canvas.drawRoundRect(mRect, corner, corner, mBody);
        canvas.drawRoundRect(mRect, corner, corner, mOutline);

        // The screen, with room for the grille below it.
        final float inset = 6 * mDp;
        mRect.set(-w + inset, -h + 8 * mDp, w - inset, h - 18 * mDp);
        final float screenCorner = corner - inset;
        canvas.drawRoundRect(mRect, screenCorner, screenCorner, mScreen);
        if (mDone) {
            drawCheck(canvas, mRect.centerX(), mRect.centerY());
        } else {
            drawWaterDrop(canvas, mRect.centerX(), mRect.centerY());
        }

        final float grilleY = h - 9 * mDp;
        for (int i = -2; i <= 2; i++) {
            canvas.drawCircle(i * 6 * mDp, grilleY, 1.6f * mDp, mGrille);
        }
    }

    /** A drop of water: a circle drawn up to a point. */
    private void drawWaterDrop(Canvas canvas, float x, float y) {
        final float r = 9 * mDp;
        final float cy = y + 4 * mDp;
        mPath.reset();
        mPath.moveTo(x, cy - 2.2f * r);
        mPath.cubicTo(x + 0.35f * r, cy - 1.4f * r, x + r, cy - 0.8f * r, x + r, cy);
        mPath.arcTo(x - r, cy - r, x + r, cy + r, 0, 180, false);
        mPath.cubicTo(x - r, cy - 0.8f * r, x - 0.35f * r, cy - 1.4f * r, x, cy - 2.2f * r);
        mPath.close();
        mGlyph.setStyle(Paint.Style.FILL);
        canvas.drawPath(mPath, mGlyph);
    }

    private void drawCheck(Canvas canvas, float x, float y) {
        final float s = 10 * mDp;
        mPath.reset();
        mPath.moveTo(x - s, y);
        mPath.lineTo(x - 0.3f * s, y + 0.7f * s);
        mPath.lineTo(x + s, y - 0.65f * s);
        mGlyph.setStyle(Paint.Style.STROKE);
        canvas.drawPath(mPath, mGlyph);
    }

    private static float sin(float turns) {
        return (float) Math.sin(2 * Math.PI * turns);
    }
}
