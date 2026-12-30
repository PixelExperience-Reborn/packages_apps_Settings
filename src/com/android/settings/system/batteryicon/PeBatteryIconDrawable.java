/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.batteryicon;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.PathParser;

/**
 * The battery icon as SystemUI draws it in the status bar, for the settings that choose its look.
 * The shapes, sizes and colours are those of UnifiedBattery and BatteryIndicator
 * (statusbar/pipeline/battery/ui/composable) and have to follow them: this is only a picture of
 * the icon, SystemUI has no drawable to load.
 *
 * <p>It is drawn in its own height in the middle of its bounds, and smaller only if they have no
 * room for it. With a tint it has one colour, like the other icons of the page, and what is behind
 * it shows through the digits inside of the battery.
 */
final class PeBatteryIconDrawable extends Drawable {
    static final int STATE_NORMAL = 0;
    static final int STATE_CHARGING = 1;
    static final int STATE_BATTERY_SAVER = 2;

    /** The battery is red from here down. */
    private static final int CRITICAL_LEVEL = 20;

    // All sizes are for a canvas as high as the battery.
    private static final float HEIGHT = 13f;
    private static final float BATTERY_WIDTH = 24f;
    private static final float BATTERY_RADIUS = 4f;
    private static final float CAP_START = 25f;
    private static final float CAP_WIDTH = 1.5f;
    private static final float CUTOUT = 2f;
    private static final float GLYPH_GAP = 0.8f;
    private static final float RING_STROKE = 2f;
    private static final float PERCENT_SCALE_X = 1.2f;
    private static final float PERCENT_SCALE_Y = 1.34f;
    private static final float DIGITS_TO_SIGN = 1.55f;
    private static final float SIGN_WIDTH = 6.6f;
    private static final float SIGN_HEIGHT = 6.8f;
    private static final float SIGN_STROKE = 1.25f;
    private static final float SIGN_CIRCLE_RADIUS = 1.12f;
    private static final float SIGN_BASE_LINE = 6f;
    private static final float MARK_TO_RING = 2.1f;
    private static final float MARK_TO_PERCENT = 2.4f;
    private static final float RING_TO_PERCENT = 4f;
    private static final float BATTERY_TO_PERCENT = 3.5f;

    /** A shape of BatteryGlyph and its size. */
    private record Glyph(Path path, float width, float height) {
        Glyph(String path, float width, float height) {
            this(PathParser.createPathFromPathData(path), width, height);
        }
    }

    private static final Glyph BOLT = new Glyph(
            "M7.672,3.375L4.302,3.375L5.038,0.563C5.113,0.281 4.91,0 4.633,0C4.515,0 4.398,0.056 "
            + "4.324,0.146L0.09,5.051C-0.102,5.276 0.047,5.625 0.335,5.625L3.705,5.625L2.969,"
            + "8.438C2.895,8.719 3.097,9 3.374,9C3.492,9 3.609,8.944 3.684,8.854L7.917,3.949"
            + "C8.109,3.724 7.96,3.375 7.672,3.375Z", 8f, 9f);
    private static final Glyph PLUS = new Glyph(
            "M4.248,0C4.745,0 5.148,0.403 5.148,0.9V3.35H7.6C8.097,3.35 8.5,3.753 8.5,4.25C8.5,"
            + "4.747 8.097,5.149 7.6,5.149H5.148V7.6C5.148,8.097 4.745,8.5 4.248,8.5C3.751,8.5 "
            + "3.349,8.097 3.349,7.6V5.149H0.9C0.403,5.149 0,4.747 0,4.25C0,3.753 0.403,3.35 "
            + "0.9,3.35H3.349V0.9C3.349,0.403 3.751,0 4.248,0Z", 8.5f, 8.5f);
    private static final Glyph CAP = new Glyph(
            "M0.3333,-0.0037L0,-0.0037L0,6.0234L0.3333,6.0234C0.9777,6.0234 1.5,5.5011 1.5,4.8567"
            + "L1.5,1.163C1.5,0.5187 0.9777,-0.0037 0.3333,-0.0037Z", CAP_WIDTH, 6.03f);
    /** The digits of {@link #SAMPLE_LEVEL} and {@link #SAMPLE_LOW_LEVEL}: no others are shown. */
    private static final Glyph ONE = new Glyph(
            "M3.062,8.75C2.834,8.75 2.638,8.668 2.474,8.504C2.314,8.34 2.234,8.142 2.234,7.91"
            + "L2.234,2.252L1.16,3.032C0.996,3.148 0.816,3.19 0.62,3.158C0.424,3.126 0.266,3.032 "
            + "0.146,2.876C0.026,2.716 -0.018,2.534 0.014,2.33C0.046,2.126 0.146,1.966 0.314,1.85"
            + "L2.642,0.17C2.698,0.126 2.76,0.086 2.828,0.05C2.9,0.014 2.992,-0.004 3.104,-0.004"
            + "C3.328,-0.004 3.516,0.076 3.668,0.236C3.82,0.392 3.896,0.584 3.896,0.812L3.896,7.91"
            + "C3.896,8.142 3.814,8.34 3.65,8.504C3.486,8.668 3.29,8.75 3.062,8.75Z",
            3.89f, 8.75f);
    private static final Glyph TWO = new Glyph(
            "M0.922,8.8C0.662,8.8 0.442,8.714 0.262,8.542C0.086,8.366 -0.002,8.152 -0.002,7.9C"
            + "-0.002,7.756 0.028,7.628 0.088,7.516C0.148,7.404 0.218,7.31 0.298,7.234L2.77,4.762"
            + "C3.166,4.378 3.482,4.022 3.718,3.694C3.958,3.366 4.078,3.038 4.078,2.71C4.078,"
            + "2.358 3.97,2.076 3.754,1.864C3.542,1.648 3.248,1.54 2.872,1.54C2.628,1.54 2.426,"
            + "1.578 2.266,1.654C2.106,1.73 1.96,1.84 1.828,1.984C1.696,2.124 1.58,2.276 1.48,"
            + "2.44C1.384,2.604 1.244,2.714 1.06,2.77C0.88,2.822 0.696,2.804 0.508,2.716C0.324,"
            + "2.624 0.2,2.478 0.136,2.278C0.072,2.078 0.094,1.854 0.202,1.606C0.31,1.358 0.494,"
            + "1.104 0.754,0.844C1.018,0.58 1.328,0.374 1.684,0.226C2.04,0.074 2.462,-0.002 2.95,"
            + "-0.002C3.79,-0.002 4.47,0.242 4.99,0.73C5.514,1.218 5.776,1.842 5.776,2.602C5.776,"
            + "3.094 5.664,3.544 5.44,3.952C5.216,4.36 4.848,4.806 4.336,5.29L2.308,7.258L2.326,"
            + "7.3L5.314,7.3C5.522,7.3 5.7,7.374 5.848,7.522C5.996,7.67 6.07,7.846 6.07,8.05C"
            + "6.07,8.254 5.996,8.43 5.848,8.578C5.7,8.726 5.522,8.8 5.314,8.8L0.922,8.8Z",
            6.07f, 8.8f);
    private static final Glyph FIVE = new Glyph(
            "M2.94,8.794C2.392,8.794 1.92,8.71 1.524,8.542C1.132,8.374 0.8,8.14 0.528,7.84C"
            + "0.26,7.54 0.096,7.27 0.036,7.03C-0.024,6.79 -0.008,6.586 0.084,6.418C0.176,6.25 "
            + "0.306,6.134 0.474,6.07C0.642,6.006 0.808,5.998 0.972,6.046C1.14,6.094 1.266,6.188 "
            + "1.35,6.328C1.434,6.468 1.542,6.618 1.674,6.778C1.81,6.934 1.976,7.06 2.172,7.156C"
            + "2.368,7.252 2.606,7.3 2.886,7.3C3.346,7.3 3.716,7.164 3.996,6.892C4.276,6.62 "
            + "4.416,6.256 4.416,5.8C4.416,5.36 4.278,5.006 4.002,4.738C3.726,4.47 3.38,4.336 "
            + "2.964,4.336C2.728,4.336 2.522,4.38 2.346,4.468C2.17,4.552 2.03,4.632 1.926,4.708C"
            + "1.77,4.808 1.608,4.876 1.44,4.912C1.276,4.948 1.094,4.926 0.894,4.846C0.682,4.762 "
            + "0.516,4.614 0.396,4.402C0.28,4.19 0.236,3.968 0.264,3.736L0.624,0.904C0.652,0.656 "
            + "0.766,0.444 0.966,0.268C1.166,0.088 1.392,-0.002 1.644,-0.002L4.89,-0.002C5.098,"
            + "-0.002 5.274,0.072 5.418,0.22C5.566,0.364 5.64,0.536 5.64,0.736C5.64,0.94 5.566,"
            + "1.114 5.418,1.258C5.274,1.402 5.098,1.474 4.89,1.474L1.956,1.474L1.692,3.538L"
            + "1.734,3.55C1.95,3.374 2.194,3.238 2.466,3.142C2.742,3.042 3.052,2.992 3.396,2.992C"
            + "4.16,2.992 4.796,3.256 5.304,3.784C5.816,4.312 6.072,4.99 6.072,5.818C6.072,6.698 "
            + "5.782,7.414 5.202,7.966C4.626,8.518 3.872,8.794 2.94,8.794Z",
            6.07f, 8.8f);

    /** The levels to show with digits. */
    static final int SAMPLE_LEVEL = 52;
    static final int SAMPLE_LOW_LEVEL = 12;

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final PorterDuffXfermode mClear = new PorterDuffXfermode(PorterDuff.Mode.CLEAR);
    private final Path mShape = new Path();
    private final Matrix mMatrix = new Matrix();

    private final int mStyle;
    private final int mPercent;
    private final int mLevel;
    private final Glyph[] mDigits;
    @Nullable private final Glyph mMark;
    /** Width of the icon on a canvas HEIGHT high, and pixels for each unit of it. */
    private final float mWidth;
    private final float mScale;

    /** The colours for the state; the digits inside of the battery have one of their own. */
    private final int mContent;
    private final int mFill;
    private final int mTrack;
    private final int mMarkColor;
    private final int mInnerDigits;

    @Nullable private ColorStateList mTint;
    private int mAlpha = 255;

    /**
     * @param style one of the STYLE_ values of {@link PeBatteryIcon}
     * @param percent one of its PERCENT_ values; not used by STYLE_PERCENT_ONLY
     * @param state one of the STATE_ values
     * @param level the level to show; with digits, one of the SAMPLE_ levels
     * @param heightDp how high the battery is
     * @param light whether the background is light
     */
    PeBatteryIconDrawable(Context context, int style, int percent, int state, int level,
            float heightDp, boolean light) {
        final Resources res = context.getResources();
        mScale = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, heightDp,
                res.getDisplayMetrics()) / HEIGHT;
        mStyle = style;
        mPercent = style == PeBatteryIcon.STYLE_PERCENT_ONLY
                ? PeBatteryIcon.PERCENT_BESIDE : percent;
        mLevel = level;
        mDigits = mPercent == PeBatteryIcon.PERCENT_NONE ? new Glyph[0] : digits(level);
        mMark = switch (state) {
            case STATE_CHARGING -> BOLT;
            case STATE_BATTERY_SAVER -> PLUS;
            default -> null;
        };
        mWidth = percentStart() + (mPercent == PeBatteryIcon.PERCENT_BESIDE ? percentWidth() : 0f);

        final boolean battery = style == PeBatteryIcon.STYLE_BATTERY;
        final boolean low = state == STATE_NORMAL && level <= CRITICAL_LEVEL;
        mContent = light ? Color.BLACK : Color.WHITE;
        // The battery has the same colours on any background, a thin line needs darker ones on a
        // light one.
        final int green = light && !battery ? 0xFF0B8F33 : 0xFF18CC47;
        final int yellow = light && !battery ? 0xFFB58300 : 0xFFFFC917;
        final int red = light && !battery ? 0xFFD90F05 : 0xFFFF0E01;
        final boolean plain = state == STATE_NORMAL && !low;
        if (battery) {
            mFill = plain ? mContent : low ? red : state == STATE_CHARGING ? green : yellow;
            final boolean digitsInside = mPercent == PeBatteryIcon.PERCENT_INSIDE;
            mTrack = light
                    ? withAlpha(Color.BLACK, plain && digitsInside ? 0.55f : 0.2f)
                    : withAlpha(Color.WHITE, digitsInside ? 0.55f : 0.45f);
            mMarkColor = mContent;
        } else {
            // On a charger the ring stays neutral and the bolt beside it is green.
            mFill = plain || state == STATE_CHARGING ? mContent : low ? red : yellow;
            mTrack = mFill == mContent
                    ? withAlpha(mContent, light ? 0.2f : 0.3f)
                    : withAlpha(mFill, light ? 0.25f : 0.35f);
            mMarkColor = state == STATE_CHARGING ? green : yellow;
        }
        mInnerDigits = light && plain
                ? withAlpha(Color.WHITE, 0.9f) : withAlpha(Color.BLACK, 0.75f);
    }

    private static Glyph[] digits(int level) {
        final String text = Integer.toString(level);
        final Glyph[] digits = new Glyph[text.length()];
        for (int i = 0; i < digits.length; i++) {
            digits[i] = switch (text.charAt(i)) {
                case '1' -> ONE;
                case '2' -> TWO;
                case '5' -> FIVE;
                default -> throw new IllegalArgumentException("No digits for " + level);
            };
        }
        return digits;
    }

    private static int withAlpha(int color, float alpha) {
        return (color & 0x00FFFFFF) | (Math.round(alpha * Color.alpha(color)) << 24);
    }

    private float digitsWidth() {
        float width = GLYPH_GAP * (mDigits.length - 1);
        for (Glyph digit : mDigits) {
            width += digit.width;
        }
        return width;
    }

    private float percentWidth() {
        return digitsWidth() * PERCENT_SCALE_X + DIGITS_TO_SIGN + SIGN_WIDTH;
    }

    /** The marks of the ring and the digits are bigger than the one over the battery. */
    private float markScaleX() {
        return mMark == BOLT ? 1.19f : 1f;
    }

    private float markScaleY() {
        return mMark == BOLT ? 1.333f : 1f;
    }

    private float markWidth() {
        return mMark != null ? mMark.width * markScaleX() : 0f;
    }

    private float ringStart() {
        return mMark != null ? markWidth() + MARK_TO_RING : 0f;
    }

    /** Where the digits after the icon start; without digits there, where the icon ends. */
    private float percentStart() {
        final boolean beside = mPercent == PeBatteryIcon.PERCENT_BESIDE;
        return switch (mStyle) {
            case PeBatteryIcon.STYLE_RING -> ringStart() + HEIGHT + (beside ? RING_TO_PERCENT : 0f);
            case PeBatteryIcon.STYLE_PERCENT_ONLY ->
                    mMark != null ? markWidth() + MARK_TO_PERCENT : 0f;
            default -> batteryWidth() + (beside ? BATTERY_TO_PERCENT : 0f);
        };
    }

    private float batteryWidth() {
        return mMark != null ? batteryMarkStart() + mMark.width : CAP_START + CAP_WIDTH;
    }

    /** The mark of the battery covers its end. */
    private float batteryMarkStart() {
        return BATTERY_WIDTH - (mMark == BOLT ? 1.6f : 1.7f);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final Rect bounds = getBounds();
        final float scale = Math.min(mScale,
                Math.min(bounds.width() / mWidth, bounds.height() / HEIGHT));
        if (scale <= 0f || mAlpha == 0) {
            return;
        }
        // The cutouts are for the icon only, not for what is behind it. The alpha is for the
        // whole icon: its parts overlap.
        final int layer = canvas.saveLayerAlpha(bounds.left, bounds.top, bounds.right,
                bounds.bottom, mAlpha);
        canvas.translate(bounds.exactCenterX() - mWidth * scale / 2f, bounds.exactCenterY());
        canvas.scale(scale, scale);
        switch (mStyle) {
            case PeBatteryIcon.STYLE_RING -> {
                drawMarkBeside(canvas);
                drawRing(canvas, left(ringStart(), HEIGHT) + HEIGHT / 2f);
            }
            case PeBatteryIcon.STYLE_PERCENT_ONLY -> drawMarkBeside(canvas);
            default -> drawBattery(canvas);
        }
        if (mPercent == PeBatteryIcon.PERCENT_BESIDE) {
            drawPercent(canvas, left(percentStart(), percentWidth()));
        }
        canvas.restoreToCount(layer);
    }

    /** Left side of a part. In RTL only the order of the parts is mirrored. */
    private float left(float start, float width) {
        return getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? mWidth - start - width : start;
    }

    private void drawBattery(Canvas canvas) {
        final float left = left(0f, BATTERY_WIDTH);
        final float half = HEIGHT / 2f;
        fill(tinted(mTrack, true));
        canvas.drawRoundRect(left, -half, left + BATTERY_WIDTH, half, BATTERY_RADIUS,
                BATTERY_RADIUS, mPaint);

        // Whole units, as in the status bar.
        final float fill = (float) Math.ceil(mLevel / 100f * BATTERY_WIDTH);
        final float fillLeft = left(0f, fill);
        canvas.save();
        canvas.clipRect(fillLeft, -half, fillLeft + fill, half);
        fill(tinted(mFill, false));
        canvas.drawRoundRect(left, -half, left + BATTERY_WIDTH, half, BATTERY_RADIUS,
                BATTERY_RADIUS, mPaint);
        canvas.restore();

        if (mPercent == PeBatteryIcon.PERCENT_INSIDE) {
            final float digits = left + (BATTERY_WIDTH - digitsWidth()) / 2f;
            fill(mInnerDigits);
            if (mTint != null) {
                mPaint.setXfermode(mClear);
            }
            drawDigits(canvas, digits, 1f, 1f);
        }

        if (mMark == null) {
            fill(tinted(mTrack, true));
            drawGlyph(canvas, CAP, left(CAP_START, CAP_WIDTH), 1f, 1f);
            return;
        }
        final float mark = left(batteryMarkStart(), mMark.width);
        stroke(Color.BLACK, CUTOUT);
        mPaint.setStyle(Paint.Style.FILL_AND_STROKE);
        mPaint.setXfermode(mClear);
        drawGlyph(canvas, mMark, mark, 1f, 1f);
        fill(tinted(mMarkColor, false));
        drawGlyph(canvas, mMark, mark, 1f, 1f);
    }

    private void drawMarkBeside(Canvas canvas) {
        if (mMark != null) {
            fill(tinted(mMarkColor, false));
            drawGlyph(canvas, mMark, left(0f, markWidth()), markScaleX(), markScaleY());
        }
    }

    /** The part for the level starts at the top and goes clockwise, over a full ring. */
    private void drawRing(Canvas canvas, float center) {
        final float radius = (HEIGHT - RING_STROKE) / 2f;
        stroke(tinted(mTrack, true), RING_STROKE);
        canvas.drawCircle(center, 0f, radius, mPaint);
        stroke(tinted(mFill, false), RING_STROKE);
        mPaint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawArc(center - radius, -radius, center + radius, radius, -90f,
                360f * mLevel / 100f, false, mPaint);

        if (mPercent == PeBatteryIcon.PERCENT_INSIDE) {
            final float scaleX = Math.min(0.52f, 7f / digitsWidth());
            final float scaleY = 0.61f;
            final float digits = center - digitsWidth() * scaleX / 2f;
            // A bit bolder: the digits are small.
            stroke(tinted(mContent, false), 0.3f * scaleX);
            mPaint.setStyle(Paint.Style.FILL_AND_STROKE);
            mPaint.setStrokeJoin(Paint.Join.ROUND);
            drawDigits(canvas, digits, scaleX, scaleY);
        }
    }

    /** The digits and a small percent sign on their base line. */
    private void drawPercent(Canvas canvas, float left) {
        final int color = tinted(mContent, false);
        fill(color);
        drawDigits(canvas, left, PERCENT_SCALE_X, PERCENT_SCALE_Y);

        final float sign = left + digitsWidth() * PERCENT_SCALE_X + DIGITS_TO_SIGN;
        final float top = SIGN_BASE_LINE - SIGN_HEIGHT;
        final float circle = SIGN_CIRCLE_RADIUS + SIGN_STROKE / 2f;
        stroke(color, SIGN_STROKE);
        mPaint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawCircle(sign + circle, top + circle, SIGN_CIRCLE_RADIUS, mPaint);
        canvas.drawCircle(sign + SIGN_WIDTH - circle, SIGN_BASE_LINE - circle, SIGN_CIRCLE_RADIUS,
                mPaint);
        canvas.drawLine(sign + SIGN_WIDTH - SIGN_STROKE, top + SIGN_STROKE / 2f,
                sign + SIGN_STROKE, SIGN_BASE_LINE - SIGN_STROKE / 2f, mPaint);
    }

    private void drawDigits(Canvas canvas, float left, float scaleX, float scaleY) {
        float x = left;
        for (Glyph digit : mDigits) {
            drawGlyph(canvas, digit, x, scaleX, scaleY);
            x += (digit.width + GLYPH_GAP) * scaleX;
        }
    }

    private void drawGlyph(Canvas canvas, Glyph glyph, float left, float scaleX, float scaleY) {
        mMatrix.setScale(scaleX, scaleY);
        mMatrix.postTranslate(left, -glyph.height * scaleY / 2f);
        glyph.path.transform(mMatrix, mShape);
        canvas.drawPath(mShape, mPaint);
    }

    private void fill(int color) {
        mPaint.reset();
        mPaint.setAntiAlias(true);
        mPaint.setColor(color);
    }

    private void stroke(int color, float width) {
        fill(color);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(width);
    }

    /** {@code color}, or the tint; what is behind the level is a lighter tint. */
    private int tinted(int color, boolean background) {
        if (mTint == null) {
            return color;
        }
        final int tint = mTint.getColorForState(getState(), mTint.getDefaultColor());
        return background ? withAlpha(tint, 1f / 3f) : tint;
    }

    @Override
    public void setTintList(@Nullable ColorStateList tint) {
        mTint = tint;
        invalidateSelf();
    }

    @Override
    public boolean isStateful() {
        return mTint != null && mTint.isStateful();
    }

    @Override
    protected boolean onStateChange(@NonNull int[] state) {
        invalidateSelf();
        return true;
    }

    @Override
    public boolean onLayoutDirectionChanged(int layoutDirection) {
        invalidateSelf();
        return true;
    }

    @Override
    public void setAlpha(int alpha) {
        mAlpha = alpha;
        invalidateSelf();
    }

    /** Not supported: use a tint. */
    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {}

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public int getIntrinsicWidth() {
        return Math.round(mWidth * mScale);
    }

    @Override
    public int getIntrinsicHeight() {
        return Math.round(HEIGHT * mScale);
    }
}
