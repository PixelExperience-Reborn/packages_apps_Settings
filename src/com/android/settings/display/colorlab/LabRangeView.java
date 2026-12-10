/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.colorlab;

import android.content.Context;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.SeekBar;

import androidx.annotation.Nullable;

/**
 * An integer value picked by a horizontal drag, read by accessibility services as a seek bar.
 *
 * <p>The drag only starts once the finger has moved sideways more than the touch slop, so the
 * settings list still scrolls from it. Crossing the default value gives a light haptic tick.
 */
public abstract class LabRangeView extends View {

    /** Notified of value changes. */
    public interface OnValueChangeListener {
        /** The value changed; {@code fromUser} when the user moved it. */
        void onValueChanged(LabRangeView view, int value, boolean fromUser);

        /** The user let go of the control. */
        default void onTrackingStopped(LabRangeView view) {
        }
    }

    private final int mTouchSlop;

    private int mMin;
    private int mMax = 100;
    private int mValue;
    private int mDefault;
    private int mAccessibilityStep = 1;

    private boolean mDragging;
    private float mDownX;
    private float mDownY;
    private int mDragStartValue;

    @Nullable
    private OnValueChangeListener mListener;

    public LabRangeView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(true);
        setClickable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    /** Sets the range and the default value, which the haptic tick marks. */
    public void setRange(int min, int max, int defaultValue) {
        mMin = min;
        mMax = Math.max(min + 1, max);
        mDefault = defaultValue;
        mValue = clamp(mValue);
        invalidate();
    }

    public void setAccessibilityStep(int step) {
        mAccessibilityStep = Math.max(1, step);
    }

    public void setOnValueChangeListener(@Nullable OnValueChangeListener listener) {
        mListener = listener;
    }

    public int getMin() {
        return mMin;
    }

    public int getMax() {
        return mMax;
    }

    public int getValue() {
        return mValue;
    }

    public int getDefaultValue() {
        return mDefault;
    }

    /** The value as a fraction of the range. */
    protected float getFraction() {
        return (mValue - mMin) / (float) (mMax - mMin);
    }

    /** Sets the value without notifying the listener. */
    public void setValue(int value) {
        final int clamped = clamp(value);
        if (clamped != mValue) {
            mValue = clamped;
            onValueUpdated();
            invalidate();
        }
    }

    /** Called when the value changed, before the view is redrawn. */
    protected void onValueUpdated() {
    }

    /**
     * Whether a drag moves the value relative to where it was (a tile), rather than to the
     * position of the finger (a slider).
     */
    protected abstract boolean isRelativeDrag();

    /** For an absolute drag: the value under the finger. */
    protected int valueAt(float x) {
        return mValue;
    }

    /** For a relative drag: the width of a drag across the whole range. */
    protected float getDragSpan() {
        return getWidth();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = event.getX();
                mDownY = event.getY();
                mDragStartValue = mValue;
                mDragging = false;
                setPressed(true);
                return true;
            case MotionEvent.ACTION_MOVE: {
                final float dx = event.getX() - mDownX;
                final float dy = event.getY() - mDownY;
                if (!mDragging) {
                    if (Math.abs(dx) > mTouchSlop && Math.abs(dx) > Math.abs(dy)) {
                        mDragging = true;
                        // Re-anchor at the slop so the value does not jump.
                        mDownX = event.getX();
                        final ViewParent parent = getParent();
                        if (parent != null) {
                            parent.requestDisallowInterceptTouchEvent(true);
                        }
                    } else if (Math.abs(dy) > mTouchSlop) {
                        setPressed(false);
                        return false;
                    }
                }
                if (mDragging) {
                    if (isRelativeDrag()) {
                        final float delta = (event.getX() - mDownX) / getDragSpan();
                        moveTo(mDragStartValue + Math.round(delta * (mMax - mMin)));
                    } else {
                        moveTo(valueAt(event.getX()));
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
                if (!mDragging && !isRelativeDrag()) {
                    // A tap on a slider puts the value there.
                    moveTo(valueAt(event.getX()));
                }
                endTracking();
                return true;
            case MotionEvent.ACTION_CANCEL:
                endTracking();
                return true;
        }
        return false;
    }

    private void endTracking() {
        final boolean wasDragging = mDragging;
        mDragging = false;
        setPressed(false);
        if (mListener != null) {
            mListener.onTrackingStopped(this);
        }
        if (wasDragging) {
            invalidate();
        }
    }

    /** Moves the value as the user does: notifies the listener and marks the default. */
    protected void moveTo(int value) {
        final int clamped = clamp(value);
        if (clamped == mValue) {
            return;
        }
        final int previous = mValue;
        mValue = clamped;
        if (clamped == mDefault || (previous - mDefault) * (clamped - mDefault) < 0) {
            performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK);
        }
        onValueUpdated();
        invalidate();
        if (mListener != null) {
            mListener.onValueChanged(this, mValue, true);
        }
    }

    private int clamp(int value) {
        return Math.max(mMin, Math.min(mMax, value));
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return SeekBar.class.getName();
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setRangeInfo(new AccessibilityNodeInfo.RangeInfo(
                AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, mMin, mMax, mValue));
        if (isEnabled()) {
            if (mValue > mMin) {
                info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
            }
            if (mValue < mMax) {
                info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            }
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
        }
    }

    @Override
    public boolean performAccessibilityAction(int action, @Nullable Bundle arguments) {
        if (isEnabled()) {
            if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) {
                moveTo(mValue + mAccessibilityStep);
                stopFromAccessibility();
                return true;
            }
            if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
                moveTo(mValue - mAccessibilityStep);
                stopFromAccessibility();
                return true;
            }
            if (action == android.R.id.accessibilityActionSetProgress && arguments != null) {
                moveTo(Math.round(arguments.getFloat(
                        AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, mValue)));
                stopFromAccessibility();
                return true;
            }
        }
        return super.performAccessibilityAction(action, arguments);
    }

    private void stopFromAccessibility() {
        if (mListener != null) {
            mListener.onTrackingStopped(this);
        }
    }
}
