package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat;

import android.view.View;
import com.stfalcon.chatkit.messages.MessageHolders;

/**
 * MOD: YouTube TV like comment card in the comments list (layout/comment_item.xml).<br/>
 * Not a DefaultMessageViewHolder, so the chat bubble style of the list doesn't apply to it.
 */
public class CommentViewHolder extends MessageHolders.BaseMessageViewHolder<ChatItemMessage> {
    private final CommentCard mCard;

    public CommentViewHolder(View itemView, Object payload) {
        super(itemView, payload);
        mCard = new CommentCard(itemView);
    }

    @Override
    public void onBind(ChatItemMessage message) {
        mCard.bind(message, imageLoader);
    }
}
