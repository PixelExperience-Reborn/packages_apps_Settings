/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.colorlab;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewOutlineProvider;

import androidx.annotation.Nullable;

/**
 * A reference image to judge colors by while adjusting them: citrus slices, a dusk landscape
 * or the user's wallpaper. The images are drawn in code at the size of the view.
 */
public class PreviewSceneView extends View {

    public static final int SCENE_CITRUS = 0;
    public static final int SCENE_DUSK = 1;
    public static final int SCENE_WALLPAPER = 2;

    /** The scenes are composed on this canvas and scaled to cover the view. */
    private static final float SCENE_WIDTH = 400f;
    private static final float SCENE_HEIGHT = 240f;

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();
    private final RectF mRect = new RectF();
    private final float mRadius;

    private int mScene = SCENE_CITRUS;
    /** The scene drawn once at the height of the view, cropped to its width when shown. */
    @Nullable
    private Bitmap mSceneBitmap;
    @Nullable
    private Bitmap mWallpaper;
    private int[] mFallbackColors = {0xff3d4a78, 0xffc9b3e0};

    public PreviewSceneView(Context context) {
        this(context, null);
    }

    public PreviewSceneView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mRadius = 22f * getResources().getDisplayMetrics().density;
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), mRadius);
            }
        });
        setClipToOutline(true);
    }

    public void setScene(int scene) {
        if (mScene != scene) {
            mScene = scene;
            releaseSceneBitmap();
            invalidate();
        }
    }

    /** The wallpaper to show, or {@code null} to show {@link #setFallbackColors} instead. */
    public void setWallpaper(@Nullable Bitmap wallpaper) {
        mWallpaper = wallpaper;
        invalidate();
    }

    /** Colors of the gradient shown when the wallpaper is not available (a live wallpaper). */
    public void setFallbackColors(int top, int bottom) {
        mFallbackColors = new int[] {top, bottom};
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final int w = getWidth();
        final int h = getHeight();
        if (w == 0 || h == 0) {
            return;
        }
        if (mScene == SCENE_WALLPAPER) {
            drawWallpaper(canvas, w, h);
            return;
        }
        if (mSceneBitmap == null || mSceneBitmap.getHeight() != h) {
            releaseSceneBitmap();
            final float scale = h / SCENE_HEIGHT;
            mSceneBitmap = Bitmap.createBitmap(Math.round(SCENE_WIDTH * scale), h,
                    Bitmap.Config.ARGB_8888);
            final Canvas sceneCanvas = new Canvas(mSceneBitmap);
            sceneCanvas.scale(scale, scale);
            if (mScene == SCENE_CITRUS) {
                drawCitrus(sceneCanvas);
            } else {
                drawDusk(sceneCanvas);
            }
        }
        drawCentered(canvas, mSceneBitmap, w, h);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        releaseSceneBitmap();
    }

    private void releaseSceneBitmap() {
        if (mSceneBitmap != null) {
            mSceneBitmap.recycle();
            mSceneBitmap = null;
        }
    }

    /** Draws the bitmap so that it covers the view, centered. */
    private void drawCentered(Canvas canvas, Bitmap bitmap, int w, int h) {
        final float scale = Math.max(w / (float) bitmap.getWidth(),
                h / (float) bitmap.getHeight());
        final Matrix matrix = new Matrix();
        matrix.setScale(scale, scale);
        matrix.postTranslate((w - bitmap.getWidth() * scale) / 2f,
                (h - bitmap.getHeight() * scale) / 2f);
        final BitmapShader shader =
                new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        shader.setLocalMatrix(matrix);
        mPaint.setShader(shader);
        canvas.drawRect(0, 0, w, h, mPaint);
        mPaint.setShader(null);
    }

    private void drawWallpaper(Canvas canvas, int w, int h) {
        final Bitmap wallpaper = mWallpaper;
        if (wallpaper == null || wallpaper.isRecycled()) {
            mFill.setShader(new LinearGradient(0, 0, 0, h, mFallbackColors[0],
                    mFallbackColors[1], Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, mFill);
            mFill.setShader(null);
            return;
        }
        drawCentered(canvas, wallpaper, w, h);
    }

    // ---- Citrus ---------------------------------------------------------------------------

    private void drawCitrus(Canvas c) {
        mFill.setShader(new LinearGradient(0, 0, SCENE_WIDTH, SCENE_HEIGHT,
                0xff0e3a4c, 0xff071a26, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, SCENE_WIDTH, SCENE_HEIGHT, mFill);
        mFill.setShader(null);

        drawLeaf(c, 255, 32, 70, -28, 0xff1f9d5c, 0xffa9f0c4);
        drawLeaf(c, 118, 196, 62, 160, 0xff27b36a, 0xffb5f5cf);
        drawSlice(c, 92, 78, 74, 0xfff07a10, 0xffffb347, 0xfffff1d6, 0xffffb23a, 0xffff7b0a,
                11, 0.2f);
        drawSlice(c, 214, 150, 82, 0xffd93a3f, 0xffff8a70, 0xffffe9e2, 0xffff6f7a, 0xffe52b4c,
                12, 0.05f);
        drawSlice(c, 335, 72, 62, 0xfff2c40c, 0xfffff07a, 0xfffffbe0, 0xffffe55c, 0xfff5c400,
                9, 0.4f);
        drawSlice(c, 352, 202, 52, 0xff3f9e1e, 0xff8fe05a, 0xfff1ffe0, 0xffa6eb5c, 0xff5cc021,
                9, 0.1f);
        drawBerry(c, 30, 190, 15);
        drawBerry(c, 54, 212, 13);
        drawBerry(c, 22, 222, 11);
        drawBerry(c, 290, 12, 12);
        drawBerry(c, 150, 230, 12);

        // Vignette.
        mFill.setShader(new RadialGradient(SCENE_WIDTH / 2f, SCENE_HEIGHT * 0.45f,
                SCENE_WIDTH * 0.7f, new int[] {0x00000000, 0x00000000, 0x73000000},
                new float[] {0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, SCENE_WIDTH, SCENE_HEIGHT, mFill);
        mFill.setShader(null);
    }

    private void drawShadow(Canvas c, float cx, float cy, float r) {
        mFill.setShader(new RadialGradient(cx, cy + 4f, r * 1.12f,
                new int[] {0x73000000, 0x73000000, 0x00000000},
                new float[] {0f, 0.82f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy + 4f, r * 1.12f, mFill);
        mFill.setShader(null);
    }

    private void drawSlice(Canvas c, float cx, float cy, float r, int rind, int rindHi,
            int pith, int flesh, int fleshDeep, int segments, float rotation) {
        drawShadow(c, cx, cy, r);
        // Rind, lit from the top left.
        mFill.setShader(new RadialGradient(cx - r * 0.3f, cy - r * 0.4f, r * 1.5f,
                rindHi, rind, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, mFill);
        mFill.setShader(null);
        // Pith.
        mFill.setColor(pith);
        c.drawCircle(cx, cy, r * 0.9f, mFill);
        // Segments.
        final float step = (float) (Math.PI * 2 / segments);
        final float gap = 0.045f;
        final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(1.2f);
        edge.setColor(withAlpha(fleshDeep, 0.35f));
        edge.setStrokeJoin(Paint.Join.ROUND);
        final Paint juice = new Paint(Paint.ANTI_ALIAS_FLAG);
        juice.setStyle(Paint.Style.STROKE);
        juice.setStrokeCap(Paint.Cap.ROUND);
        juice.setStrokeWidth(r * 0.035f);
        juice.setColor(withAlpha(Color.WHITE, 0.28f));
        mFill.setShader(new RadialGradient(cx, cy, r * 0.86f, new int[] {flesh, flesh, fleshDeep},
                new float[] {0f, 0.1f, 1f}, Shader.TileMode.CLAMP));
        for (int i = 0; i < segments; i++) {
            final float a0 = rotation + i * step + gap;
            final float a1 = rotation + (i + 1) * step - gap;
            wedge(cx, cy, r * 0.13f, r * 0.84f, a0, a1);
            c.drawPath(mPath, mFill);
            c.drawPath(mPath, edge);
            final float am = (a0 + a1) / 2f;
            c.drawLine(cx + r * 0.38f * cos(am - 0.05f), cy + r * 0.38f * sin(am - 0.05f),
                    cx + r * 0.7f * cos(am + 0.02f), cy + r * 0.7f * sin(am + 0.02f), juice);
        }
        mFill.setShader(null);
        mFill.setColor(withAlpha(pith, 0.9f));
        c.drawCircle(cx, cy, r * 0.1f, mFill);
        final Paint shine = new Paint(Paint.ANTI_ALIAS_FLAG);
        shine.setStyle(Paint.Style.STROKE);
        shine.setStrokeWidth(1.5f);
        shine.setColor(withAlpha(Color.WHITE, 0.18f));
        c.drawCircle(cx, cy, r * 0.985f, shine);
    }

    private void wedge(float cx, float cy, float r0, float r1, float a0, float a1) {
        final float deg0 = (float) Math.toDegrees(a0);
        final float sweep = (float) Math.toDegrees(a1 - a0);
        mPath.reset();
        mPath.moveTo(cx + r0 * cos(a0), cy + r0 * sin(a0));
        mRect.set(cx - r1, cy - r1, cx + r1, cy + r1);
        mPath.arcTo(mRect, deg0, sweep, false);
        mRect.set(cx - r0, cy - r0, cx + r0, cy + r0);
        mPath.arcTo(mRect, deg0 + sweep, -sweep, false);
        mPath.close();
    }

    private void drawLeaf(Canvas c, float x, float y, float len, float angle, int color,
            int vein) {
        c.save();
        c.translate(x, y);
        c.rotate(angle);
        mPath.reset();
        mPath.moveTo(0, 0);
        mPath.cubicTo(len * 0.3f, -len * 0.32f, len * 0.75f, -len * 0.3f, len, 0);
        mPath.cubicTo(len * 0.75f, len * 0.3f, len * 0.3f, len * 0.32f, 0, 0);
        mPath.close();
        c.save();
        c.translate(0, 4f);
        mFill.setColor(0x40000000);
        c.drawPath(mPath, mFill);
        c.restore();
        mFill.setColor(color);
        c.drawPath(mPath, mFill);
        final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setColor(withAlpha(vein, 0.8f));
        line.setStrokeWidth(1.6f);
        c.drawLine(len * 0.06f, 0, len * 0.92f, 0, line);
        line.setStrokeWidth(1f);
        line.setColor(withAlpha(vein, 0.55f));
        for (int i = 1; i < 5; i++) {
            final float t = i / 5.2f;
            c.drawLine(len * t, 0, len * (t + 0.12f), -len * 0.13f, line);
            c.drawLine(len * t, 0, len * (t + 0.12f), len * 0.13f, line);
        }
        c.restore();
    }

    private void drawBerry(Canvas c, float x, float y, float r) {
        drawShadow(c, x, y, r);
        mFill.setShader(new RadialGradient(x - r * 0.24f, y - r * 0.36f, r * 1.4f,
                new int[] {0xff6f86ff, 0xff2b3fd6, 0xff151d6b}, new float[] {0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, mFill);
        mFill.setShader(null);
        // The crown of the berry.
        mPath.reset();
        final float bx = x + r * 0.18f;
        final float by = y - r * 0.22f;
        for (int i = 0; i < 5; i++) {
            final double a = -Math.PI / 2 + i * 2 * Math.PI / 5;
            final float px = bx + r * 0.22f * (float) Math.cos(a);
            final float py = by + r * 0.22f * (float) Math.sin(a);
            if (i == 0) {
                mPath.moveTo(px, py);
            } else {
                mPath.lineTo(px, py);
            }
        }
        mPath.close();
        mFill.setColor(0xd90d1240);
        c.drawPath(mPath, mFill);
    }

    // ---- Dusk -----------------------------------------------------------------------------

    private void drawDusk(Canvas c) {
        // Sky.
        mFill.setShader(new LinearGradient(0, 0, 0, 150,
                new int[] {0xff1b1f5e, 0xff6a3fa0, 0xffe0567a, 0xffff9a52, 0xffffd27a},
                new float[] {0f, 0.38f, 0.62f, 0.82f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, SCENE_WIDTH, 150, mFill);
        mFill.setShader(null);
        // Stars.
        for (int i = 0; i < 26; i++) {
            final float x = (i * 97.3f) % SCENE_WIDTH;
            final float y = (i * 37.1f) % 52 + 4;
            mFill.setColor(withAlpha(Color.WHITE, 0.35f + (i % 4) * 0.12f));
            c.drawCircle(x, y, (i % 3) * 0.35f + 0.5f, mFill);
        }
        // Sun with its glow.
        mFill.setShader(new RadialGradient(262, 128, 58,
                new int[] {0xfffff6d8, 0xffffd27a, 0x00ff9a52}, new float[] {0f, 0.45f, 1f},
                Shader.TileMode.CLAMP));
        c.drawCircle(262, 128, 58, mFill);
        mFill.setShader(null);
        mFill.setColor(0xfffff3cf);
        c.drawCircle(262, 128, 21, mFill);
        // Ridges, far to near.
        drawRidge(c, 132, 46, 1.1f, 0xff8a3f8f);
        drawRidge(c, 140, 38, 2.6f, 0xff5e2d78);
        drawRidge(c, 150, 30, 4.1f, 0xff3a2160);
        drawRidge(c, 158, 20, 5.3f, 0xff22163f);
        // Lake and the reflection of the sun.
        mFill.setShader(new LinearGradient(0, 158, 0, SCENE_HEIGHT,
                new int[] {0xffff9a52, 0xffb2457c, 0xff3b2466, 0xff121233},
                new float[] {0f, 0.3f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 158, SCENE_WIDTH, SCENE_HEIGHT, mFill);
        mFill.setShader(null);
        for (int i = 0; i < 9; i++) {
            final float y = 166 + i * 8;
            final float hw = 34 - i * 3.2f;
            mFill.setColor(withAlpha(0xfffff3cf, 0.75f - i * 0.07f));
            mRect.set(262 - hw, y, 262 + hw, y + 2.2f);
            c.drawRoundRect(mRect, 1.1f, 1.1f, mFill);
        }
        final Paint shore = new Paint(Paint.ANTI_ALIAS_FLAG);
        shore.setColor(withAlpha(0xffffd9a0, 0.35f));
        shore.setStrokeWidth(1f);
        c.drawLine(0, 160, SCENE_WIDTH, 160, shore);
    }

    private void drawRidge(Canvas c, float base, float amp, float seed, int color) {
        final int n = 9;
        mPath.reset();
        mPath.moveTo(0, base);
        for (int i = 1; i <= n; i++) {
            final float x = SCENE_WIDTH * i / n;
            final float y = base - amp * (0.5f
                    + 0.5f * sin(seed + i * 1.7f) * cos(seed * 0.7f + i * 0.9f));
            final float px = SCENE_WIDTH * (i - 0.5f) / n;
            final float py = base - amp * (0.55f + 0.45f * sin(seed * 1.3f + i * 2.3f));
            mPath.quadTo(px, py, x, y);
        }
        mPath.lineTo(SCENE_WIDTH, 160);
        mPath.lineTo(0, 160);
        mPath.close();
        mFill.setColor(color);
        c.drawPath(mPath, mFill);
    }

    private static float sin(float a) {
        return (float) Math.sin(a);
    }

    private static float cos(float a) {
        return (float) Math.cos(a);
    }

    private static int withAlpha(int color, float alpha) {
        final int a = Math.round(Math.max(0f, Math.min(1f, alpha)) * Color.alpha(color));
        return (color & 0x00ffffff) | (a << 24);
    }
}
