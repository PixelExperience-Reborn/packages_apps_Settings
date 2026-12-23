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

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Lays out the vibrations to try in rows that wrap, so that every chip is seen whole, in any
 * language and at any font size. Chips keep their margins; rows are {@link #LINE_GAP_DP} apart.
 */
public class HapticChipFlow extends ViewGroup {
    private static final int LINE_GAP_DP = 8;

    private final int mLineGap;

    public HapticChipFlow(@NonNull Context context) {
        this(context, null);
    }

    public HapticChipFlow(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mLineGap = Math.round(LINE_GAP_DP * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int available = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED
                ? Integer.MAX_VALUE
                : MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight();
        int x = 0;
        int lineHeight = 0;
        int height = 0;
        int widest = 0;
        boolean lineEmpty = true;
        for (int i = 0; i < getChildCount(); i++) {
            final View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0);
            final MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
            final int start = lp.getMarginStart();
            final int width = child.getMeasuredWidth();
            // The end margin of the last chip of a row may stick out: it only parts chips.
            if (!lineEmpty && x + start + width > available) {
                height += lineHeight + mLineGap;
                x = 0;
                lineHeight = 0;
            }
            widest = Math.max(widest, x + start + width);
            x += start + width + lp.getMarginEnd();
            lineHeight = Math.max(lineHeight,
                    child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
            lineEmpty = false;
        }
        height += lineHeight;
        setMeasuredDimension(
                resolveSize(widest + getPaddingLeft() + getPaddingRight(), widthMeasureSpec),
                resolveSize(height + getPaddingTop() + getPaddingBottom(), heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        final boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        final int width = right - left;
        final int available = width - getPaddingLeft() - getPaddingRight();
        int x = 0;
        int y = getPaddingTop();
        int lineHeight = 0;
        boolean lineEmpty = true;
        for (int i = 0; i < getChildCount(); i++) {
            final View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            final MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
            final int start = lp.getMarginStart();
            final int childWidth = child.getMeasuredWidth();
            final int childHeight = child.getMeasuredHeight();
            if (!lineEmpty && x + start + childWidth > available) {
                y += lineHeight + mLineGap;
                x = 0;
                lineHeight = 0;
            }
            final int childLeft = rtl
                    ? width - getPaddingRight() - x - start - childWidth
                    : getPaddingLeft() + x + start;
            final int childTop = y + lp.topMargin;
            child.layout(childLeft, childTop, childLeft + childWidth, childTop + childHeight);
            x += start + childWidth + lp.getMarginEnd();
            lineHeight = Math.max(lineHeight, childHeight + lp.topMargin + lp.bottomMargin);
            lineEmpty = false;
        }
    }

    @Override
    protected boolean checkLayoutParams(ViewGroup.LayoutParams p) {
        return p instanceof MarginLayoutParams;
    }

    @Override
    protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return new MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    @Override
    public ViewGroup.LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new MarginLayoutParams(getContext(), attrs);
    }

    @Override
    protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) {
        return p instanceof MarginLayoutParams
                ? new MarginLayoutParams((MarginLayoutParams) p)
                : new MarginLayoutParams(p);
    }

    @Override
    public boolean shouldDelayChildPressedState() {
        return false;
    }
}
