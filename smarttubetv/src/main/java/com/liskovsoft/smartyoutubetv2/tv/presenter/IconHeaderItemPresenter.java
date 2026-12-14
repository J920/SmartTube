package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.ListRow;
import androidx.leanback.widget.PageRow;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.RowHeaderPresenter;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

public class IconHeaderItemPresenter extends RowHeaderPresenter {
    private static final String TAG = IconHeaderItemPresenter.class.getSimpleName();
    private float mUnselectedAlpha;
    private final int mResId;
    private final String mIconUrl;
    private Drawable mDefaultIcon;

    private final boolean mDividerAbove;

    public IconHeaderItemPresenter(int resId, String iconUrl) {
        this(resId, iconUrl, false);
    }

    /**
     * @param dividerAbove MOD: YouTube TV (2026) like group separator above the item
     */
    public IconHeaderItemPresenter(int resId, String iconUrl, boolean dividerAbove) {
        mResId = resId;
        mIconUrl = iconUrl;
        mDividerAbove = dividerAbove;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup viewGroup) {
        mUnselectedAlpha = viewGroup.getResources()
                .getFraction(R.fraction.rail_item_unselect_alpha, 1, 1); // MOD: was lb_browse_header_unselect_alpha
        LayoutInflater inflater = (LayoutInflater) viewGroup.getContext()
                .getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        mDefaultIcon = new ColorDrawable(ContextCompat.getColor(viewGroup.getContext(), R.color.lb_grey));

        View view = inflater.inflate(R.layout.icon_header_item, null);
        view.setAlpha(mUnselectedAlpha); // Initialize icons to be at half-opacity.
        // MOD: the focus highlight spans the whole panel (YouTube TV like)
        ViewGroup.MarginLayoutParams lp = new ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(viewGroup.getResources().getDimensionPixelSize(R.dimen.rail_item_margin_end));
        view.setLayoutParams(lp);
        View divider = view.findViewById(R.id.header_divider);
        if (divider != null) {
            divider.setVisibility(mDividerAbove ? View.VISIBLE : View.GONE);
        }

        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(Presenter.ViewHolder viewHolder, Object item) {
        HeaderItem headerItem;

        if (item instanceof PageRow) {
            headerItem = ((PageRow) item).getHeaderItem();
        } else {
            headerItem = ((ListRow) item).getHeaderItem();
        }

        View rootView = viewHolder.view;
        rootView.setFocusable(true);

        ImageView iconView = rootView.findViewById(R.id.header_icon);
        if (iconView != null) {
            // MOD: app icons follow the rail item state (dark on the white focus pill), remote images keep their colors
            ImageViewCompat.setImageTintList(iconView, mIconUrl == null && mResId > 0 ?
                    ContextCompat.getColorStateList(rootView.getContext(), R.color.rail_item_content) : null);

            if (mIconUrl != null) {
                Glide.with(rootView.getContext())
                        .load(mIconUrl)
                        .apply(ViewUtil.glideOptions().error(mDefaultIcon))
                        .listener(mErrorListener)
                        .into(iconView);

                //ViewUtil.makeMonochrome(iconView);
            } else {
                Drawable icon = mResId > 0 ? createRailIcon(rootView.getContext(), mResId) : mDefaultIcon;
                iconView.setImageDrawable(icon);
            }
        }

        TextView label = rootView.findViewById(R.id.header_label);
        if (label != null) {
            label.setText(headerItem.getName());
        }
    }

    /**
     * MOD: YouTube TV like rail icon: an outline icon, the filled one for the current section (activated item).
     */
    private static Drawable createRailIcon(Context context, int resId) {
        Drawable filled = ContextCompat.getDrawable(context, resId);
        int outlineId = 0;
        try {
            String name = context.getResources().getResourceEntryName(resId).replaceFirst("^icon_", "");
            outlineId = context.getResources().getIdentifier("rail_outline_" + name, "drawable", context.getPackageName());
        } catch (Exception e) {
            // NOP
        }
        if (outlineId == 0 || filled == null) {
            return filled;
        }
        StateListDrawable icon = new StateListDrawable();
        icon.addState(new int[] {android.R.attr.state_activated}, filled);
        icon.addState(new int[] {}, ContextCompat.getDrawable(context, outlineId));
        return icon;
    }

    @Override
    public void onUnbindViewHolder(Presenter.ViewHolder viewHolder) {
        // NOP
    }

    // TODO: This is a temporary fix. Remove me when leanback onCreateViewHolder no longer sets the
    // mUnselectAlpha, and also assumes the xml inflation will return a RowHeaderView.
    @Override
    protected void onSelectLevelChanged(RowHeaderPresenter.ViewHolder holder) {
        // MOD: the current section stays highlighted in the collapsed rail
        float baseAlpha = holder.view.isActivated() ? 1.0f : mUnselectedAlpha;
        holder.view.setAlpha(baseAlpha + holder.getSelectLevel() *
                (1.0f - baseAlpha));
    }

    private final RequestListener<Drawable> mErrorListener = new RequestListener<Drawable>() {
        @Override
        public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<Drawable> target, boolean isFirstResource) {
            Log.e(TAG, "Glide load failed: " + e);
            return false;
        }

        @Override
        public boolean onResourceReady(Drawable resource, Object model, Target<Drawable> target, DataSource dataSource, boolean isFirstResource) {
            return false;
        }
    };
}
