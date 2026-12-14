package com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * MOD: YouTube TV like player next to a side panel (comments, settings).<br/>
 * Paints the page color around the shrunk video and rounds its corners.
 * It sits right above the video surface, so subtitles and controls stay on top.
 */
public class VideoFrameMask extends View {
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();
    private final RectF mVideoRect = new RectF();
    private final float mRadius;
    private View mTarget;

    public VideoFrameMask(Context context) {
        super(context);
        mPaint.setColor(ContextCompat.getColor(context, R.color.yt_background));
        mPaint.setStyle(Paint.Style.FILL);
        mRadius = context.getResources().getDimension(R.dimen.player_fit_video_corner_radius);
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setTarget(View target) {
        mTarget = target;
        target.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> invalidate());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mTarget == null || mTarget.getWidth() == 0) {
            return;
        }
        mVideoRect.set(mTarget.getLeft(), mTarget.getTop(), mTarget.getRight(), mTarget.getBottom());
        mPath.reset();
        mPath.setFillType(Path.FillType.EVEN_ODD);
        mPath.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
        mPath.addRoundRect(mVideoRect, mRadius, mRadius, Path.Direction.CW);
        canvas.drawPath(mPath, mPaint);
    }
}
