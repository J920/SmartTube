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

package androidx.leanback.app;

import androidx.core.view.ViewCompat;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.View.OnLayoutChangeListener;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.leanback.R;
import androidx.leanback.widget.ClassPresenterSelector;
import androidx.leanback.widget.DividerPresenter;
import androidx.leanback.widget.DividerRow;
import androidx.leanback.widget.FocusHighlightHelper;
import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.ItemBridgeAdapter;
import androidx.leanback.widget.PresenterSelector;
import androidx.leanback.widget.Row;
import androidx.leanback.widget.RowHeaderPresenter;
import androidx.leanback.widget.SectionRow;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * An fragment containing a list of row headers. Implementation must support three types of rows:
 * <ul>
 *     <li>{@link DividerRow} rendered by {@link DividerPresenter}.</li>
 *     <li>{@link Row} rendered by {@link RowHeaderPresenter}.</li>
 *     <li>{@link SectionRow} rendered by {@link RowHeaderPresenter}.</li>
 * </ul>
 * Use {@link #setPresenterSelector(PresenterSelector)} in subclass constructor to customize
 * Presenters. App may override {@link BrowseSupportFragment#onCreateHeadersSupportFragment()}.
 */
public class HeadersSupportFragment extends BaseRowSupportFragment {

    /**
     * Interface definition for a callback to be invoked when a header item is clicked.
     */
    public interface OnHeaderClickedListener {
        /**
         * Called when a header item has been clicked.
         *
         * @param viewHolder Row ViewHolder object corresponding to the selected Header.
         * @param row Row object corresponding to the selected Header.
         */
        void onHeaderClicked(RowHeaderPresenter.ViewHolder viewHolder, Row row);
    }

    /**
     * Interface definition for a callback to be invoked when a header item is selected.
     */
    public interface OnHeaderViewSelectedListener {
        /**
         * Called when a header item has been selected.
         *
         * @param viewHolder Row ViewHolder object corresponding to the selected Header.
         * @param row Row object corresponding to the selected Header.
         */
        void onHeaderSelected(RowHeaderPresenter.ViewHolder viewHolder, Row row);
    }

    private OnHeaderViewSelectedListener mOnHeaderViewSelectedListener;
    OnHeaderClickedListener mOnHeaderClickedListener;
    private boolean mHeadersEnabled = true;
    private boolean mHeadersGone = false;
    private int mBackgroundColor;
    private boolean mBackgroundColorSet;
    // MOD: rail dimensions are read once in onCreate (some users of them ran on every rail frame)
    private int mRailWidth;
    private int mRailScrimWidth;

    private static final PresenterSelector sHeaderPresenter = new ClassPresenterSelector()
            .addClassPresenter(DividerRow.class, new DividerPresenter())
            .addClassPresenter(SectionRow.class,
                    new RowHeaderPresenter(R.layout.lb_section_header, false))
            .addClassPresenter(Row.class, new RowHeaderPresenter(R.layout.lb_header));

    public HeadersSupportFragment() {
        setPresenterSelector(sHeaderPresenter);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mRailWidth = getResources().getDimensionPixelSize(R.dimen.lb_browse_headers_rail_width);
        mRailScrimWidth = getResources().getDimensionPixelSize(R.dimen.lb_browse_headers_rail_scrim_width);
        // MOD: rail items are highlighted with a pill (no zoom, no alpha), so skip the per focus change animator.
        // Moved from the constructor: the rail check needs the resources.
        if (!isRailEnabled()) {
            FocusHighlightHelper.setupHeaderItemFocusHighlight(getBridgeAdapter());
        }
    }

    public void setOnHeaderClickedListener(OnHeaderClickedListener listener) {
        mOnHeaderClickedListener = listener;
    }

    public void setOnHeaderViewSelectedListener(OnHeaderViewSelectedListener listener) {
        mOnHeaderViewSelectedListener = listener;
    }

    @Override
    VerticalGridView findGridViewFromRoot(View view) {
        return (VerticalGridView) view.findViewById(R.id.browse_headers);
    }

    @Override
    void onRowSelected(RecyclerView parent, RecyclerView.ViewHolder viewHolder,
            int position, int subposition) {
        updateActivatedHeader(parent, viewHolder);
        if (mOnHeaderViewSelectedListener != null) {
            if (viewHolder != null && position >= 0) {
                ItemBridgeAdapter.ViewHolder vh = (ItemBridgeAdapter.ViewHolder) viewHolder;
                mOnHeaderViewSelectedListener.onHeaderSelected(
                        (RowHeaderPresenter.ViewHolder) vh.getViewHolder(), (Row) vh.getItem());
            } else {
                mOnHeaderViewSelectedListener.onHeaderSelected(null, null);
            }
        }
    }

    /**
     * MOD: marks the header of the current section as activated, so the collapsed rail can highlight it.
     */
    private static void updateActivatedHeader(RecyclerView parent, RecyclerView.ViewHolder selected) {
        if (parent == null) {
            return;
        }
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            RecyclerView.ViewHolder holder = parent.getChildViewHolder(child);
            boolean activated = holder == selected;
            if (child.isActivated() == activated) {
                continue;
            }
            child.setActivated(activated);
        }
    }

    private final ItemBridgeAdapter.AdapterListener mAdapterListener =
            new ItemBridgeAdapter.AdapterListener() {
        @Override
        public void onCreate(final ItemBridgeAdapter.ViewHolder viewHolder) {
            View headerView = viewHolder.getViewHolder().view;
            headerView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mOnHeaderClickedListener != null) {
                        mOnHeaderClickedListener.onHeaderClicked(
                                (RowHeaderPresenter.ViewHolder) viewHolder.getViewHolder(),
                                (Row) viewHolder.getItem());
                    }
                }
            });
            if (mWrapper != null) {
                viewHolder.itemView.addOnLayoutChangeListener(sLayoutChangeListener);
            } else {
                headerView.addOnLayoutChangeListener(sLayoutChangeListener);
            }
        }

    };

    static OnLayoutChangeListener sLayoutChangeListener = new OnLayoutChangeListener() {
        @Override
        public void onLayoutChange(View v, int left, int top, int right, int bottom,
            int oldLeft, int oldTop, int oldRight, int oldBottom) {
            v.setPivotX(v.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? v.getWidth() : 0);
            v.setPivotY(v.getMeasuredHeight() / 2);
        }
    };

    @Override
    int getLayoutResourceId() {
        return R.layout.lb_headers_fragment;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        final VerticalGridView listView = getVerticalGridView();
        if (listView == null) {
            return;
        }
        if (mBackgroundColorSet) {
            listView.setBackgroundColor(mBackgroundColor);
            updateRailBackground(mBackgroundColor);
            updateFadingEdgeToBrandColor(mBackgroundColor);
        } else {
            Drawable d = listView.getBackground();
            if (d instanceof ColorDrawable) {
                updateFadingEdgeToBrandColor(((ColorDrawable) d).getColor());
            }
        }
        updateListViewVisibility();
        if (isRailEnabled()) {
            // MOD: once per view: a re-created view gets its own grid
            listView.addOnChildAttachStateChangeListener(mRailLabelTracker);
        }
        mInTransition = false;
        updateRailLabels();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mRailLabels.clear();
    }

    private void updateListViewVisibility() {
        final VerticalGridView listView = getVerticalGridView();
        if (listView != null) {
            getView().setVisibility(mHeadersGone ? View.GONE : View.VISIBLE);
            if (!mHeadersGone) {
                // MOD: the collapsed headers stay visible as an icon rail
                if (mHeadersEnabled || isRailEnabled()) {
                    listView.setChildrenVisibility(View.VISIBLE);
                } else {
                    listView.setChildrenVisibility(View.INVISIBLE);
                }
            }
        }
    }

    @Override
    public void setAlignment(int windowAlignOffsetTop) {
        super.setAlignment(windowAlignOffsetTop);
        if (isRailEnabled() && getVerticalGridView() != null) {
            // MOD: the rail stays still like a menu, it scrolls only when the items don't fit
            getVerticalGridView().setWindowAlignment(VerticalGridView.WINDOW_ALIGN_BOTH_EDGE);
        }
    }

    /**
     * MOD: YouTube TV like navigation rail is active (see BrowseSupportFragment)
     */
    protected boolean isRailEnabled() {
        return mRailWidth > 0;
    }

    void setHeadersEnabled(boolean enabled) {
        mHeadersEnabled = enabled;
        updateListViewVisibility();
        updateRailLabels();
    }

    /**
     * MOD: the collapsed rail shows only the icons. Views tagged "rail_label" are shown when the rail opens.
     * No fade animators: the labels show at once when the rail starts to open (the widening rail reveals them)
     * and hide once it has closed (the narrowing rail hides them), so only the rail width moves meanwhile.
     */
    private static final String RAIL_LABEL_TAG = "rail_label";
    private final List<View> mRailLabels = new ArrayList<>();
    private boolean mInTransition;

    private final RecyclerView.OnChildAttachStateChangeListener mRailLabelTracker =
            new RecyclerView.OnChildAttachStateChangeListener() {
        @Override
        public void onChildViewAttachedToWindow(@NonNull View view) {
            registerRailLabel(view);
        }

        @Override
        public void onChildViewDetachedFromWindow(@NonNull View view) {
            View label = view.findViewWithTag(RAIL_LABEL_TAG);
            if (label != null) {
                mRailLabels.remove(label);
            }
        }
    };

    /**
     * MOD: shows/hides the label of a rail item (the view tagged "rail_label" inside the given item) with the rail.
     */
    protected void registerRailLabel(View item) {
        View label = item.findViewWithTag(RAIL_LABEL_TAG);
        if (label != null && !mRailLabels.contains(label)) {
            mRailLabels.add(label);
            label.setAlpha(mHeadersEnabled ? 1f : 0f);
        }
    }

    private void updateRailLabels() {
        if (!mHeadersEnabled && mInTransition) {
            return; // hidden in onTransitionEnd()
        }
        float alpha = mHeadersEnabled ? 1f : 0f;
        for (View label : mRailLabels) {
            label.setAlpha(alpha);
        }
    }

    void setHeadersGone(boolean gone) {
        mHeadersGone = gone;
        updateListViewVisibility();
    }

    static class NoOverlappingFrameLayout extends FrameLayout {

        public NoOverlappingFrameLayout(Context context) {
            super(context);
        }

        /**
         * Avoid creating hardware layer for header dock.
         */
        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }
    }

    // Wrapper needed because of conflict between RecyclerView's use of alpha
    // for ADD animations, and RowHeaderPresenter's use of alpha for selected level.
    final ItemBridgeAdapter.Wrapper mWrapper = new ItemBridgeAdapter.Wrapper() {
        @Override
        public void wrap(View wrapper, View wrapped) {
            ((FrameLayout) wrapper).addView(wrapped);
        }

        @Override
        public View createWrapper(View root) {
            View wrapper = new NoOverlappingFrameLayout(root.getContext());
            // MOD: let a header that spans the whole list (YouTube TV like rail item) do so
            ViewGroup.LayoutParams lp = root.getLayoutParams();
            if (lp != null && lp.width == ViewGroup.LayoutParams.MATCH_PARENT) {
                wrapper.setLayoutParams(new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            return wrapper;
        }
    };
    @Override
    void updateAdapter() {
        super.updateAdapter();
        ItemBridgeAdapter adapter = getBridgeAdapter();
        adapter.setAdapterListener(mAdapterListener);
        adapter.setWrapper(mWrapper);
    }

    void setBackgroundColor(int color) {
        mBackgroundColor = color;
        mBackgroundColorSet = true;

        if (getVerticalGridView() != null) {
            getVerticalGridView().setBackgroundColor(mBackgroundColor);
            updateRailBackground(mBackgroundColor);
            updateFadingEdgeToBrandColor(mBackgroundColor);
        }
    }

    /**
     * MOD: rail open/close: only the panel color changes. One drawable update: no list invalidation, no layout,
     * and no new shader when only the alpha changes (see RailPanelDrawable).
     */
    void setRailPanelColor(int color) {
        View root = getView();
        if (root == null || !(root.getBackground() instanceof RailPanelDrawable)) {
            setBackgroundColor(color);
            return;
        }
        mBackgroundColor = color;
        ((RailPanelDrawable) root.getBackground()).set(color, mRailScrimWidth, isRtl(root));
    }

    private static boolean isRtl(View view) {
        return ViewCompat.getLayoutDirection(view) == ViewCompat.LAYOUT_DIRECTION_RTL;
    }

    /**
     * MOD: the rail may hold more than the list (e.g. account and search on top), so it is painted as a whole.
     */
    private void updateRailBackground(int backgroundColor) {
        if (isRailEnabled() && getView() != null) {
            // MOD: solid behind the items, then a soft fade over the content (the expanded rail is translucent)
            boolean rtl = isRtl(getView());
            Drawable current = getView().getBackground();
            if (current instanceof RailPanelDrawable) {
                ((RailPanelDrawable) current).set(backgroundColor, mRailScrimWidth, rtl);
            } else {
                getView().setBackground(new RailPanelDrawable(backgroundColor, mRailScrimWidth, rtl));
            }
            if (getVerticalGridView() != null) {
                getVerticalGridView().setBackgroundColor(Color.TRANSPARENT);
            }
        }
    }

    /**
     * MOD: rail panel background: a solid part behind the items and a gradient to transparent in the last
     * scrimWidth pixels (mirrored in RTL). Cheap: one rect and one cached shader.
     * The shader is built from the opaque color and the paints apply the color's alpha, so an alpha-only change
     * (collapsed vs expanded rail) does not allocate a new shader.
     */
    static class RailPanelDrawable extends Drawable {
        private final android.graphics.Paint mSolid = new android.graphics.Paint();
        private final android.graphics.Paint mFade = new android.graphics.Paint();
        private int mColor;
        private int mScrimWidth;
        private boolean mRtl;
        private int mAlpha = 255;

        RailPanelDrawable(int color, int scrimWidth, boolean rtl) {
            mColor = color;
            mScrimWidth = scrimWidth;
            mRtl = rtl;
            updateShader();
            updatePaintAlpha();
        }

        void set(int color, int scrimWidth, boolean rtl) {
            boolean shaderChanged = (mColor | 0xFF000000) != (color | 0xFF000000)
                    || mScrimWidth != scrimWidth || mRtl != rtl;
            if (!shaderChanged && mColor == color) {
                return;
            }
            mColor = color;
            mScrimWidth = scrimWidth;
            mRtl = rtl;
            if (shaderChanged) {
                updateShader();
            }
            updatePaintAlpha();
        }

        private void updatePaintAlpha() {
            int alpha = Color.alpha(mColor) * mAlpha / 255;
            mSolid.setColor(mColor);
            mSolid.setAlpha(alpha);
            mFade.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        protected void onBoundsChange(android.graphics.Rect bounds) {
            super.onBoundsChange(bounds);
            updateShader();
        }

        private void updateShader() {
            android.graphics.Rect b = getBounds();
            if (mScrimWidth <= 0 || b.width() <= 0) {
                mFade.setShader(null);
                return;
            }
            int edge = mRtl ? b.left + mScrimWidth : b.right - mScrimWidth;
            int end = mRtl ? b.left : b.right;
            mFade.setShader(new android.graphics.LinearGradient(edge, 0, end, 0,
                    mColor | 0xFF000000, Color.TRANSPARENT, android.graphics.Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            int scrim = Math.min(Math.max(mScrimWidth, 0), b.width());
            if (mRtl) {
                canvas.drawRect(b.left + scrim, b.top, b.right, b.bottom, mSolid);
                if (scrim > 0) {
                    canvas.drawRect(b.left, b.top, b.left + scrim, b.bottom, mFade);
                }
            } else {
                canvas.drawRect(b.left, b.top, b.right - scrim, b.bottom, mSolid);
                if (scrim > 0) {
                    canvas.drawRect(b.right - scrim, b.top, b.right, b.bottom, mFade);
                }
            }
        }

        @Override
        public void setAlpha(int alpha) {
            // multiplies the color's own alpha
            if (mAlpha != alpha) {
                mAlpha = alpha;
                updatePaintAlpha();
            }
        }

        @Override
        public int getAlpha() {
            return mAlpha;
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter colorFilter) {
            // NOP
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    private void updateFadingEdgeToBrandColor(int backgroundColor) {
        View fadingView = getView().findViewById(R.id.fade_out_edge);
        if (isRailEnabled()) {
            // MOD: the expanded rail fades into the dimmed content instead of ending with a hard edge.
            // The scrim sits right after the headers list, so the collapsed rail clips it away.
            View root = getView();
            root.setPaddingRelative(root.getPaddingStart(), root.getPaddingTop(), 0, root.getPaddingBottom());
            // The rail background draws the fade itself (see RailPanelDrawable)
            fadingView.setVisibility(View.GONE);
            return;
        }
        Drawable background = fadingView.getBackground();
        if (background instanceof GradientDrawable) {
            background.mutate();
            ((GradientDrawable) background).setColors(
                    new int[] {Color.TRANSPARENT, backgroundColor});
        }
    }

    @Override
    public void onTransitionStart() {
        super.onTransitionStart();
        // MOD: the list keeps its full width in the rail (the dock clips it), so the frozen layout stays right
        mInTransition = true;
        if (!mHeadersEnabled) {
            // When enabling headers fragment,  the RowHeaderView gets a focus but
            // isShown() is still false because its parent is INVISIBLE, accessibility
            // event is not sent.
            // Workaround is: prevent focus to a child view during transition and put
            // focus on it after transition is done.
            final VerticalGridView listView = getVerticalGridView();
            if (listView != null) {
                listView.setDescendantFocusability(ViewGroup.FOCUS_BEFORE_DESCENDANTS);
                if (listView.hasFocus()) {
                    listView.requestFocus();
                }
            }
        }
    }

    @Override
    public void onTransitionEnd() {
        mInTransition = false;
        updateRailLabels(); // MOD: hide the labels of the closed rail
        if (mHeadersEnabled) {
            final VerticalGridView listView = getVerticalGridView();
            if (listView != null) {
                listView.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
                if (listView.hasFocus()) {
                    listView.requestFocus();
                }
            }
        }
        super.onTransitionEnd();
    }

    public boolean isScrolling() {
        return getVerticalGridView().getScrollState()
                != HorizontalGridView.SCROLL_STATE_IDLE;
    }
}
