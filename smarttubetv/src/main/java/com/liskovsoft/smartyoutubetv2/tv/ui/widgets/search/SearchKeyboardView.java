package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.search;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.widget.ImageViewCompat;
import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * MOD: YouTube TV like on-screen keyboard for the search screen.<br/>
 * Letters in rows of seven, a side column (delete, symbols, language) and Space / Clear / Search below.
 * It types into the search field, so the usual suggestions follow the query.
 */
public class SearchKeyboardView extends LinearLayout {
    private static final String[] LATIN = {
            "A", "B", "C", "D", "E", "F", "G",
            "H", "I", "J", "K", "L", "M", "N",
            "O", "P", "Q", "R", "S", "T", "U",
            "V", "W", "X", "Y", "Z", "-", "'"
    };
    private static final String[] SYMBOLS = {
            "1", "2", "3", "4", "5", "6", "7",
            "8", "9", "0", "&", "#", "@", "%",
            ".", ",", "?", "!", ":", "+", "_",
            "(", ")", "/", "\"", "*", "=", "$"
    };
    private static final String[] ARABIC = {
            "ا", "ب", "ت", "ث", "ج", "ح", "خ",
            "د", "ذ", "ر", "ز", "س", "ش", "ص",
            "ض", "ط", "ظ", "ع", "غ", "ف", "ق",
            "ك", "ل", "م", "ن", "ه", "و", "ي",
            "ء", "ة", "ى", "أ", "إ", "آ", "ئ"
    };
    private static final int COLUMNS = 7;

    public interface OnSubmitListener {
        void onSubmit();
    }

    private EditText mTarget;
    private OnSubmitListener mOnSubmitListener;
    private LinearLayout mKeys;
    private String[] mLetters = LATIN;
    private String[] mLanguageLetters = LATIN;
    private TextView mSymbolsKey;
    private TextView mLanguageKey;
    // MOD: the key that had focus last, restored when the keyboard gets focus back (BACK, empty lists, start)
    private View mLastFocused;
    // MOD: shared by all keys instead of a lookup per key
    private Typeface mKeyTypeface;
    private ColorStateList mKeyContentColor;

    public SearchKeyboardView(Context context) {
        super(context);
        init();
    }

    public SearchKeyboardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        mKeyTypeface = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        mKeyContentColor = ContextCompat.getColorStateList(getContext(), R.color.player_button_content);
        setOrientation(VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);

        LinearLayout top = new LinearLayout(getContext());
        top.setOrientation(HORIZONTAL);
        top.setClipChildren(false);

        mKeys = new LinearLayout(getContext());
        mKeys.setOrientation(VERTICAL);
        mKeys.setClipChildren(false);
        top.addView(mKeys);

        LinearLayout side = new LinearLayout(getContext());
        side.setOrientation(VERTICAL);
        side.setClipChildren(false);
        side.setPaddingRelative(dimen(R.dimen.search_keyboard_side_gap), 0, 0, 0);
        side.addView(createIconKey(R.drawable.search_key_backspace, v -> deleteLast()));
        mSymbolsKey = createTextKey("&123", false, v -> toggleSymbols());
        side.addView(mSymbolsKey);
        mLanguageKey = createTextKey("ع", false, v -> toggleLanguage());
        side.addView(mLanguageKey);
        top.addView(side);

        addView(top);

        LinearLayout actions = new LinearLayout(getContext());
        actions.setOrientation(HORIZONTAL);
        actions.setClipChildren(false);
        actions.setPaddingRelative(0, dimen(R.dimen.search_keyboard_actions_gap), 0, 0);
        actions.addView(createActionKey(R.string.search_keyboard_space, v -> type(" ")));
        actions.addView(createActionKey(R.string.search_keyboard_clear, v -> clear()));
        actions.addView(createActionKey(R.string.lb_search_bar_hint, v -> submit()));
        addView(actions);

        showLetters(LATIN);
    }

    public void setTarget(EditText target, OnSubmitListener listener) {
        mTarget = target;
        mOnSubmitListener = listener;
    }

    @Override
    public void requestChildFocus(View child, View focused) {
        super.requestChildFocus(child, focused);
        mLastFocused = focused;
    }

    @Override
    protected boolean onRequestFocusInDescendants(int direction, Rect previouslyFocusedRect) {
        // Letter keys are rebuilt when switching symbols or language, so the old one may be gone
        if (mLastFocused != null && ViewCompat.isAttachedToWindow(mLastFocused) && mLastFocused.isShown()
                && mLastFocused.requestFocus()) {
            return true;
        }
        return super.onRequestFocusInDescendants(direction, previouslyFocusedRect);
    }

    private void showLetters(String[] letters) {
        mLetters = letters;
        mKeys.removeAllViews();
        // MOD: the grid follows its script (Arabic right to left, Latin and digits left to right) in any UI direction.
        // The side column keeps the UI direction, so it always faces the suggestions.
        ViewCompat.setLayoutDirection(mKeys, letters == ARABIC ? ViewCompat.LAYOUT_DIRECTION_RTL : ViewCompat.LAYOUT_DIRECTION_LTR);
        LinearLayout row = null;
        for (int i = 0; i < letters.length; i++) {
            if (i % COLUMNS == 0) {
                row = new LinearLayout(getContext());
                row.setOrientation(HORIZONTAL);
                row.setClipChildren(false);
                mKeys.addView(row);
            }
            String letter = letters[i];
            row.addView(createTextKey(letter, true, v -> type(letter)));
        }
    }

    private void toggleSymbols() {
        boolean showSymbols = mLetters != SYMBOLS;
        showLetters(showSymbols ? SYMBOLS : mLanguageLetters);
        mSymbolsKey.setText(showSymbols ? (mLanguageLetters == ARABIC ? "أبج" : "ABC") : "&123");
    }

    private void toggleLanguage() {
        mLanguageLetters = mLanguageLetters == LATIN ? ARABIC : LATIN;
        mLanguageKey.setText(mLanguageLetters == LATIN ? "ع" : "A");
        mSymbolsKey.setText("&123");
        showLetters(mLanguageLetters);
    }

    private void type(String text) {
        if (mTarget == null) {
            return;
        }
        Editable editable = mTarget.getText();
        // Lower case like the YouTube keyboard output
        editable.append(text.toLowerCase());
        mTarget.setSelection(editable.length());
    }

    private void deleteLast() {
        if (mTarget == null) {
            return;
        }
        Editable editable = mTarget.getText();
        if (editable.length() > 0) {
            editable.delete(editable.length() - 1, editable.length());
            mTarget.setSelection(editable.length());
        }
    }

    private void clear() {
        if (mTarget != null) {
            mTarget.setText("");
        }
    }

    private void submit() {
        if (mOnSubmitListener != null) {
            mOnSubmitListener.onSubmit();
        }
    }

    private TextView createTextKey(String text, boolean square, OnClickListener listener) {
        TextView key = new TextView(getContext());
        key.setText(text);
        key.setGravity(Gravity.CENTER);
        key.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(square ?
                R.dimen.search_keyboard_letter_text_size : R.dimen.search_keyboard_side_text_size));
        key.setTypeface(mKeyTypeface);
        key.setTextColor(mKeyContentColor);
        setupKey(key, R.drawable.search_key_background, listener);
        int size = dimen(R.dimen.search_keyboard_key_size);
        LayoutParams lp = new LayoutParams(square ? size : dimen(R.dimen.search_keyboard_side_key_width), size);
        key.setLayoutParams(lp);
        return key;
    }

    private View createIconKey(int iconResId, OnClickListener listener) {
        ImageView key = new ImageView(getContext());
        Drawable icon = ContextCompat.getDrawable(getContext(), iconResId);
        key.setImageDrawable(icon);
        key.setScaleType(ImageView.ScaleType.CENTER);
        ImageViewCompat.setImageTintList(key, mKeyContentColor);
        setupKey(key, R.drawable.search_key_background, listener);
        key.setLayoutParams(new LayoutParams(dimen(R.dimen.search_keyboard_side_key_width), dimen(R.dimen.search_keyboard_key_size)));
        return key;
    }

    private TextView createActionKey(int textResId, OnClickListener listener) {
        TextView key = new TextView(getContext());
        key.setText(getResources().getString(textResId).toUpperCase());
        key.setGravity(Gravity.CENTER);
        key.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.search_keyboard_action_text_size));
        key.setTypeface(mKeyTypeface);
        key.setTextColor(mKeyContentColor);
        setupKey(key, R.drawable.search_action_key_background, listener);
        int padding = dimen(R.dimen.search_keyboard_action_padding);
        key.setPaddingRelative(padding, 0, padding, 0);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, dimen(R.dimen.search_keyboard_action_height));
        lp.setMarginEnd(dimen(R.dimen.search_keyboard_actions_spacing));
        key.setLayoutParams(lp);
        return key;
    }

    private void setupKey(View key, int backgroundResId, OnClickListener listener) {
        key.setFocusable(true);
        key.setFocusableInTouchMode(false);
        key.setClickable(true);
        key.setBackgroundResource(backgroundResId);
        key.setOnClickListener(listener);
    }

    private int dimen(int resId) {
        return getResources().getDimensionPixelSize(resId);
    }
}
