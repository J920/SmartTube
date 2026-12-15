package com.stfalcon.chatkit.commons.widgets;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.LinearLayout;

/**
 * MOD: LinearLayout version of {@link FocusFixRelativeLayout} (YouTube TV like comment cards).<br/>
 * https://stackoverflow.com/questions/34277425/recyclerview-items-lose-focus
 */
public class FocusFixLinearLayout extends LinearLayout {
    public FocusFixLinearLayout(Context context) {
        super(context);
    }

    public FocusFixLinearLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public FocusFixLinearLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    public void clearFocus() {
        if (getParent() != null) {
            super.clearFocus();
        }
    }
}
