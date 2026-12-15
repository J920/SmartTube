package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.view.ViewGroup;
import androidx.leanback.widget.BaseGridView;
import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.RowPresenter;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

public class CustomListRowPresenter extends ListRowPresenter {
    public CustomListRowPresenter() {
        super(ViewUtil.FOCUS_ZOOM_FACTOR, ViewUtil.FOCUS_DIMMER_ENABLED);
        setSelectEffectEnabled(ViewUtil.ROW_SELECT_EFFECT_ENABLED);
    }

    @Override
    protected RowPresenter.ViewHolder createRowViewHolder(ViewGroup parent) {
        RowPresenter.ViewHolder vh = super.createRowViewHolder(parent);
        if (ViewUtil.isCardFocusRingEnabled(parent.getContext())) {
            HorizontalGridView grid = ((ListRowPresenter.ViewHolder) vh).getGridView();
            alignFocusedToStart(grid);
            ViewUtil.disableItemAnimations(grid);
        }
        return vh;
    }

    /**
     * MOD: YouTube TV keeps the focused card at the start of the row (where the first card sits),
     * the cards before it slide under the rail. Only the end of the row stops at the edge.
     */
    private static void alignFocusedToStart(HorizontalGridView grid) {
        grid.setItemAlignmentOffset(0);
        grid.setItemAlignmentOffsetPercent(0);
        grid.setWindowAlignment(BaseGridView.WINDOW_ALIGN_HIGH_EDGE);
        grid.setWindowAlignmentOffsetPercent(BaseGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED);
        grid.setWindowAlignmentOffset(grid.getPaddingStart());
        // The rows get their start padding later (and it changes with the rail), so follow it
        grid.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (grid.getWindowAlignmentOffset() != grid.getPaddingStart()) {
                grid.setWindowAlignmentOffset(grid.getPaddingStart());
            }
        });
    }
}
