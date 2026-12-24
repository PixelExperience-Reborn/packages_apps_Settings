/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.gestures;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import com.android.settings.R;

/**
 * The picture of System > Gestures > Three-finger screenshot: a phone on which three fingers
 * land, swipe down leaving a trail, the screen flashes, and the screenshot shrinks into the corner
 * as a thumbnail and leaves, over and over. Drawn in the Monet colors of the theme. With
 * animations off it shows the fingers halfway down, still.
 */
public class ThreeFingerScreenshotView extends View {
    // Sizes in dp, positions relative to the phone's center or the screen's top left.
    private static final float PHONE_W = 108;
    private static final float PHONE_H = 212;
    private static final float PHONE_CORNER = 22;
    private static final float SCREEN_INSET = 6;
    private static final float SCREEN_TOP = 8;
    private static final float SCREEN_BOTTOM = 8;
    private static final float[] FINGER_X = {-27, 0, 27};
    /** The middle finger is longer, so it lands higher. */
    private static final float[] FINGER_LIFT = {8, 0, 8};
    private static final float START_Y = 46;
    private static final float SWIPE = 92;
    private static final float DOT_R = 7;
    private static final float HALO_R = 12;
    private static final float RING_GROWTH = 14;
    private static final float TRAIL_W = 12;
    private static final float THUMB_SCALE = 0.4f;
    private static final float THUMB_INSET = 7;
    private static final float THUMB_CORNER = 8;
    /** Where the fingers are in the still picture, from 0 (landed) to 1 (done). */
    private static final float STILL_SWIPE = 0.6f;

    // The timeline of one loop, in seconds.
    private static final float LOOP_S = 3.8f;
    private static final float LAND_END = 0.3f;
    private static final float RING_START = 0.05f;
    private static final float RING_END = 0.55f;
    private static final float SWIPE_START = 0.4f;
    private static final float SWIPE_END = 1.1f;
    private static final float FADE_END = 1.3f;
    private static final float FLASH_START = 1.05f;
    private static final float FLASH_PEAK = 1.12f;
    private static final float FLASH_END = 1.45f;
    private static final float SHRINK_START = 1.1f;
    private static final float SHRINK_END = 1.75f;
    private static final float LEAVE_START = 2.85f;
    private static final float LEAVE_END = 3.25f;

    private static final float TRAIL_ALPHA = 0.45f;
    private static final float HALO_ALPHA = 0.26f;
    private static final float RING_ALPHA = 0.5f;
    private static final float FLASH_ALPHA = 0.8f;

    private final float mDp;
    private final Paint mBody = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mOutline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mScreen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mContent = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mDot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTrail = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFlash = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int mShadowAlpha;
    private final LinearGradient mTrailShader;
    private final Matrix mMatrix = new Matrix();
    private final RectF mRect = new RectF();
    private final RectF mScreenRect = new RectF();
    private final Path mScreenPath = new Path();
    private final Path mPath = new Path();

    /** Seconds into the loop. */
    private float mTime;
    private long mLastFrameNanos;

    public ThreeFingerScreenshotView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mDp = getResources().getDisplayMetrics().density;
        final int accent = context.getColor(R.color.pe_lab_accent);
        mBody.setColor(context.getColor(R.color.pe_lab_track));
        mOutline.setColor(context.getColor(R.color.pe_lab_on_surface_variant));
        mOutline.setStyle(Paint.Style.STROKE);
        mOutline.setStrokeWidth(2.5f * mDp);
        mScreen.setColor(context.getColor(R.color.pe_lab_selected));
        mContent.setColor(context.getColor(R.color.pe_lab_on_selected));
        mDot.setColor(accent);
        mRing.setColor(accent);
        mRing.setStyle(Paint.Style.STROKE);
        mRing.setStrokeWidth(2 * mDp);
        // A unit gradient, stretched over each trail with a local matrix: no allocation per frame.
        mTrailShader = new LinearGradient(0, 0, 0, 1,
                accent & 0x00ffffff, withAlpha(accent, TRAIL_ALPHA), Shader.TileMode.CLAMP);
        mTrail.setShader(mTrailShader);
        mTrail.setStyle(Paint.Style.STROKE);
        mTrail.setStrokeWidth(TRAIL_W * mDp);
        mTrail.setStrokeCap(Paint.Cap.ROUND);
        mFlash.setColor(Color.WHITE);
        final boolean night = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        mShadow.setColor(Color.BLACK);
        mShadowAlpha = Math.round(255 * (night ? 0.4f : 0.18f));
        mBorder.setColor(accent);
        mBorder.setStyle(Paint.Style.STROKE);
        mBorder.setStrokeWidth(2 * mDp);

        final float w = PHONE_W / 2 * mDp;
        final float h = PHONE_H / 2 * mDp;
        mScreenRect.set(-w + SCREEN_INSET * mDp, -h + SCREEN_TOP * mDp,
                w - SCREEN_INSET * mDp, h - SCREEN_BOTTOM * mDp);
        final float screenCorner = (PHONE_CORNER - SCREEN_INSET) * mDp;
        mScreenPath.addRoundRect(mScreenRect, screenCorner, screenCorner, Path.Direction.CW);
    }

    /** Starts the loop over each time the picture comes into view. */
    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        mLastFrameNanos = 0;
        if (isVisible) {
            mTime = 0;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final boolean motion = ValueAnimator.areAnimatorsEnabled();
        final long now = System.nanoTime();
        if (motion && mLastFrameNanos != 0) {
            mTime = (mTime + Math.min(0.05f, (now - mLastFrameNanos) / 1e9f)) % LOOP_S;
        }
        mLastFrameNanos = now;
        final float t = mTime;

        canvas.save();
        canvas.translate(getWidth() / 2f, getHeight() / 2f);
        drawPhone(canvas);

        canvas.save();
        canvas.clipPath(mScreenPath);
        canvas.drawRect(mScreenRect, mScreen);
        drawContent(canvas, mScreenRect.left, mScreenRect.top, mScreenRect.right, 1);
        // The camera hole: on the screen, but not in the screenshot.
        canvas.drawCircle(0, mScreenRect.top + 7 * mDp, 2.6f * mDp, mBody);
        drawFingers(canvas, t, motion);
        if (motion) {
            drawFlash(canvas, t);
            drawThumbnail(canvas, t);
        }
        canvas.restore();
        canvas.restore();

        if (motion && isShown()) {
            postInvalidateOnAnimation();
        }
    }

    private void drawPhone(Canvas canvas) {
        final float w = PHONE_W / 2 * mDp;
        final float h = PHONE_H / 2 * mDp;
        final float corner = PHONE_CORNER * mDp;
        mRect.set(-w, -h, w, h);
        canvas.drawRoundRect(mRect, corner, corner, mBody);
        canvas.drawRoundRect(mRect, corner, corner, mOutline);
    }

    /** Something like an app on the screen: a banner, a heading, lines of text and a card. */
    private void drawContent(Canvas canvas, float l, float t, float r, float alpha) {
        final float d = mDp;
        final float w = r - l;
        content(canvas, alpha, 0.16f, l + 8 * d, t + 20 * d, r - 8 * d, t + 60 * d, 10);
        content(canvas, alpha, 0.32f, l + 8 * d, t + 70 * d, l + 56 * d, t + 78 * d, 4);
        final float[][] lines = {{88, 76}, {100, 62}, {112, 70}};
        for (float[] line : lines) {
            final float right = l + 8 * d + Math.min(line[1] * d, w - 16 * d);
            content(canvas, alpha, 0.18f, l + 8 * d, t + line[0] * d, right,
                    t + (line[0] + 6) * d, 3);
        }
        content(canvas, alpha, 0.12f, l + 8 * d, t + 126 * d, r - 8 * d, t + 172 * d, 10);
        mContent.setAlpha(Math.round(255 * 0.28f * alpha));
        canvas.drawCircle(l + 24 * d, t + 149 * d, 8 * d, mContent);
        content(canvas, alpha, 0.22f, l + 38 * d, t + 142 * d, r - 18 * d, t + 147 * d, 2.5f);
        content(canvas, alpha, 0.14f, l + 38 * d, t + 152 * d, r - 30 * d, t + 157 * d, 2.5f);
    }

    private void content(Canvas canvas, float alpha, float shade, float l, float t, float r,
            float b, float cornerDp) {
        mContent.setAlpha(Math.round(255 * shade * alpha));
        mRect.set(l, t, r, b);
        canvas.drawRoundRect(mRect, cornerDp * mDp, cornerDp * mDp, mContent);
    }

    private void drawFingers(Canvas canvas, float t, boolean motion) {
        final float land = motion ? span(t, 0, LAND_END) : 1;
        final float fade = motion ? 1 - span(t, SWIPE_END, FADE_END) : 1;
        if (land <= 0 || fade <= 0) {
            return;
        }
        final float swipe = motion ? easeInOut(span(t, SWIPE_START, SWIPE_END)) : STILL_SWIPE;
        final float scale = motion ? easeOutBack(land) * (0.85f + 0.15f * fade) : 1;
        final float ring = motion ? span(t, RING_START, RING_END) : 1;
        for (int i = 0; i < FINGER_X.length; i++) {
            final float x = FINGER_X[i] * mDp;
            final float y0 = mScreenRect.top + (START_Y + FINGER_LIFT[i]) * mDp;
            final float y = y0 + SWIPE * swipe * mDp;
            if (y - y0 > mDp) {
                mMatrix.setScale(1, y - y0);
                mMatrix.postTranslate(0, y0);
                mTrailShader.setLocalMatrix(mMatrix);
                mTrail.setAlpha(Math.round(255 * fade));
                canvas.drawLine(x, y0, x, y, mTrail);
            }
            if (ring > 0 && ring < 1) {
                mRing.setAlpha(Math.round(255 * RING_ALPHA * (1 - ring)));
                canvas.drawCircle(x, y0, (DOT_R + RING_GROWTH * easeOut(ring)) * mDp, mRing);
            }
            mDot.setAlpha(Math.round(255 * HALO_ALPHA * fade));
            canvas.drawCircle(x, y, HALO_R * scale * mDp, mDot);
            mDot.setAlpha(Math.round(255 * fade));
            canvas.drawCircle(x, y, DOT_R * scale * mDp, mDot);
        }
    }

    private void drawFlash(Canvas canvas, float t) {
        final float flash = t < FLASH_PEAK ? span(t, FLASH_START, FLASH_PEAK)
                : 1 - span(t, FLASH_PEAK, FLASH_END);
        if (flash <= 0) {
            return;
        }
        mFlash.setAlpha(Math.round(255 * FLASH_ALPHA * flash));
        canvas.drawRect(mScreenRect, mFlash);
    }

    /** The screenshot shrinks from the whole screen into the bottom left corner, then leaves. */
    private void drawThumbnail(Canvas canvas, float t) {
        if (t < SHRINK_START || t >= LEAVE_END) {
            return;
        }
        final float shrink = easeOut(span(t, SHRINK_START, SHRINK_END));
        final float leave = easeIn(span(t, LEAVE_START, LEAVE_END));
        final float alpha = 1 - leave;
        final float scale = 1 + (THUMB_SCALE - 1) * shrink;
        final float sw = mScreenRect.width();
        final float sh = mScreenRect.height();
        final float inset = THUMB_INSET * mDp;
        final float left = mScreenRect.left + inset * shrink
                - leave * (sw * THUMB_SCALE + inset * 2);
        final float bottom = mScreenRect.bottom - inset * shrink;
        final float top = bottom - sh * scale;
        final float right = left + sw * scale;
        final float screenCorner = (PHONE_CORNER - SCREEN_INSET) * mDp;
        final float corner = screenCorner + (THUMB_CORNER * mDp - screenCorner) * shrink;

        mShadow.setAlpha(Math.round(mShadowAlpha * alpha));
        mRect.set(left, top + 2 * mDp, right, bottom + 2 * mDp);
        canvas.drawRoundRect(mRect, corner, corner, mShadow);

        canvas.save();
        mRect.set(left, top, right, bottom);
        mPath.reset();
        mPath.addRoundRect(mRect, corner, corner, Path.Direction.CW);
        canvas.clipPath(mPath);
        canvas.translate(left, top);
        canvas.scale(scale, scale);
        mScreen.setAlpha(Math.round(255 * alpha));
        canvas.drawRect(0, 0, sw, sh, mScreen);
        mScreen.setAlpha(255);
        drawContent(canvas, 0, 0, sw, alpha);
        canvas.restore();

        mBorder.setAlpha(Math.round(255 * alpha));
        mRect.set(left, top, right, bottom);
        canvas.drawRoundRect(mRect, corner, corner, mBorder);
    }

    private static int withAlpha(int color, float alpha) {
        return (Math.round(255 * alpha) << 24) | (color & 0x00ffffff);
    }

    private static float span(float t, float from, float to) {
        return Math.max(0, Math.min(1, (t - from) / (to - from)));
    }

    private static float easeInOut(float x) {
        return x < 0.5f ? 4 * x * x * x : 1 - (float) Math.pow(-2 * x + 2, 3) / 2;
    }

    private static float easeOut(float x) {
        return 1 - (float) Math.pow(1 - x, 3);
    }

    private static float easeIn(float x) {
        return x * x * x;
    }

    private static float easeOutBack(float x) {
        final float c1 = 1.70158f;
        final float c3 = c1 + 1;
        return 1 + c3 * (float) Math.pow(x - 1, 3) + c1 * (float) Math.pow(x - 1, 2);
    }
}
