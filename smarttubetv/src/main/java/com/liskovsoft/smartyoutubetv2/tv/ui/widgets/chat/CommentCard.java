package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils.TruncateAt;
import android.text.style.MetricAffectingSpan;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.stfalcon.chatkit.commons.ImageLoader;

/**
 * MOD: YouTube TV like comment card (layout/comment_item.xml): '@handle • date', the text, then the likes and the replies.<br/>
 * All colors are state lists of the card, so moving the focus changes only the drawable state (no allocations, no animation).
 */
public class CommentCard {
    private static final String DATE_DELIM = " " + Video.TERTIARY_TEXT_DELIM + " ";
    private final View mHeader;
    private final ImageView mAvatar;
    private final TextView mAuthor;
    private final TextView mBody;
    private final View mFooter;
    private final ImageView mLikeIcon;
    private final TextView mLikeCount;
    private final ImageView mReplyIcon;
    private final TextView mReplyCount;
    private final HandleSpan mHandleSpan;
    private int mLikeIconResId = R.drawable.comment_ic_like;

    public CommentCard(View root) {
        mHeader = root.findViewById(R.id.comment_header);
        mAvatar = root.findViewById(R.id.comment_avatar);
        mAuthor = root.findViewById(R.id.comment_author);
        mBody = root.findViewById(R.id.comment_body);
        mFooter = root.findViewById(R.id.comment_footer);
        mLikeIcon = root.findViewById(R.id.comment_like_icon);
        mLikeCount = root.findViewById(R.id.comment_like_count);
        mReplyIcon = root.findViewById(R.id.comment_reply_icon);
        mReplyCount = root.findViewById(R.id.comment_reply_count);

        ColorStateList secondary = ContextCompat.getColorStateList(root.getContext(), R.color.comment_secondary_content);
        ImageViewCompat.setImageTintList(mLikeIcon, secondary);
        ImageViewCompat.setImageTintList(mReplyIcon, secondary);
        mHandleSpan = new HandleSpan(ContextCompat.getColorStateList(root.getContext(), R.color.dialog_item_primary_text));
    }

    public void bind(ChatItemMessage message, @Nullable ImageLoader imageLoader) {
        bind(message.getCommentItem(), message.isFirstPart(), message.isLastPart(), imageLoader);
    }

    public void bind(CommentItem comment, boolean showHeader, boolean showFooter, @Nullable ImageLoader imageLoader) {
        mHeader.setVisibility(showHeader ? View.VISIBLE : View.GONE);
        if (showHeader) {
            mAuthor.setText(createAuthorText(comment));
            if (imageLoader != null) {
                imageLoader.loadImage(mAvatar, comment.getAuthorPhoto(), null);
            }
        }

        // An empty comment doesn't leave a blank line in the card
        setTextOrHide(mBody, comment.getMessage());

        mFooter.setVisibility(showFooter ? View.VISIBLE : View.GONE);
        if (showFooter) {
            setLikeIcon(comment.isLiked() ? R.drawable.comment_ic_liked : R.drawable.comment_ic_like);
            setTextOrHide(mLikeCount, comment.getLikeCount());
            setTextOrHide(mReplyCount, comment.getReplyCount());
            mReplyIcon.setVisibility(mReplyCount.getVisibility());
        }
    }

    /**
     * The comment above its replies keeps only a few lines
     */
    public void setBodyMaxLines(int maxLines) {
        mBody.setMaxLines(maxLines);
        mBody.setEllipsize(TruncateAt.END);
    }

    private CharSequence createAuthorText(CommentItem comment) {
        String author = comment.getAuthorName();
        String date = comment.getPublishedDate();

        if (author == null) {
            return date;
        }

        SpannableStringBuilder text = new SpannableStringBuilder(author);
        text.setSpan(mHandleSpan, 0, author.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        if (date != null) {
            text.append(DATE_DELIM).append(date);
        }

        return text;
    }

    private void setLikeIcon(int resId) {
        if (mLikeIconResId != resId) {
            mLikeIconResId = resId;
            mLikeIcon.setImageResource(resId);
        }
    }

    private static void setTextOrHide(TextView view, @Nullable String text) {
        view.setText(text);
        view.setVisibility(text != null ? View.VISIBLE : View.GONE);
    }

    /**
     * The '@handle' part of the header: medium weight, white (dark on the focused card).<br/>
     * The typeface is created once, the color follows the state of the TextView on each draw.
     */
    private static final class HandleSpan extends MetricAffectingSpan {
        private final Typeface mTypeface = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        private final ColorStateList mColor;

        private HandleSpan(ColorStateList color) {
            mColor = color;
        }

        @Override
        public void updateMeasureState(TextPaint textPaint) {
            textPaint.setTypeface(mTypeface);
        }

        @Override
        public void updateDrawState(TextPaint textPaint) {
            textPaint.setTypeface(mTypeface);
            textPaint.setColor(mColor.getColorForState(textPaint.drawableState, mColor.getDefaultColor()));
        }
    }
}
