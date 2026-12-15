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
    // MOD: one small top-left corner wedge, built once and mirrored to the other corners.
    // A full screen even-odd path was rasterized into a full screen mask texture on every redraw.
    private final Path mCorner = new Path();
    private final RectF mVideoRect = new RectF();
    private View mTarget;

    public VideoFrameMask(Context context) {
        super(context);
        mPaint.setColor(ContextCompat.getColor(context, R.color.yt_background));
        mPaint.setStyle(Paint.Style.FILL);
        buildCorner(context.getResources().getDimension(R.dimen.player_fit_video_corner_radius));
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setTarget(View target) {
        mTarget = target;
        target.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> invalidate());
    }

    /**
     * The area outside of a quarter circle of the given radius, in the top-left corner at (0, 0).
     */
    private void buildCorner(float radius) {
        mCorner.moveTo(0, 0);
        mCorner.lineTo(radius, 0);
        mCorner.arcTo(new RectF(0, 0, radius * 2, radius * 2), 270, -90);
        mCorner.close();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mTarget == null || mTarget.getWidth() == 0) {
            return;
        }
        mVideoRect.set(mTarget.getLeft(), mTarget.getTop(), mTarget.getRight(), mTarget.getBottom());
        float width = getWidth();
        float height = getHeight();
        float left = mVideoRect.left;
        float top = mVideoRect.top;
        float right = mVideoRect.right;
        float bottom = mVideoRect.bottom;

        // The page color around the video: four plain rects
        canvas.drawRect(0, 0, width, top, mPaint);
        canvas.drawRect(0, bottom, width, height, mPaint);
        canvas.drawRect(0, top, left, bottom, mPaint);
        canvas.drawRect(right, top, width, bottom, mPaint);

        // Rounded corners: the same cached path, mirrored
        drawCorner(canvas, left, top, 1, 1);
        drawCorner(canvas, right, top, -1, 1);
        drawCorner(canvas, left, bottom, 1, -1);
        drawCorner(canvas, right, bottom, -1, -1);
    }

    private void drawCorner(Canvas canvas, float x, float y, float scaleX, float scaleY) {
        int count = canvas.save();
        canvas.translate(x, y);
        canvas.scale(scaleX, scaleY);
        canvas.drawPath(mCorner, mPaint);
        canvas.restoreToCount(count);
    }
}
