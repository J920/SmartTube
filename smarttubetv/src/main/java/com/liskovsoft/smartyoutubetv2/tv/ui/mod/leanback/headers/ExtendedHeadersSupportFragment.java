package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.headers;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.leanback.widget.VerticalGridView;
import com.bumptech.glide.Glide;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.AccountSelectionPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.AccountSettingsPresenter;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;
import android.view.KeyEvent;
import android.view.View;
import android.view.View.OnLayoutChangeListener;
import androidx.leanback.app.HeadersSupportFragment;
import androidx.leanback.widget.ItemBridgeAdapter;
import androidx.leanback.widget.Row;
import androidx.leanback.widget.RowHeaderPresenter;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.helpers.KeyHelpers;

public class ExtendedHeadersSupportFragment extends HeadersSupportFragment {
    public interface OnHeaderLongPressedListener {
        /**
         * Called when a header item has been long pressed.
         *
         * @param viewHolder Row ViewHolder object corresponding to the selected Header.
         * @param row Row object corresponding to the selected Header.
         */
        void onHeaderLongPressed(RowHeaderPresenter.ViewHolder viewHolder, Row row);
    }

    private OnHeaderLongPressedListener mOnHeaderLongPressedListener;

    public ExtendedHeadersSupportFragment() {
        Helpers.setField(this, "mAdapterListener", mCustomAdapterListener);
    }

    // MOD: YouTube TV like rail top: account and Search above the sections
    private View mRailAccountItem;

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        addRailTop(view);
    }

    @Override
    public void onResume() {
        super.onResume();
        updateRailAccount();
    }

    private void addRailTop(View root) {
        VerticalGridView grid = getVerticalGridView();
        if (!(root instanceof RelativeLayout) || grid == null || !isRailEnabled()) {
            return;
        }

        LinearLayout top = new LinearLayout(root.getContext());
        top.setId(View.generateViewId());
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPaddingRelative(grid.getPaddingStart(), grid.getPaddingTop(), 0, 0);
        RelativeLayout.LayoutParams topLp = new RelativeLayout.LayoutParams(
                grid.getLayoutParams().width, ViewGroup.LayoutParams.WRAP_CONTENT);
        top.setLayoutParams(topLp);

        mRailAccountItem = createRailTopItem(top, R.drawable.rail_outline_account, getString(R.string.rail_sign_in));
        mRailAccountItem.setOnClickListener(v -> AccountSelectionPresenter.instance(v.getContext()).nextAccountOrDialog());
        mRailAccountItem.setOnLongClickListener(v -> {
            AccountSettingsPresenter.instance(v.getContext()).show();
            return true;
        });
        View searchItem = createRailTopItem(top, R.drawable.rail_outline_search, getString(R.string.lb_search_bar_hint));
        searchItem.setOnClickListener(v -> SearchPresenter.instance(v.getContext()).startSearch(null));

        ((RelativeLayout) root).addView(top, 0);

        // The sections go under the rail top
        RelativeLayout.LayoutParams gridLp = (RelativeLayout.LayoutParams) grid.getLayoutParams();
        gridLp.addRule(RelativeLayout.BELOW, top.getId());
        grid.setLayoutParams(gridLp);
        grid.setPaddingRelative(grid.getPaddingStart(), 0, grid.getPaddingEnd(), grid.getPaddingBottom());

        updateRailAccount();
    }

    private View createRailTopItem(ViewGroup parent, int iconResId, CharSequence label) {
        View item = LayoutInflater.from(parent.getContext()).inflate(R.layout.icon_header_item, parent, false);
        item.setFocusable(true);
        item.setFocusableInTouchMode(true);
        ImageView icon = item.findViewById(R.id.header_icon);
        icon.setImageResource(iconResId);
        ImageViewCompat.setImageTintList(icon, ContextCompat.getColorStateList(parent.getContext(), R.color.rail_item_content));
        TextView text = item.findViewById(R.id.header_label);
        text.setText(label);
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) item.getLayoutParams();
        lp.setMarginEnd(getResources().getDimensionPixelSize(R.dimen.rail_item_margin_end));
        lp.bottomMargin = getResources().getDimensionPixelSize(R.dimen.browse_headers_vertical_spacing);
        parent.addView(item, lp);
        registerRailLabel(item); // MOD: the label shows/hides with the rail like the section labels
        return item;
    }

    /**
     * The account item shows the signed-in account (avatar and name) or "Sign in".
     */
    private void updateRailAccount() {
        if (mRailAccountItem == null || getContext() == null) {
            return;
        }
        ImageView icon = mRailAccountItem.findViewById(R.id.header_icon);
        TextView text = mRailAccountItem.findViewById(R.id.header_label);
        Account account = MediaServiceManager.instance().getSelectedAccount();
        if (account == null) {
            text.setText(R.string.rail_sign_in);
            ImageViewCompat.setImageTintList(icon, ContextCompat.getColorStateList(getContext(), R.color.rail_item_content));
            icon.setImageResource(R.drawable.rail_outline_account);
            return;
        }
        text.setText(account.getName() != null ? account.getName() : account.getEmail());
        if (account.getAvatarImageUrl() != null) {
            ImageViewCompat.setImageTintList(icon, null);
            Glide.with(getContext())
                    .load(account.getAvatarImageUrl())
                    .apply(ViewUtil.glideOptions())
                    .circleCrop()
                    .into(icon);
        }
    }

    public void setOnHeaderLongPressedListener(OnHeaderLongPressedListener listener) {
        mOnHeaderLongPressedListener = listener;
    }

    private final ItemBridgeAdapter.AdapterListener mCustomAdapterListener =
            new ItemBridgeAdapter.AdapterListener() {
                @Override
                public void onCreate(final ItemBridgeAdapter.ViewHolder viewHolder) {
                    ItemBridgeAdapter.Wrapper wrapper = (ItemBridgeAdapter.Wrapper) Helpers.getField(ExtendedHeadersSupportFragment.this, "mWrapper");
                    OnLayoutChangeListener layoutChangeListener = (OnLayoutChangeListener) Helpers.getField(ExtendedHeadersSupportFragment.this, "sLayoutChangeListener");

                    View headerView = viewHolder.getViewHolder().view;
                    headerView.setOnClickListener(v -> {
                        OnHeaderClickedListener onHeaderClickedListener =
                                (OnHeaderClickedListener) Helpers.getField(ExtendedHeadersSupportFragment.this, "mOnHeaderClickedListener");
                        if (onHeaderClickedListener != null) {
                            onHeaderClickedListener.onHeaderClicked(
                                    (RowHeaderPresenter.ViewHolder) viewHolder.getViewHolder(),
                                    (Row) viewHolder.getItem());
                        }
                    });

                    // NEW CODE
                    headerView.setOnLongClickListener(v -> {
                        if (mOnHeaderLongPressedListener != null) {
                            mOnHeaderLongPressedListener.onHeaderLongPressed(
                                    (RowHeaderPresenter.ViewHolder) viewHolder.getViewHolder(),
                                    (Row) viewHolder.getItem());
                            return true; // don't provoke single click event
                        }

                        return false; // work as usual
                    });

                    // NEW CODE
                    headerView.setOnKeyListener((v, keyCode, event) -> {
                        if (mOnHeaderLongPressedListener != null) {
                            if (KeyHelpers.isMenuKey(keyCode)) {
                                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                                    mOnHeaderLongPressedListener.onHeaderLongPressed(
                                            (RowHeaderPresenter.ViewHolder) viewHolder.getViewHolder(),
                                            (Row) viewHolder.getItem());
                                }
                            }
                        }

                        return false; // enable navigation events
                    });

                    if (wrapper != null) {
                        viewHolder.itemView.addOnLayoutChangeListener(layoutChangeListener);
                    } else {
                        headerView.addOnLayoutChangeListener(layoutChangeListener);
                    }
                }

            };
}
