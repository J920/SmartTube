package com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.leanback.app.PlaybackSupportFragment;
import com.google.android.exoplayer2.ui.AspectRatioFrameLayout;
import com.google.android.exoplayer2.ui.AspectRatioFrameLayout.ResizeMode;
import com.google.android.exoplayer2.ui.SubtitleView;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerEngine;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * Subclass of {@link PlaybackSupportFragment} that is responsible for providing a {@link SurfaceView}
 * and rendering video.
 */
public class SurfacePlaybackFragment extends PlaybackSupportFragment {
    private SurfaceWrapper mVideoSurfaceWrapper;
    private AspectRatioFrameLayout mVideoSurfaceRoot;
    private SubtitleView mLeanbackSubtitles;
    private int mSubtitlesPadding;
    private int mBackgroundResId;
    private float mAspectRatio;
    private float mPixelRatio = 1.0f;
    private float mVideoAspectRatio;
    // MOD: YouTube TV like player next to a side panel
    private static final float FIT_MARGIN_FRACTION = 0.028f;
    // The player panels (comments, settings) take the right 37.5% of the screen
    private static final float FIT_PANEL_FRACTION = 0.375f;
    private VideoFrameMask mFrameMask;
    private int mFitGravity;
    private int mZoomPercents = 100;
    private int mNormalZoom = 100;
    private float mFitProgress;
    private android.animation.ValueAnimator mFitAnimator;
    private static final long FIT_ANIMATION_MS = 0; // see animateFit()

    @Override
    public View onCreateView(
            LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        ViewGroup root = (ViewGroup) super.onCreateView(inflater, container, savedInstanceState);
        if (root == null) {
            throw new IllegalStateException("Can't create root of SurfacePlaybackFragment");
        }
        mVideoSurfaceWrapper = (PlayerTweaksData.instance(getContext()).isTextureViewEnabled() ||
                PlayerData.instance(getContext()).getRotationAngle() != 0) ?
                new TextureViewWrapper(getContext(), root) : new SurfaceViewWrapper(getContext(), root);
        mVideoSurfaceRoot = root.findViewById(com.liskovsoft.smartyoutubetv2.tv.R.id.surface_root);
        mVideoSurfaceRoot.addView(mVideoSurfaceWrapper.getSurfaceView(), 0);
        mVideoSurfaceRoot.setAspectRatioListener((targetAspectRatio, naturalAspectRatio, aspectRatioMismatch) -> scaleIfNeeded());
        mLeanbackSubtitles = root.findViewById(com.liskovsoft.smartyoutubetv2.tv.R.id.leanback_subtitles);
        mSubtitlesPadding = mLeanbackSubtitles.getPaddingLeft();
        setBackgroundType(PlaybackSupportFragment.BG_LIGHT);

        // MOD: YouTube TV like player next to a side panel: rounded video on the page color
        if (com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil.isCardFocusRingEnabled(getContext())) {
            mFrameMask = new VideoFrameMask(getContext());
            mFrameMask.setTarget(mVideoSurfaceRoot);
            mFrameMask.setVisibility(View.GONE);
            ViewGroup surfaceParent = (ViewGroup) mVideoSurfaceRoot.getParent();
            surfaceParent.addView(mFrameMask, surfaceParent.indexOfChild(mVideoSurfaceRoot) + 1,
                    new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        return root;
    }

    /**
     * Adds {@link SurfaceHolder.Callback} to {@link SurfaceView}.
     */
    public void setSurfaceHolderCallback(SurfaceHolder.Callback callback) {
        if (mVideoSurfaceWrapper != null) {
            mVideoSurfaceWrapper.setSurfaceHolderCallback(callback);
        }
    }

    @Override
    protected void onVideoSizeChanged(int width, int height) {
        mVideoAspectRatio = ((float) width) / height;
        mVideoSurfaceRoot.setAspectRatio(calculateAspectRatio());
    }

    /**
     * Returns the surface view.
     */
    public View getSurfaceView() {
        return mVideoSurfaceWrapper.getSurfaceView();
    }

    @Override
    public void onDestroyView() {
        if (mFitAnimator != null) {
            mFitAnimator.removeAllListeners();
            mFitAnimator.cancel();
            mFitAnimator = null;
        }
        mVideoSurfaceWrapper = null;
        super.onDestroyView();
    }

    /** Returns the {@link ResizeMode}. */
    protected @ResizeMode int getResize() {
        return mVideoSurfaceRoot.getResizeMode();
    }

    /**
     * Sets the {@link ResizeMode}.
     *
     * @param resizeMode The {@link ResizeMode}.
     */
    protected void setResize(@ResizeMode int resizeMode) {
        mVideoSurfaceRoot.setResizeMode(resizeMode);
    }

    protected void setZoom(int percents) {
        mZoomPercents = percents;
        if (mFrameMask == null) {
            mVideoSurfaceRoot.setZoom(percents);
            return;
        }
        // MOD: a side panel opens or closes with a zoom and a gravity change in one go: wait for the gravity
        mVideoSurfaceRoot.removeCallbacks(mApplyZoom);
        mVideoSurfaceRoot.post(mApplyZoom);
    }

    private final Runnable mApplyZoom = () -> {
        if (mFitGravity == 0) {
            mNormalZoom = mZoomPercents;
        }
        applyFitState();
    };

    protected void setAspect(float aspectRatio) {
        mAspectRatio = aspectRatio;
        mVideoSurfaceRoot.setAspectRatio(calculateAspectRatio());
    }

    protected void setRotation(int angle) {
        if (Helpers.floatEquals(mVideoSurfaceRoot.getRotation(), angle) || mVideoSurfaceWrapper == null) {
            return;
        }

        if (mVideoSurfaceWrapper instanceof TextureViewWrapper) {
            mVideoSurfaceRoot.setRotation(angle);
        } else {
            mVideoSurfaceRoot.removeView(mVideoSurfaceWrapper.getSurfaceView());
            mVideoSurfaceWrapper = new TextureViewWrapper(getContext(), (ViewGroup) getView());
            mVideoSurfaceRoot.addView(mVideoSurfaceWrapper.getSurfaceView(), 0);
            mVideoSurfaceRoot.setRotation(angle);

            ((PlayerEngine) this).restartEngine();
        }
    }

    protected void setFlipEnabled(boolean enabled) {
        float scaleX = enabled ? -1f : 1f;

        if (Helpers.floatEquals(mVideoSurfaceRoot.getScaleX(), scaleX) || mVideoSurfaceWrapper == null) {
            return;
        }

        if (mVideoSurfaceWrapper instanceof TextureViewWrapper) {
            mVideoSurfaceRoot.setScaleX(scaleX);
        } else {
            mVideoSurfaceRoot.removeView(mVideoSurfaceWrapper.getSurfaceView());
            mVideoSurfaceWrapper = new TextureViewWrapper(getContext(), (ViewGroup) getView());
            mVideoSurfaceRoot.addView(mVideoSurfaceWrapper.getSurfaceView(), 0);
            mVideoSurfaceRoot.setScaleX(scaleX);

            ((PlayerEngine) this).restartEngine();
        }
    }

    private void scaleIfNeeded() {
        if (!(mVideoSurfaceWrapper instanceof TextureViewWrapper)) {
            return;
        }

        if (mVideoSurfaceRoot.getWidth() == 0 || mVideoSurfaceRoot.getHeight() == 0) {
            return;
        }

        float angle = mVideoSurfaceRoot.getRotation();

        int width, height;

        if (Helpers.floatEquals(angle, 90) || Helpers.floatEquals(angle, 270)) {
            float ratio = mVideoSurfaceRoot.getWidth() / ((float) mVideoSurfaceRoot.getHeight());

            width = mVideoSurfaceRoot.getHeight();
            height = (int) (mVideoSurfaceRoot.getHeight() / ratio);
        } else {
            width = mVideoSurfaceRoot.getWidth();
            height = mVideoSurfaceRoot.getHeight();
        }

        // https://stackoverflow.com/questions/52196362/how-resize-textureview-to-fullscreen-when-rotation-90
        View textureView = mVideoSurfaceWrapper.getSurfaceView();
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) textureView.getLayoutParams();
        params.width = width;
        params.height = height;
        params.gravity = Gravity.CENTER;
        textureView.setLayoutParams(params);
    }

    protected void setPixelRatio(float pixelRatio) {
        mPixelRatio = pixelRatio;
    }

    /**
     * Setup player's background used when controls are showed.
     * @param resId background
     */
    protected void setBackgroundResource(int resId) {
        if (resId <= 0 || mBackgroundResId == resId) {
            return;
        }

        View backgroundView = (View) Helpers.getField(this, "mBackgroundView");

        if (backgroundView != null) {
            backgroundView.setBackgroundResource(resId);
            mBackgroundResId = resId;
        }
    }

    protected void setGravity(int gravity) {
        if (mFrameMask == null) {
            ViewUtil.setGravity(mVideoSurfaceRoot, gravity);
        } else {
            applyFitFrame(gravity);
        }

        scaleSubtitles(gravity);
    }

    /**
     * MOD: YouTube TV like player next to a side panel. The video keeps a margin from the screen edge
     * (it shrinks a little more to stay clear of the panel), gets rounded corners and the page color around it.
     */
    private void applyFitFrame(int gravity) {
        boolean start = (gravity & Gravity.START) == Gravity.START && (gravity & Gravity.END) != Gravity.END;
        boolean end = (gravity & Gravity.END) == Gravity.END && !start;
        int fitGravity = start ? Gravity.START : end ? Gravity.END : 0;
        mVideoSurfaceRoot.removeCallbacks(mApplyZoom);

        if (fitGravity != 0) {
            // Panel opens: from the full screen video (same place for any gravity) to the framed one
            mFitGravity = fitGravity;
            ViewUtil.setGravity(mVideoSurfaceRoot, gravity);
            animateFit(1f, null);
        } else {
            // Panel closes: back to the normal zoom, then the normal gravity
            mNormalZoom = mZoomPercents;
            if (mFitGravity != 0) {
                animateFit(0f, () -> {
                    mFitGravity = 0;
                    ViewUtil.setGravity(mVideoSurfaceRoot, gravity);
                    applyFitState();
                });
            } else {
                ViewUtil.setGravity(mVideoSurfaceRoot, gravity);
                applyFitState();
            }
        }
    }

    private void animateFit(float target, Runnable onEnd) {
        if (mFitAnimator != null) {
            mFitAnimator.removeAllListeners();
            mFitAnimator.cancel();
            mFitAnimator = null;
        }
        if (FIT_ANIMATION_MS <= 0) {
            // Resizing the video surface every frame is too heavy for TV hardware: switch at once
            mFitProgress = target;
            applyFitState();
            if (onEnd != null) {
                onEnd.run();
            }
            return;
        }
        mFitAnimator = android.animation.ValueAnimator.ofFloat(mFitProgress, target);
        mFitAnimator.setDuration(FIT_ANIMATION_MS);
        mFitAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f));
        mFitAnimator.addUpdateListener(animation -> {
            mFitProgress = (float) animation.getAnimatedValue();
            applyFitState();
        });
        mFitAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                mFitProgress = target;
                applyFitState();
                if (onEnd != null) {
                    onEnd.run();
                }
            }
        });
        mFitAnimator.start();
    }

    /**
     * Applies the current step between the normal video (0) and the video next to the panel (1).
     */
    private void applyFitState() {
        if (mVideoSurfaceRoot == null) {
            return;
        }
        float progress = mFitGravity != 0 ? mFitProgress : 0;
        // The normal zoom may be "auto" (0 or less): that is 100% on screen
        int normal = mNormalZoom > 0 ? mNormalZoom : 100;
        int zoom = progress > 0 ? Math.round(normal + (fitZoom(normal) - normal) * progress) : mNormalZoom;
        int margin = Math.round(fitMargin() * progress);
        ViewGroup.LayoutParams params = mVideoSurfaceRoot.getLayoutParams();
        if (params instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) params;
            int marginStart = mFitGravity == Gravity.START ? margin : 0;
            int marginEnd = mFitGravity == Gravity.END ? margin : 0;
            if (lp.getMarginStart() != marginStart || lp.getMarginEnd() != marginEnd) {
                lp.setMarginStart(marginStart);
                lp.setMarginEnd(marginEnd);
                mVideoSurfaceRoot.setLayoutParams(lp);
            }
        }
        mVideoSurfaceRoot.setZoom(zoom);
        if (mFrameMask != null) {
            mFrameMask.setVisibility(progress > 0 ? View.VISIBLE : View.GONE);
            mFrameMask.setAlpha(progress);
            mFrameMask.invalidate();
        }
    }

    private int fitMargin() {
        int width = getView() != null ? getView().getWidth() : 0;
        return Math.round(width * FIT_MARGIN_FRACTION);
    }

    /**
     * The video fills the space left of the panel, minus the margin: as wide as possible, never under the panel.
     */
    private int fitZoom(int percents) {
        View view = getView();
        int width = view != null ? view.getWidth() : 0;
        int height = view != null ? view.getHeight() : 0;
        if (width <= 0 || height <= 0 || percents <= 0 || mVideoAspectRatio <= 0) {
            return percents;
        }
        float freeWidth = width * (1 - FIT_PANEL_FRACTION) - fitMargin();
        // Size of the video at zoom 100 (fit into the screen)
        float baseWidth = Math.min(width, height * mVideoAspectRatio);
        int zoom = (int) Math.floor(100 * freeWidth / baseWidth);
        return Math.max(10, Math.min(zoom, percents > 100 ? percents : 100));
    }

    private void scaleSubtitles(int gravity) {
        if ((gravity & Gravity.START) == Gravity.START) {
            scaleSubtitles(scaleSubsWidth(), scaleSubsPadding(), Gravity.START);
        } else if ((gravity & Gravity.END) == Gravity.END) {
            scaleSubtitles(scaleSubsWidth(), scaleSubsPadding(), Gravity.END);
        } else if ((gravity & Gravity.CENTER) == Gravity.CENTER) {
            scaleSubtitles(ViewGroup.LayoutParams.MATCH_PARENT, mSubtitlesPadding, Gravity.CENTER);
        }
    }

    private void scaleSubtitles(int width, int padding, int gravity) {
        ViewUtil.setWidth(mLeanbackSubtitles, width);
        ViewUtil.setPadding(mLeanbackSubtitles, padding);
        ViewUtil.setGravity(mLeanbackSubtitles, gravity);
    }

    private int scaleSubsWidth() {
        View parent = (View) mLeanbackSubtitles.getParent();
        return parent.getWidth() / 100 * calculateZoom();
    }

    private int scaleSubsPadding() {
        return mSubtitlesPadding / 100 * calculateZoom();
    }

    private int calculateZoom() {
        View parent = (View) mLeanbackSubtitles.getParent();
        int widthRatio = mVideoSurfaceRoot.getWidth() * 100 / parent.getWidth();
        return mVideoSurfaceRoot.getZoom() * widthRatio / 100;
    }

    private float calculateAspectRatio() {
        return (mAspectRatio == 0 ? mVideoAspectRatio : mAspectRatio) * mPixelRatio;
    }
}
