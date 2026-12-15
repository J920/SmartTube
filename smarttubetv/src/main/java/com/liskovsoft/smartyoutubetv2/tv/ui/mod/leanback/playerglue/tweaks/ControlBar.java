/*
 * Copyright (C) 2014 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */
package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import java.util.ArrayList;

class ControlBar extends LinearLayout {

    public interface OnChildFocusedListener {

        public void onChildFocusedListener(View child, View focused);
    }

    private int mChildMarginFromCenter;
    private OnChildFocusedListener mOnChildFocusedListener;
    // Can't set to static. Because we have two control bars.
    private int mLastFocusIndex = -1;
    // MOD: Sync focus index between rows
    private static int sSharedFocusIndex = -1;
    private boolean mIsSharedFocusEnabled = true;
    private boolean mDefaultFocusToMiddle = true;
    private boolean mFocusRecovery = true;
    // MOD: YouTube TV like groups: [left] [center, centered in the bar] [right, at the end]
    private int mCenterGroupStart = -1;
    private int mCenterGroupEnd = -1; // exclusive
    private int mDefaultFocusIndex = -1;
    private int mGroupSpacing;
    // MOD: YouTube TV like button groups ("clusters"): one rounded pill behind several buttons, [start, end) pairs
    private int[] mClusters = new int[0];
    private final android.graphics.Paint mClusterPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.RectF mClusterRect = new android.graphics.RectF();

    public ControlBar(Context context, AttributeSet attrs) {
        super(context, attrs);
        resetFocus(); // MOD: reset global focus index
        initClusterPaint();
    }

    public ControlBar(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        resetFocus(); // MOD: reset global focus index
        initClusterPaint();
    }

    /**
     * MOD: resolve the cluster pill color once, not on every draw (the bar redraws on every focus change)
     */
    private void initClusterPaint() {
        mClusterPaint.setColor(androidx.core.content.ContextCompat.getColor(getContext(),
                com.liskovsoft.smartyoutubetv2.tv.R.color.yt_player_button));
    }

    void setDefaultFocusToMiddle(boolean defaultFocusToMiddle) {
        mDefaultFocusToMiddle = defaultFocusToMiddle;
    }

    /**
     * MOD: enable/disable focus restoration
     */
    void setFocusRecovery(boolean focusRecovery) {
        mFocusRecovery = focusRecovery;
    }

    /**
     * MOD: synced navigation between rows
     */
    void setSharedFocusEnabled(boolean enabled) {
        mIsSharedFocusEnabled = enabled;
    }

    void resetFocus() {
        setFocusIndex(-1);
    }

    int getDefaultFocusIndex() {
        if (mDefaultFocusIndex >= 0 && mDefaultFocusIndex < getChildCount()) {
            return mDefaultFocusIndex; // MOD: play/pause
        }
        return mDefaultFocusToMiddle ? getChildCount() / 2 : 0;
    }

    /**
     * MOD: YouTube TV like button groups. Each pair [start, end) of child indexes shares one rounded pill,
     * the buttons inside it have no gaps and no own background until focused.
     */
    void setClusters(int[] clusters) {
        if (java.util.Arrays.equals(mClusters, clusters)) {
            return;
        }
        mClusters = clusters != null ? clusters : new int[0];
        requestLayout();
        invalidate();
    }

    private int clusterStart(int index) {
        for (int i = 0; i + 1 < mClusters.length; i += 2) {
            if (index >= mClusters[i] && index < mClusters[i + 1]) {
                return mClusters[i];
            }
        }
        return -1;
    }

    private boolean isInsideCluster(int index) {
        int start = clusterStart(index);
        return start >= 0 && index > start;
    }

    private void applyClusterBackgrounds() {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            boolean clustered = clusterStart(i) >= 0;
            Object state = child.getTag(com.liskovsoft.smartyoutubetv2.tv.R.id.control_bar);
            if (state == null && !clustered) {
                continue; // never changed
            }
            if (state != null && (Boolean) state == clustered) {
                continue;
            }
            child.setBackgroundResource(clustered ?
                    com.liskovsoft.smartyoutubetv2.tv.R.drawable.player_button_background_clustered :
                    com.liskovsoft.smartyoutubetv2.tv.R.drawable.player_button_background);
            child.setTag(com.liskovsoft.smartyoutubetv2.tv.R.id.control_bar, clustered);
        }
    }

    @Override
    protected void dispatchDraw(android.graphics.Canvas canvas) {
        if (mClusters.length > 0) {
            for (int i = 0; i + 1 < mClusters.length; i += 2) {
                View first = null;
                View last = null;
                for (int j = mClusters[i]; j < mClusters[i + 1] && j < getChildCount(); j++) {
                    View child = getChildAt(j);
                    if (child.getVisibility() == VISIBLE) {
                        if (first == null) {
                            first = child;
                        }
                        last = child;
                    }
                }
                if (first != null) {
                    // MOD: min/max: in RTL the first child is on the right
                    mClusterRect.set(Math.min(first.getLeft(), last.getLeft()), Math.min(first.getTop(), last.getTop()),
                            Math.max(first.getRight(), last.getRight()), Math.max(first.getBottom(), last.getBottom()));
                    float radius = mClusterRect.height() / 2;
                    canvas.drawRoundRect(mClusterRect, radius, radius, mClusterPaint);
                }
            }
        }
        super.dispatchDraw(canvas);
    }

    /**
     * MOD: YouTube TV like layout. Children [start, end) are centered in the bar, the children after them
     * are pushed to the end of the bar. Pass start = -1 to use the regular layout.
     */
    void setGroups(int centerStart, int centerEnd, int defaultFocusIndex, int groupSpacing) {
        if (mCenterGroupStart == centerStart && mCenterGroupEnd == centerEnd
                && mDefaultFocusIndex == defaultFocusIndex && mGroupSpacing == groupSpacing) {
            return;
        }
        mCenterGroupStart = centerStart;
        mCenterGroupEnd = centerEnd;
        mDefaultFocusIndex = defaultFocusIndex;
        mGroupSpacing = groupSpacing;
        requestLayout();
    }

    private boolean isGroupLayoutEnabled() {
        return mCenterGroupStart >= 0 && mCenterGroupEnd > mCenterGroupStart && mCenterGroupEnd <= getChildCount();
    }

    @Override
    protected boolean onRequestFocusInDescendants(int direction, Rect previouslyFocusedRect) {
        if (getChildCount() > 0) {
            // MOD: fix situation when rows have different length
            if (getFocusIndex() >= getChildCount()) {
                setFocusIndex(getChildCount() - 1);
            }

            int index = getFocusIndex() >= 0 && getFocusIndex() < getChildCount()
                    ? getFocusIndex() : getDefaultFocusIndex();

            if (getChildAt(index).requestFocus(direction, previouslyFocusedRect)) {
                return true;
            }
        }
        return super.onRequestFocusInDescendants(direction, previouslyFocusedRect);
    }

    @Override
    public void addFocusables(ArrayList<View> views, int direction, int focusableMode) {
        if ((direction == ViewGroup.FOCUS_UP || direction == ViewGroup.FOCUS_DOWN)) {
            if (getFocusIndex() >= 0 && getFocusIndex() < getChildCount()) {
                views.add(getChildAt(getFocusIndex()));
            } else if (getChildCount() > 0) {
                views.add(getChildAt(getDefaultFocusIndex()));
            }
        } else {
            super.addFocusables(views, direction, focusableMode);
        }
    }

    public void setOnChildFocusedListener(OnChildFocusedListener listener) {
        mOnChildFocusedListener = listener;
    }

    public void setChildMarginFromCenter(int marginFromCenter) {
        mChildMarginFromCenter = marginFromCenter;
    }

    @Override
    public void requestChildFocus(View child, View focused) {
        super.requestChildFocus(child, focused);
        if (mFocusRecovery) {
            setFocusIndex(indexOfChild(child));
        }
        if (mOnChildFocusedListener != null) {
            mOnChildFocusedListener.onChildFocusedListener(child, focused);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (isGroupLayoutEnabled() && MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            measureGroups(widthMeasureSpec, heightMeasureSpec);
            return;
        }

        // MOD: buttons in one group sit side by side
        if (mClusters.length > 0) {
            for (int i = 0; i < getChildCount(); i++) {
                LayoutParams lp = (LayoutParams) getChildAt(i).getLayoutParams();
                if (isInsideCluster(i)) {
                    lp.setMarginStart(0);
                }
            }
            applyClusterBackgrounds();
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (mChildMarginFromCenter <= 0) {
            return;
        }

        int totalExtraMargin = 0;
        for (int i = 0; i < getChildCount() - 1; i++) {
            View first = getChildAt(i);
            View second = getChildAt(i+1);
            int measuredWidth = first.getMeasuredWidth() + second.getMeasuredWidth();
            int marginStart = mChildMarginFromCenter - measuredWidth / 2;
            LayoutParams lp = (LayoutParams) second.getLayoutParams();
            int extraMargin = marginStart - lp.getMarginStart();
            lp.setMarginStart(marginStart);
            second.setLayoutParams(lp);
            totalExtraMargin += extraMargin;
        }
        setMeasuredDimension(getMeasuredWidth() + totalExtraMargin, getMeasuredHeight());
    }

    /**
     * MOD: YouTube TV like groups. The bar takes all the width it is offered.
     */
    private void measureGroups(int widthMeasureSpec, int heightMeasureSpec) {
        int count = getChildCount();
        // Reset the margins, then measure the natural widths
        for (int i = 0; i < count; i++) {
            // NOTE: change the params in place, setLayoutParams() would request another layout pass
            LayoutParams lp = (LayoutParams) getChildAt(i).getLayoutParams();
            lp.setMarginStart(i == 0 || isInsideCluster(i) ? 0 : mGroupSpacing);
        }
        applyClusterBackgrounds();
        super.onMeasure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), heightMeasureSpec);

        int totalWidth = MeasureSpec.getSize(widthMeasureSpec) - getPaddingStart() - getPaddingEnd();
        int leftWidth = 0, centerWidth = 0, rightWidth = 0;
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) {
                continue;
            }
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int width = child.getMeasuredWidth() + (i == mCenterGroupStart || i == mCenterGroupEnd ? 0 : lp.getMarginStart());
            if (i < mCenterGroupStart) {
                leftWidth += width;
            } else if (i < mCenterGroupEnd) {
                centerWidth += width;
            } else {
                rightWidth += width;
            }
        }

        // Center group in the middle of the bar, but never over the left group
        int centerStart = Math.max(leftWidth + mGroupSpacing, (totalWidth - centerWidth) / 2);
        // Right group at the end of the bar, but never over the center group
        int rightStart = Math.max(centerStart + centerWidth + mGroupSpacing, totalWidth - rightWidth);

        setGroupMargin(mCenterGroupStart, mCenterGroupStart == 0 ? centerStart : centerStart - leftWidth);
        if (mCenterGroupEnd < count) {
            setGroupMargin(mCenterGroupEnd, rightStart - centerStart - centerWidth);
        }

        super.onMeasure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), heightMeasureSpec);
        setMeasuredDimension(Math.max(getMeasuredWidth(), MeasureSpec.getSize(widthMeasureSpec)), getMeasuredHeight());
    }

    private void setGroupMargin(int index, int margin) {
        View child = getChildAt(index);
        LayoutParams lp = (LayoutParams) child.getLayoutParams();
        lp.setMarginStart(Math.max(0, margin));
    }

    private void setFocusIndex(int index) {
        mLastFocusIndex = index;
        if (index != -1) // don't reset global focus between player launches
            sSharedFocusIndex = index;
    }

    private int getFocusIndex() {
        return mIsSharedFocusEnabled ? sSharedFocusIndex : mLastFocusIndex;
    }
}
