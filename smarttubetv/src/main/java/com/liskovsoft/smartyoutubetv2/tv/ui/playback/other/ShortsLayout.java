package com.liskovsoft.smartyoutubetv2.tv.ui.playback.other;

import android.content.Context;
import android.view.View;
import androidx.leanback.animation.MotionSpec;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * MOD: YouTube TV like Shorts player.<br/>
 * Vertical videos get a blurred, darkened thumbnail around them instead of black bars,
 * and the title and channel sit on the right of the video while the controls are hidden.<br/>
 * Only with the YouTube TV scheme.
 */
public class ShortsLayout {
    private static final float MAX_VERTICAL_ASPECT = 0.9f;
    private static final int BACKDROP_WIDTH = 32;
    private static final int BACKDROP_HEIGHT = 18;
    private final View mRoot;
    private final View mBackdropFrame;
    private final ImageView mBackdrop;
    private final View mInfo;
    private final TextView mTitle;
    private final TextView mChannelName;
    private final ImageView mAvatar;
    private final TextView mDetails;
    private final boolean mEnabled;
    private float mAspect;
    private boolean mControlsVisible;
    private Video mVideo;
    private String mBackdropUrl;
    private String mAvatarUrl;

    public ShortsLayout(View root) {
        mRoot = root;
        mBackdropFrame = root.findViewById(R.id.shorts_backdrop_frame);
        mBackdrop = root.findViewById(R.id.shorts_backdrop);
        mInfo = root.findViewById(R.id.shorts_info);
        mTitle = root.findViewById(R.id.shorts_title);
        mChannelName = root.findViewById(R.id.shorts_channel_name);
        mAvatar = root.findViewById(R.id.shorts_channel_avatar);
        mDetails = root.findViewById(R.id.shorts_details);
        mEnabled = mBackdropFrame != null && mInfo != null && ViewUtil.isCardFocusRingEnabled(root.getContext());
        mRoot.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) {
                update();
            }
        });
    }

    public void setVideo(Video video) {
        if (!mEnabled) {
            return;
        }

        boolean changed = mVideo == null || video == null || !String.valueOf(mVideo.videoId).equals(String.valueOf(video.videoId));
        mVideo = video;

        if (changed) {
            mAvatarUrl = null;
            mAvatar.setVisibility(View.GONE);
        }

        bindInfo();
        update();
    }

    public void setChannelIcon(String url) {
        if (!mEnabled || url == null || url.equals(mAvatarUrl)) {
            return;
        }

        mAvatarUrl = url;
        Context context = mAvatar.getContext();
        if (!ViewUtil.isContextAlive(context)) {
            return;
        }
        mAvatar.setVisibility(View.VISIBLE);
        Glide.with(context).load(url).apply(ViewUtil.glideOptions()).circleCrop().into(mAvatar);
    }

    public void setVideoAspect(float aspect) {
        if (!mEnabled) {
            return;
        }

        mAspect = aspect;
        update();
    }

    public void setControlsVisible(boolean visible) {
        if (!mEnabled) {
            return;
        }

        mControlsVisible = visible;

        if (isActive()) {
            mInfo.animate().cancel();
            mInfo.animate().alpha(visible ? 0f : 1f).setDuration(200).setInterpolator(MotionSpec.EASE).start();
        }
    }

    private boolean isActive() {
        return mEnabled && mAspect > 0 && mAspect < MAX_VERTICAL_ASPECT;
    }

    private void bindInfo() {
        if (mVideo == null) {
            return;
        }

        mTitle.setText(mVideo.getTitle());
        String author = mVideo.getAuthor();
        mChannelName.setText(author);
        CharSequence details = mVideo.getSecondTitleFull();
        // The second title usually starts with the author: don't repeat it
        if (details != null && author != null && details.toString().startsWith(author)) {
            String rest = details.toString().substring(author.length()).trim();
            details = rest.startsWith("•") ? rest.substring(1).trim() : rest;
        }
        mDetails.setText(details);
        mDetails.setVisibility(details != null && details.length() > 0 ? View.VISIBLE : View.GONE);
    }

    private void update() {
        if (!mEnabled) {
            return;
        }

        boolean active = isActive();
        mBackdropFrame.setVisibility(active ? View.VISIBLE : View.GONE);
        mInfo.setVisibility(active && mVideo != null ? View.VISIBLE : View.GONE);

        if (!active) {
            return;
        }

        loadBackdrop();

        int width = mRoot.getWidth();
        int height = mRoot.getHeight();
        if (width > 0 && height > 0) {
            int videoWidth = (int) (height * mAspect);
            int gap = mRoot.getResources().getDimensionPixelSize(R.dimen.shorts_info_gap);
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) mInfo.getLayoutParams();
            int start = (width + videoWidth) / 2 + gap;
            // Never wider than the space right of the video (the title wraps instead)
            int maxWidth = mRoot.getResources().getDimensionPixelSize(R.dimen.shorts_info_width);
            int infoWidth = Math.max(0, Math.min(maxWidth, width - start - gap));
            if (lp.getMarginStart() != start || lp.width != infoWidth) {
                lp.setMarginStart(start);
                lp.width = infoWidth;
                mInfo.setLayoutParams(lp);
            }
        }

        mInfo.setAlpha(mControlsVisible ? 0f : 1f);
    }

    private void loadBackdrop() {
        String url = mVideo != null ? mVideo.getCardImageUrl() : null;
        if (url == null || url.equals(mBackdropUrl)) {
            return;
        }

        mBackdropUrl = url;
        Context context = mBackdrop.getContext();
        if (!ViewUtil.isContextAlive(context)) {
            return;
        }
        // A tiny bitmap stretched over the screen looks like a strong blur
        Glide.with(context)
                .load(url)
                .override(BACKDROP_WIDTH, BACKDROP_HEIGHT)
                .into(mBackdrop);
    }
}
