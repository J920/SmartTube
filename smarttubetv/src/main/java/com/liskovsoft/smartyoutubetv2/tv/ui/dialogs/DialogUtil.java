package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs;

import android.content.Context;
import android.view.View;
import androidx.leanback.widget.VerticalGridView;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * MOD: helpers shared by the dialog fragments
 */
public final class DialogUtil {
    private DialogUtil() {
    }

    /**
     * {@link ViewUtil#enableTransparentDialog} for dialogs with a list of rows.<br/>
     * MOD: the YouTube TV rows keep their own background (transparent, a light pill when focused).
     * The semi grey focused background of the transparent rows made their dark focused text unreadable,
     * and it was inflated again each time a row was laid out.
     */
    public static void enableTransparentDialog(Context context, View rootView) {
        ViewUtil.enableTransparentDialog(context, rootView);

        if (rootView != null && ViewUtil.isCardFocusRingEnabled(context)) {
            View itemsContainer = rootView.findViewById(R.id.list);
            if (itemsContainer instanceof VerticalGridView) {
                ((VerticalGridView) itemsContainer).setOnChildLaidOutListener(null);
            }
        }
    }
}
