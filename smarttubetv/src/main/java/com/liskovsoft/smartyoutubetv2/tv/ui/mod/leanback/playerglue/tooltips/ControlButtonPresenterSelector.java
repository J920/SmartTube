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
package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tooltips;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.leanback.widget.Action;
import androidx.leanback.widget.PlaybackControlsRow;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.PresenterSelector;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.PaddingAction;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.TwoStateAction;

/**
 * Displays primary and secondary controls for a {@link PlaybackControlsRow}.
 *
 * Binds to items of type {@link Action}.
 */
public class ControlButtonPresenterSelector extends PresenterSelector {
    private final ControlButtonPresenter mPrimaryPresenter =
            new ControlButtonPresenter(androidx.leanback.R.layout.lb_control_button_primary);
    private final ControlButtonPresenter mSecondaryPresenter =
            new ControlButtonPresenter(androidx.leanback.R.layout.lb_control_button_secondary);
    private final Presenter[] mPresenters = new Presenter[]{mPrimaryPresenter};

    public ControlButtonPresenterSelector(boolean tooltipsEnabled) {
        mPrimaryPresenter.tooltipsEnabled = mSecondaryPresenter.tooltipsEnabled = tooltipsEnabled;
    }

    /**
     * Returns the presenter for primary controls.
     */
    public Presenter getPrimaryPresenter() {
        return mPrimaryPresenter;
    }

    /**
     * Returns the presenter for secondary controls.
     */
    public Presenter getSecondaryPresenter() {
        return mSecondaryPresenter;
    }

    /**
     * Always returns the presenter for primary controls.
     */
    @Override
    public Presenter getPresenter(Object item) {
        return mPrimaryPresenter;
    }

    @Override
    public Presenter[] getPresenters() {
        return mPresenters;
    }

    static class ActionViewHolder extends Presenter.ViewHolder {
        ImageView mIcon;
        TextView mLabel;
        View mFocusableView;
        // MOD: the inflated sizes, restored when the button is bound to another action
        final int mOrigHeight;
        final int mOrigMinWidth;
        final int mOrigIconSize;
        final int mOrigPaddingH;

        public ActionViewHolder(View view) {
            super(view);
            mIcon = (ImageView) view.findViewById(androidx.leanback.R.id.icon);
            mLabel = (TextView) view.findViewById(androidx.leanback.R.id.label);
            mFocusableView = view.findViewById(androidx.leanback.R.id.button);
            ViewGroup.LayoutParams lp = view.getLayoutParams();
            ViewGroup.LayoutParams iconLp = mIcon.getLayoutParams();
            mOrigHeight = lp != null ? lp.height : 0;
            mOrigMinWidth = view.getMinimumWidth();
            mOrigIconSize = iconLp != null ? iconLp.width : 0;
            mOrigPaddingH = view.getPaddingStart();
        }
    }

    public static class ControlButtonPresenter extends Presenter {
        private int mLayoutResourceId;
        private boolean tooltipsEnabled;
        // MOD: resolved once (see resolveSizes), not on every bind
        private int mPlayButtonSize;
        private int mPlayIconSize;
        private int mPillPadding;
        private int mAvatarPadding;

        ControlButtonPresenter(int layoutResourceId) {
            mLayoutResourceId = layoutResourceId;
        }

        @Override
        public ViewHolder onCreateViewHolder(ViewGroup parent) {
            resolveSizes(parent.getResources());
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(mLayoutResourceId, parent, false);
            return new ActionViewHolder(v);
        }

        private void resolveSizes(android.content.res.Resources res) {
            if (mPlayButtonSize != 0) {
                return;
            }
            mPlayButtonSize = res.getDimensionPixelSize(R.dimen.player_play_button_size);
            mPlayIconSize = res.getDimensionPixelSize(R.dimen.player_play_icon_size);
            mPillPadding = res.getDimensionPixelSize(R.dimen.player_button_pill_padding);
            mAvatarPadding = res.getDimensionPixelSize(R.dimen.player_button_avatar_padding);
        }

        // Used inside: com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.ControlBarPresenter.ViewHolder.bindControlToAction()
        // Restore focus: com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.ControlBar.onRequestFocusInDescendants()
        @Override
        public void onBindViewHolder(ViewHolder viewHolder, Object item) {
            Action action = (Action) item;
            ActionViewHolder vh = (ActionViewHolder) viewHolder;

            vh.mIcon.setImageDrawable(action.getIcon());
            if (action instanceof PaddingAction) {
                int padding = ((PaddingAction) action).getPadding();
                if (padding > 0) {
                    vh.mIcon.setPadding(padding, padding, padding, padding);
                }
            }
            CharSequence pillText = getPillText(vh.view, action);
            if (vh.mLabel != null) {
                if (pillText != null) {
                    vh.mLabel.setText(pillText);
                } else if (action.getIcon() == null) {
                    vh.mLabel.setText(action.getLabel1());
                } else {
                    vh.mLabel.setText(null);
                }
                // MOD: the YouTube TV like button shows either the icon or the text
                vh.mLabel.setVisibility(TextUtils.isEmpty(vh.mLabel.getText()) ? View.GONE : View.VISIBLE);
            }
            if (pillText != null || action.getIcon() == null) {
                vh.mIcon.setVisibility(View.GONE);
                setHorizontalPadding(vh.view, mPillPadding);
            } else {
                vh.mIcon.setVisibility(View.VISIBLE);
                setHorizontalPadding(vh.view, vh.mOrigPaddingH);
            }

            // MOD: the channel avatar keeps its colors and fills the circle, app icons follow the focus state
            boolean isAvatar = action instanceof PaddingAction && ((PaddingAction) action).getPadding() > 0;
            ImageViewCompat.setImageTintList(vh.mIcon, isAvatar ? null :
                    ContextCompat.getColorStateList(vh.view.getContext(), R.color.player_button_content));
            setIconSize(vh, isAvatar);
            setPlayButtonSize(vh, action instanceof PlaybackControlsRow.PlayPauseAction);
            if (isAvatar) {
                setHorizontalPadding(vh.view, mAvatarPadding);
            }
            CharSequence contentDescription = TextUtils.isEmpty(action.getLabel2())
                    ? action.getLabel1() : action.getLabel2();
            if (!TextUtils.equals(vh.mFocusableView.getContentDescription(), contentDescription)) {
                vh.mFocusableView.setContentDescription(contentDescription);
                vh.mFocusableView.sendAccessibilityEvent(
                        AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED);

                // MOD: enable control tooltips
                if (tooltipsEnabled) {
                    TooltipCompatHandler.setTooltipText(vh.mFocusableView, action.getLabel1());
                }
            }
        }

        /**
         * MOD: YouTube TV (2025) player: "Description" and "Subscribe" are text pills.
         */
        private static CharSequence getPillText(View view, Action action) {
            int id = (int) action.getId();
            if (id == R.id.action_info) {
                return view.getContext().getString(R.string.player_description);
            }
            if (id == R.id.action_subscribe && action instanceof PlaybackControlsRow.MultiAction) {
                boolean subscribed = ((PlaybackControlsRow.MultiAction) action).getIndex() == TwoStateAction.INDEX_ON;
                return view.getContext().getString(subscribed ?
                        R.string.player_subscribed : R.string.player_subscribe);
            }
            return null;
        }

        /**
         * MOD: YouTube TV like play/pause: larger than the other buttons.
         */
        private void setPlayButtonSize(ActionViewHolder vh, boolean isPlay) {
            ViewGroup.LayoutParams lp = vh.view.getLayoutParams();
            if (lp == null) {
                return;
            }
            int size = isPlay ? mPlayButtonSize : vh.mOrigHeight;
            int minWidth = isPlay ? size : vh.mOrigMinWidth;
            if (lp.height != size) {
                lp.height = size;
                vh.view.setLayoutParams(lp);
            }
            vh.view.setMinimumWidth(minWidth);
            if (isPlay) {
                ViewGroup.LayoutParams iconLp = vh.mIcon.getLayoutParams();
                if (iconLp != null && iconLp.width != mPlayIconSize) {
                    iconLp.width = mPlayIconSize;
                    iconLp.height = mPlayIconSize;
                    vh.mIcon.setLayoutParams(iconLp);
                }
            }
        }

        private void setIconSize(ActionViewHolder vh, boolean isAvatar) {
            ViewGroup.LayoutParams lp = vh.mIcon.getLayoutParams();
            if (lp == null) {
                return;
            }
            int size = isAvatar ? vh.view.getMinimumWidth() - 2 * mAvatarPadding : vh.mOrigIconSize;
            if (size > 0 && lp.width != size) {
                lp.width = size;
                lp.height = size;
                vh.mIcon.setLayoutParams(lp);
            }
            if (isAvatar) {
                vh.mIcon.setPadding(0, 0, 0, 0);
            }
        }

        private static void setHorizontalPadding(View view, int padding) {
            view.setPaddingRelative(padding, view.getPaddingTop(), padding, view.getPaddingBottom());
        }

        @Override
        public void onUnbindViewHolder(ViewHolder viewHolder) {
            ActionViewHolder vh = (ActionViewHolder) viewHolder;
            vh.mIcon.setImageDrawable(null);
            if (vh.mLabel != null) {
                vh.mLabel.setText(null);
            }
            vh.mFocusableView.setContentDescription(null);
        }

        @Override
        public void setOnClickListener(ViewHolder viewHolder,
                                       View.OnClickListener listener) {
            ((ActionViewHolder) viewHolder).mFocusableView.setOnClickListener(listener);
        }

        public void setOnLongClickListener(ViewHolder viewHolder,
                                       View.OnLongClickListener listener) {
            ((ActionViewHolder) viewHolder).mFocusableView.setOnLongClickListener(listener);
        }
    }
}
