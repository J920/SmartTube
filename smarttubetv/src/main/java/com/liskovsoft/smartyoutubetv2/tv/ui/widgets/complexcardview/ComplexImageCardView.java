package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.complexcardview;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.widget.ImageView.ScaleType;
import android.widget.TextView;
import androidx.leanback.widget.ImageCardView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

public class ComplexImageCardView extends ImageCardView {
    private ComplexImageView mComplexImageView;
    // MOD: looked up once, the focus handlers use them on every D-pad move
    private TextView mTitleView;
    private TextView mContentView;
    private Handler mHandler;
    private boolean mIsCardTextAutoScrollEnabled;
    private boolean mIsBadgeEnabled;
    private boolean mIsFlexibleTextHeight;

    public ComplexImageCardView(Context context) {
        super(context);

        init();
    }

    public ComplexImageCardView(Context context, AttributeSet attrs) {
        super(context, attrs);

        init();
    }

    public ComplexImageCardView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);

        init();
    }

    private void init() {
        mComplexImageView = findViewById(R.id.main_image_wrapper);
        mTitleView = findViewById(R.id.title_text);
        mContentView = findViewById(R.id.content_text);
        mHandler = new Handler(Looper.getMainLooper());
    }

    /**
     * MOD: cached title view (null when the card type has no title)
     */
    public TextView getTitleView() {
        return mTitleView;
    }

    /**
     * MOD: cached content view (null when the card type has no content)
     */
    public TextView getContentView() {
        return mContentView;
    }

    private void enableTitleAnimation(boolean enable) {
        enableTextAnimation(mTitleView, enable);
    }

    private void enableContentAnimation(boolean enable) {
        enableTextAnimation(mContentView, enable);
    }

    private void enableTextAnimation(TextView view, boolean enable) {
        if (view == null) {
            return;
        }

        if (enable) {
            Runnable enableMarquee = () -> ViewUtil.enableMarquee(view);

            mHandler.postDelayed(enableMarquee, 1_000);

            view.setTag(enableMarquee);
        } else {
            if (view.getTag() instanceof Runnable) {
                mHandler.removeCallbacks((Runnable) view.getTag());
                view.setTag(null);
            }

            ViewUtil.disableMarquee(view);
        }
    }

    /**
     * Sets the badge text.
     */
    public void setBadgeText(String text) {
        if (mIsBadgeEnabled) {
            mComplexImageView.setBadgeText(text);
        }
    }

    public void setBadgeColor(int color) {
        mComplexImageView.setBadgeColor(color);
    }

    /**
     * Sets the progress.
     */
    public void setProgress(int percent) {
        mComplexImageView.setProgress(percent);
    }

    @Override
    public void setSelected(boolean selected) {
        super.setSelected(selected);

        if (mIsCardTextAutoScrollEnabled) {
            enableTitleAnimation(selected);
            enableContentAnimation(selected);
        }

        enableVideoPreview(selected);
    }

    @Override
    public boolean performClick() {
        mComplexImageView.stopPlayback(true);

        return super.performClick();
    }

    @Override
    public boolean performLongClick() {
        mComplexImageView.stopPlayback(true);

        return super.performLongClick();
    }

    private void enableVideoPreview(boolean selected) {
        if (selected) {
            mComplexImageView.startPlayback();
        } else {
            mComplexImageView.stopPlayback();
        }
    }

    /**
     * MOD: YouTube TV like rounded thumbnail
     */
    public void setThumbnailCornerRadius(float radiusPx) {
        mComplexImageView.setCornerRadius(radiusPx);
    }

    /**
     * MOD: YouTube TV like focus ring over the thumbnail
     */
    public void setFocusRingVisible(boolean visible) {
        mComplexImageView.setFocusRingVisible(visible);
    }

    public void setPreview(Video video) {
        mComplexImageView.setPreview(video);
    }

    public void setMute(boolean muted) {
        mComplexImageView.setMute(muted);
    }

    public void setTitleLinesNum(int lines) {
        TextView titleView = mTitleView;

        if (titleView == null || lines <= 0) {
            return;
        }

        titleView.setMaxLines(lines);
        if (!mIsFlexibleTextHeight) {
            titleView.setLines(lines);
        }
    }

    /**
     * MOD: YouTube TV like card: the details follow the title right away instead of leaving the space
     * of the unused title lines. Call before {@link #setTitleLinesNum} and {@link #setContentLinesNum}.
     */
    public void setFlexibleTextHeight(boolean flexible) {
        mIsFlexibleTextHeight = flexible;
    }

    public void setContentLinesNum(int lines) {
        TextView contentView = mContentView;

        if (contentView == null || lines <= 0) {
            return;
        }

        contentView.setMaxLines(lines);
        if (!mIsFlexibleTextHeight) {
            contentView.setLines(lines);
        }
    }

    public void enableBadge(boolean enabled) {
        mIsBadgeEnabled = enabled;
    }

    public void enableTextAutoScroll(boolean enabled) {
        mIsCardTextAutoScrollEnabled = enabled;
    }

    public void setTextScrollSpeed(float speed) {
        ViewUtil.setTextScrollSpeed(mTitleView, speed);
        ViewUtil.setTextScrollSpeed(mContentView, speed);
    }

    public void enableTitle(boolean enabled) {
        ViewUtil.enableView(mTitleView, enabled);
    }

    public void enableContent(boolean enabled) {
        ViewUtil.enableView(mContentView, enabled);
    }

    /**
     * Enables or disables adjustment of view bounds on the main image.
     */
    @Override
    public void setMainImageAdjustViewBounds(boolean adjustViewBounds) {
        super.setMainImageAdjustViewBounds(adjustViewBounds);
        mComplexImageView.setMainImageAdjustViewBounds(adjustViewBounds);
    }

    /**
     * Sets the ScaleType of the main image.
     */
    @Override
    public void setMainImageScaleType(ScaleType scaleType) {
        super.setMainImageScaleType(scaleType);
        mComplexImageView.setMainImageScaleType(scaleType);
    }

    /**
     * Sets the layout dimensions of the ImageView.
     */
    @Override
    public void setMainImageDimensions(int width, int height) {
        super.setMainImageDimensions(width, height);
        mComplexImageView.setMainImageDimensions(width, height);
    }
}
