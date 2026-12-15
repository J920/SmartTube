package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other;

import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.preference.DialogPreference;
import com.bumptech.glide.Glide;
import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup;
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.CommentsReceiver;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.CommentsReceiver.Backup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.CommentsReceiver.Callback;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.AppDialogFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.preference.LeanbackPreferenceDialogFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat.ChatItemMessage;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat.CommentCard;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.chat.CommentViewHolder;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;
import com.stfalcon.chatkit.commons.ImageLoader;
import com.stfalcon.chatkit.commons.models.IMessage;
import com.stfalcon.chatkit.messages.MessageHolders;
import com.stfalcon.chatkit.messages.MessagesList;
import com.stfalcon.chatkit.messages.MessagesListAdapter;

import java.util.List;

public class CommentsPreferenceDialogFragment extends LeanbackPreferenceDialogFragment {
    private static final String SENDER_ID = CommentsPreferenceDialogFragment.class.getSimpleName();
    // MOD: YouTube TV like comments: the focused card stays at this fraction of the list height from the top
    private static final float CARD_FOCUS_OFFSET_FRACTION = 0.25f;
    private boolean mIsTransparent;
    // MOD: YouTube TV like comment cards (YouTube TV color scheme)
    private boolean mIsCardStyle;
    private CommentsReceiver mCommentsReceiver;
    private CharSequence mDialogTitle;
    private CommentGroup mCurrentGroup;
    private List<ChatItemMessage> mBackupMessages;
    private ChatItemMessage mFocusedMessage;

    private static class CommentsBackup implements Backup {
        public CommentsBackup(List<ChatItemMessage> backupMessages, ChatItemMessage focusedMessage, CommentGroup currentGroup) {
            this.backupMessages = backupMessages;
            this.focusedMessage = focusedMessage;
            this.currentGroup = currentGroup;
        }

        public final List<ChatItemMessage> backupMessages;
        public final ChatItemMessage focusedMessage;
        public final CommentGroup currentGroup;
    }

    public static CommentsPreferenceDialogFragment newInstance(CommentsReceiver commentsReceiver, String key) {
        final Bundle args = new Bundle(1);
        args.putString(ARG_KEY, key);

        final CommentsPreferenceDialogFragment
                fragment = new CommentsPreferenceDialogFragment();
        fragment.setArguments(args);
        fragment.mCommentsReceiver = commentsReceiver;

        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (savedInstanceState == null) {
            final DialogPreference preference = getPreference();
            mDialogTitle = preference.getDialogTitle();
        }
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        mIsCardStyle = ViewUtil.isCardFocusRingEnabled(getActivity());

        final View view = inflater.inflate(mIsCardStyle ? R.layout.comments_panel_fragment : R.layout.chat_preference_fragment, container,
                false);

        final CharSequence title = mIsCardStyle ? getCardTitle() : mDialogTitle;
        if (!TextUtils.isEmpty(title)) {
            final TextView titleView = (TextView) view.findViewById(R.id.decor_title);
            titleView.setText(title);
        }

        if (mCommentsReceiver == null) {
            return view;
        }

        ImageLoader imageLoader = (imageView, url, payload) ->
                Glide.with(view.getContext())
                    .load(url)
                    .apply(ViewUtil.glideOptions())
                    .circleCrop() // resize image
                    .into(imageView);
        MessagesList messagesList = (MessagesList) view.findViewById(R.id.messagesList);
        MessagesListAdapter<ChatItemMessage> adapter = mIsCardStyle ?
                new MessagesListAdapter<ChatItemMessage>(SENDER_ID,
                        new MessageHolders().setIncomingTextConfig(CommentViewHolder.class, R.layout.comment_item), imageLoader) :
                new MessagesListAdapter<ChatItemMessage>(SENDER_ID, imageLoader);
        adapter.setLoadMoreListener((page, totalItemsCount) -> mCommentsReceiver.onLoadMore(mCurrentGroup));
        adapter.setOnMessageViewClickListener((v, message) -> mCommentsReceiver.onCommentClicked(message.getCommentItem()));
        adapter.setOnMessageViewLongClickListener((v, message) -> mCommentsReceiver.onCommentLongClicked(message.getCommentItem()));
        adapter.setOnMessageViewFocusListener((view1, message) -> mFocusedMessage = message);
        messagesList.setAdapter(adapter);
        if (mIsCardStyle) {
            setupCardList(messagesList);
            bindParentComment(view, imageLoader);
        }
        messagesList.requestFocus(); // hold focus even when there's no messages
        adapter.enableStackFromEnd(true);
        adapter.setLoadingMessage(mCommentsReceiver.getLoadingMessage());

        mCommentsReceiver.setCallback(new Callback() {
            @Override
            public void onCommentGroup(CommentGroup commentGroup) {
                if (commentGroup == null || commentGroup.getComments() == null) {
                    adapter.setLoadingMessage(mCommentsReceiver.getErrorMessage());
                    return;
                }

                for (CommentItem commentItem : commentGroup.getComments()) {
                    // Long comments are split (RecyclerView crash fix, see item_incoming_text_message.xml)
                    for (ChatItemMessage message : ChatItemMessage.fromSplit(view.getContext(), commentItem, mIsCardStyle)) {
                        appendMessage(adapter, message);
                    }
                }
                if (adapter.getMessagesCount() == 0) { // No comments under the video
                    adapter.setLoadingMessage(mCommentsReceiver.getErrorMessage());
                }
                if (mCurrentGroup == null || mCurrentGroup.getNextCommentsKey() == null) {
                    adapter.scrollToTop();
                }
                mCurrentGroup = commentGroup;

                // Fix small replies list that can be continued (Show more replies link).
                // On the such list 'onLoadMore' isn't called.
                if (adapter.getItemCount() <= 10 && mCurrentGroup.getNextCommentsKey() != null) {
                    mCommentsReceiver.onLoadMore(mCurrentGroup);
                }
            }

            @Override
            public void onBackup(Backup backup) {
                mBackupMessages = ((CommentsBackup) backup).backupMessages;
                mFocusedMessage = ((CommentsBackup) backup).focusedMessage;
                mCurrentGroup = ((CommentsBackup) backup).currentGroup;
                adapter.addToEnd(mBackupMessages, false);
                adapter.setFocusedMessage(mFocusedMessage);
                if (adapter.getMessagesCount() == 0) { // No comments under the video
                    adapter.setLoadingMessage(mCommentsReceiver.getErrorMessage());
                }
                adapter.scrollToPosition(adapter.getMessagePosition(mFocusedMessage));
            }

            @Override
            public void onSync(CommentItem commentItem) {
                syncMessage(adapter, mIsCardStyle ? ChatItemMessage.fromCard(commentItem) : ChatItemMessage.from(view.getContext(), commentItem));
            }
        });

        if (mBackupMessages == null) {
            mCommentsReceiver.onStart();
        } else {
            adapter.addToEnd(mBackupMessages, false);
            adapter.setFocusedMessage(mFocusedMessage);
        }

        if (mIsTransparent) {
            // Enable transparent shadow outline on parent (R.id.settings_preference_fragment_container)
            ViewUtil.enableTransparentDialog(getActivity(), getParentFragment().getView());
            // Enable transparency on child fragment itself (isn't attached to parent yet)
            ViewUtil.enableTransparentDialog(getActivity(), view);
        }

        if (PlayerTweaksData.instance(getActivity()).isCommentsPlacedLeft()) {
            ViewUtil.enableLeftDialog(getActivity(), container);
        }

        return view;
    }

    /**
     * MOD: YouTube TV like comments: the header says 'Comments' or 'Replies' instead of the video title
     */
    private CharSequence getCardTitle() {
        return getString(mCommentsReceiver != null && mCommentsReceiver.getParentComment() != null ? R.string.replies : R.string.comments);
    }

    /**
     * MOD: YouTube TV like comments: rows appear without the item fade, inserts don't relayout the whole panel,
     * and the focused card stays near the top
     */
    private static void setupCardList(MessagesList messagesList) {
        messagesList.setItemAnimator(null);
        messagesList.setHasFixedSize(true);
        messagesList.setFocusOffsetFraction(CARD_FOCUS_OFFSET_FRACTION);
    }

    /**
     * MOD: YouTube TV like replies: the opened comment is drawn plain (not a focusable card) above its replies
     */
    private void bindParentComment(View rootView, ImageLoader imageLoader) {
        CommentItem parent = mCommentsReceiver.getParentComment();

        if (parent == null) {
            return;
        }

        View parentView = rootView.findViewById(R.id.comments_parent);
        parentView.setVisibility(View.VISIBLE);
        parentView.setFocusable(false);
        parentView.setClickable(false);
        if (!mIsTransparent) {
            // Over the video (transparent dialog) it keeps the card color to stay readable
            parentView.setBackground(null);
        }

        CommentCard card = new CommentCard(parentView);
        card.setBodyMaxLines(getResources().getInteger(R.integer.comment_parent_max_lines));
        card.bind(parent, true, true, imageLoader);
    }

    private void appendMessage(MessagesListAdapter<ChatItemMessage> adapter, ChatItemMessage message) {
        adapter.addToStart(message, false);

        if (mFocusedMessage == null && IMessage.checkMessage(message)) {
            mFocusedMessage = message;
            adapter.setFocusedMessage(message);
        }
    }

    private void syncMessage(MessagesListAdapter<ChatItemMessage> adapter, ChatItemMessage message) {
        adapter.update(message);

        if ((mFocusedMessage == null || Helpers.equals(mFocusedMessage.getId(), message.getId())) && IMessage.checkMessage(message)) {
            mFocusedMessage = message;
            adapter.setFocusedMessage(message);
        }
    }

    public void enableTransparent(boolean enable) {
        mIsTransparent = enable;
    }

    /**
     * MOD: replies replace the panel instantly. FadeAndShortSlide on two full text panels is slow on weak GPUs.<br/>
     * Call before the fragment is added (the transaction reads the transitions).
     */
    public void disableTransitions() {
        if (Build.VERSION.SDK_INT >= 21) {
            setEnterTransition(null);
            setExitTransition(null);
            setReenterTransition(null);
            setReturnTransition(null);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        enableThrottleKeyDown(true);
    }

    @Override
    public void onPause() {
        super.onPause();
        enableThrottleKeyDown(false);
    }

    /**
     * MOD: the key throttle (RecyclerView lose focus fix) is on only while the comments are shown
     */
    private void enableThrottleKeyDown(boolean enable) {
        if (getParentFragment() instanceof AppDialogFragment) {
            ((AppDialogFragment) getParentFragment()).enableThrottleKeyDown(enable);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        backupMessages();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mCommentsReceiver != null && mFocusedMessage != null) {
            mCommentsReceiver.onFinish(new CommentsBackup(mBackupMessages, mFocusedMessage, mCurrentGroup));
        }
    }

    private void backupMessages() {
        MessagesList messagesList = getView().findViewById(R.id.messagesList);

        MessagesListAdapter<ChatItemMessage> adapter = (MessagesListAdapter<ChatItemMessage>) messagesList.getAdapter();

        mBackupMessages = adapter != null ? adapter.getMessages() : null;
    }
}
