/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.colorlab;

import android.text.TextPaint;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * Gives the buttons of a row one text size: the size of their style where every name fits on
 * one line, else the largest size at which all of them fit, down to {@link #MIN_TEXT_SP}. A
 * name that does not fit even then ends with an ellipsis. Done again when the row changes width.
 *
 * <p>Each button sizing its own text would leave the row with names of different sizes.
 */
public final class SharedTextSize implements View.OnLayoutChangeListener {

    private static final float MIN_TEXT_SP = 11f;

    private final ViewGroup mRow;
    private final float mMaxPx;
    private final float mMinPx;
    private final TextPaint mPaint = new TextPaint();

    /** Sizes the text of the buttons now in {@code row}, whenever it is laid out anew. */
    public static void apply(ViewGroup row) {
        float max = 0f;
        for (int i = 0; i < row.getChildCount(); i++) {
            if (row.getChildAt(i) instanceof TextView button) {
                max = Math.max(max, button.getTextSize());
            }
        }
        if (max > 0f) {
            row.addOnLayoutChangeListener(new SharedTextSize(row, max));
        }
    }

    private SharedTextSize(ViewGroup row, float maxPx) {
        mRow = row;
        mMaxPx = maxPx;
        mMinPx = Math.min(maxPx, TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                MIN_TEXT_SP, row.getResources().getDisplayMetrics()));
    }

    @Override
    public void onLayoutChange(View v, int left, int top, int right, int bottom,
            int oldLeft, int oldTop, int oldRight, int oldBottom) {
        if (right - left != oldRight - oldLeft) {
            // Not from within the layout pass that reported the new width.
            mRow.post(this::fit);
        }
    }

    private void fit() {
        float size = mMaxPx;
        for (int i = 0; i < mRow.getChildCount(); i++) {
            if (!(mRow.getChildAt(i) instanceof TextView button)
                    || button.getVisibility() == View.GONE) {
                continue;
            }
            final int available = button.getWidth() - button.getCompoundPaddingLeft()
                    - button.getCompoundPaddingRight();
            if (available <= 0) {
                return;
            }
            final CharSequence text = button.getText();
            mPaint.set(button.getPaint());
            mPaint.setTextSize(mMaxPx);
            final float width = mPaint.measureText(text, 0, text.length());
            if (width > available) {
                size = Math.min(size, mMaxPx * available / width);
            }
        }
        size = Math.max(mMinPx, (float) Math.floor(size));
        for (int i = 0; i < mRow.getChildCount(); i++) {
            if (mRow.getChildAt(i) instanceof TextView button && button.getTextSize() != size) {
                button.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
            }
        }
    }
}
