package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

/**
 * MOD: YouTube TV (2025) player. The controls row takes the whole screen height so the video title
 * can sit at the top left of the screen while the controls stay at the bottom.<br/>
 * The parent is the rows list of the playback fragment. Its bottom padding is the alignment base line.
 */
public class FullScreenRowLayout extends LinearLayout {
    public FullScreenRowLayout(Context context) {
        super(context);
    }

    public FullScreenRowLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public FullScreenRowLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (getParent() instanceof View) {
            View parent = (View) getParent();
            int height = parent.getHeight() - parent.getPaddingBottom();
            if (height > 0) {
                heightMeasureSpec = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY);
            }
        }

        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }
}
