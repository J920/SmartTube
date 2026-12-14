package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.switcher;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.FocusFinder;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.List;

/**
 * MOD: a segmented switcher: one rounded container with an option per segment (icon and text, or text only)
 * and an arrow at the end that shows every option.<br/>
 * Left/Right move between the segments, OK picks the focused option.
 */
public class SegmentedSwitcherView extends LinearLayout {
    private final List<TextView> mOptionViews = new ArrayList<>();
    private final ImageView mArrowView;
    private Listener mListener;
    private int mSelectedIndex = -1;

    public interface Listener {
        void onOptionClicked(SegmentedSwitcherView view, int index);
        void onShowAllClicked(SegmentedSwitcherView view);
    }

    public static class Option {
        public final CharSequence title;
        @Nullable public final Drawable icon;

        public Option(CharSequence title, @Nullable Drawable icon) {
            this.title = title;
            this.icon = icon;
        }
    }

    public SegmentedSwitcherView(Context context) {
        this(context, null);
    }

    public SegmentedSwitcherView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackgroundResource(R.drawable.switcher_background);
        int padding = getResources().getDimensionPixelSize(R.dimen.switcher_padding);
        setPadding(padding, padding, padding, padding);
        setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);

        mArrowView = new ImageView(context);
        int size = getResources().getDimensionPixelSize(R.dimen.switcher_segment_height);
        LayoutParams lp = new LayoutParams(size, size);
        lp.setMarginStart(getResources().getDimensionPixelSize(R.dimen.switcher_segment_spacing));
        mArrowView.setLayoutParams(lp);
        mArrowView.setImageResource(R.drawable.switcher_arrow);
        mArrowView.setScaleType(ImageView.ScaleType.CENTER);
        mArrowView.setBackgroundResource(R.drawable.switcher_arrow_background);
        androidx.core.widget.ImageViewCompat.setImageTintList(mArrowView, ContextCompat.getColorStateList(context, R.color.switcher_segment_content));
        mArrowView.setContentDescription(context.getString(R.string.switcher_show_all));
        setupFocusable(mArrowView);
        mArrowView.setOnClickListener(v -> {
            if (mListener != null) {
                mListener.onShowAllClicked(this);
            }
        });
        addView(mArrowView);
    }

    /**
     * Left/Right move between the segments and to the neighbours in the same row.
     * They never fall through to the player (that would start seeking).
     */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int keyCode = event.getKeyCode();
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            View focused = findFocus();
            if (focused != null) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    int direction = keyCode == KeyEvent.KEYCODE_DPAD_LEFT ? FOCUS_LEFT : FOCUS_RIGHT;
                    ViewGroup scope = getParent() instanceof ViewGroup ? (ViewGroup) getParent() : this;
                    View next = FocusFinder.getInstance().findNextFocus(scope, focused, direction);
                    if (next != null) {
                        next.requestFocus(direction);
                    }
                }
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    /**
     * Replaces the options. Keeps the focus on the same segment index when possible.
     */
    public void setOptions(List<Option> options, int selectedIndex) {
        View focused = findFocus();
        int focusedIndex = focused != null ? mOptionViews.indexOf(focused) : -1;
        boolean arrowFocused = focused == mArrowView;

        if (!sameTitles(options)) {
            for (TextView view : mOptionViews) {
                removeView(view);
            }
            mOptionViews.clear();

            for (int i = 0; i < options.size(); i++) {
                TextView view = createOptionView(options.get(i));
                final int index = i;
                view.setOnClickListener(v -> {
                    if (mListener != null) {
                        mListener.onOptionClicked(this, index);
                    }
                });
                mOptionViews.add(view);
                addView(view, i);
            }

            if (focusedIndex >= 0 && !mOptionViews.isEmpty()) {
                mOptionViews.get(Math.min(focusedIndex, mOptionViews.size() - 1)).requestFocus();
            } else if (arrowFocused) {
                mArrowView.requestFocus();
            }
        }

        setSelectedIndex(selectedIndex);
    }

    public void setSelectedIndex(int index) {
        mSelectedIndex = index;
        for (int i = 0; i < mOptionViews.size(); i++) {
            mOptionViews.get(i).setActivated(i == index);
        }
    }

    public int getSelectedIndex() {
        return mSelectedIndex;
    }

    public int getOptionCount() {
        return mOptionViews.size();
    }

    private boolean sameTitles(List<Option> options) {
        if (options.size() != mOptionViews.size()) {
            return false;
        }
        for (int i = 0; i < options.size(); i++) {
            if (!String.valueOf(options.get(i).title).contentEquals(mOptionViews.get(i).getText())) {
                return false;
            }
        }
        return true;
    }

    private TextView createOptionView(Option option) {
        Context context = getContext();
        TextView view = new TextView(context);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, getResources().getDimensionPixelSize(R.dimen.switcher_segment_height));
        if (!mOptionViews.isEmpty()) {
            lp.setMarginStart(getResources().getDimensionPixelSize(R.dimen.switcher_segment_spacing));
        }
        view.setLayoutParams(lp);
        int paddingH = getResources().getDimensionPixelSize(R.dimen.switcher_segment_padding);
        view.setPadding(paddingH, 0, paddingH, 0);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setEllipsize(android.text.TextUtils.TruncateAt.END);
        view.setMaxWidth(getResources().getDimensionPixelSize(R.dimen.switcher_option_max_width));
        view.setText(option.title);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.switcher_text_size));
        ColorStateList content = ContextCompat.getColorStateList(context, R.color.switcher_segment_content);
        view.setTextColor(content);
        view.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        view.setBackgroundResource(R.drawable.switcher_segment_background);

        if (option.icon != null) {
            Drawable icon = DrawableCompat.wrap(option.icon.mutate());
            int size = getResources().getDimensionPixelSize(R.dimen.switcher_icon_size);
            icon.setBounds(0, 0, size, size);
            DrawableCompat.setTintList(icon, content);
            view.setCompoundDrawablesRelative(icon, null, null, null);
            view.setCompoundDrawablePadding(getResources().getDimensionPixelSize(R.dimen.switcher_icon_padding));
        }

        setupFocusable(view);
        return view;
    }

    private static void setupFocusable(View view) {
        view.setFocusable(true);
        view.setFocusableInTouchMode(true);
        view.setClickable(true);
        if (Build.VERSION.SDK_INT >= 26) {
            view.setDefaultFocusHighlightEnabled(false);
        }
    }
}
