package com.liskovsoft.smartyoutubetv2.tv.util;

import android.content.Context;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.os.Build.VERSION;
import android.text.Layout;
import android.text.TextUtils.TruncateAt;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.FocusHighlight;
import androidx.leanback.widget.ListRow;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.RowPresenter;
import androidx.leanback.widget.VerticalGridPresenter;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestOptions;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.marqueetextview.MarqueeTextView;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.marqueetextviewcompat.MarqueeTextViewCompat;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.speedmarquee.SpeedMarquee;

public class ViewUtil {
    /**
     * Focused card zoom factor
     */
    // MOD: subtle YouTube TV like focus growth (the focus ring does the rest). Origin: ZOOM_FACTOR_SMALL
    public static final int FOCUS_ZOOM_FACTOR = FocusHighlight.ZOOM_FACTOR_XSMALL;
    //public static final int FOCUS_ZOOM_FACTOR = FocusHighlight.ZOOM_FACTOR_NONE;
    /**
     * Dim focused card?
     */
    public static final boolean FOCUS_DIMMER_ENABLED = false;
    /**
     * Dim other rows in {@link RowPresenter}
     */
    public static final boolean ROW_SELECT_EFFECT_ENABLED = false;
    /**
     * Scroll continue threshold
     */
    public static final int GRID_SCROLL_CONTINUE_NUM = 10;
    public static final int ROW_SCROLL_CONTINUE_NUM = 4;
    /**
     * MOD: static avatars (channels, comments, chat): round, with Glide's caches.
     * No disk cache on old Android, same as the card thumbnails (it crashes there).
     */
    private static final RequestOptions AVATAR_OPTIONS = RequestOptions.circleCropTransform()
            .diskCacheStrategy(VERSION.SDK_INT > 21 ? DiskCacheStrategy.AUTOMATIC : DiskCacheStrategy.NONE);

    /**
     * Checks whether text is truncated (e.g. has ... at the end)
     */
    public static boolean isTruncated(TextView textView) {
        Layout layout = textView.getLayout();
        if (layout != null) {
            int lines = layout.getLineCount();
            if (lines > 0) {
                int ellipsisCount = layout.getEllipsisCount(lines - 1);
                if (ellipsisCount > 0) {
                    return true;
                }
            }
        }

        return false;
    }

    public static void disableMarquee(TextView... textViews) {
        if (VERSION.SDK_INT <= 19 || textViews == null) { // Android 4: Broken grid layout fix
            return;
        }

        for (TextView textView : textViews) {
            textView.setEllipsize(TruncateAt.END);
            // Line below cause broken grid layout on Android 4 and older
            textView.setHorizontallyScrolling(false);

            applyMarqueeRtlParams(textView, false);
        }
    }

    /**
     * <a href="https://stackoverflow.com/questions/3332924/textview-marquee-not-working">More info</a>
     */
    public static void enableMarquee(TextView... textViews) {
        if (VERSION.SDK_INT <= 19 || textViews == null) { // Android 4: Broken grid layout fix
            return;
        }

        for (TextView textView : textViews) {
            if (ViewUtil.isTruncated(textView)) { // multiline scroll fix
                textView.setEllipsize(TruncateAt.MARQUEE);
                textView.setMarqueeRepeatLimit(-1);
                textView.setHorizontallyScrolling(true);

                // App dialog title fix.
                //textView.setSelected(true);

                applyMarqueeRtlParams(textView, true);
            }
        }
    }

    public static void applyMarqueeRtlParams(TextView textView, boolean scroll) {
        if (!Helpers.isTextRTL(textView.getText())) {
            // TextView may be reused from rtl context. Do reset.
            // NOTE: don't enable commented options because Setting item's text won't be centered.
            //textView.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            textView.setTextDirection(View.TEXT_DIRECTION_LTR);
            textView.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            //textView.setGravity(Gravity.TOP | Gravity.START);
            return;
        }

        if (scroll) {
            // Fix: right scrolling on rtl languages
            // Fix: text disappear on rtl languages
            textView.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
            textView.setTextDirection(View.TEXT_DIRECTION_RTL);
            textView.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            textView.setGravity(Gravity.START);
        } else {
            // Fix: text disappear on rtl languages
            textView.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        }
    }

    public static void setTextScrollSpeed(TextView textView, float speed) {
        if (VERSION.SDK_INT <= 19) { // Android 4: Broken grid layout fix
            return;
        }

        if (textView instanceof MarqueeTextViewCompat) {
            ((MarqueeTextViewCompat) textView).setMarqueeSpeedFactor(speed);
        } else if (textView instanceof MarqueeTextView) {
            ((MarqueeTextView) textView).setMarqueeSpeedFactor(speed);
        } else if (textView instanceof SpeedMarquee) {
            ((SpeedMarquee) textView).setSpeed(speed);
        }
    }

    public static void enableView(View view, boolean enabled) {
        if (view != null) {
            view.setVisibility(enabled ? View.VISIBLE : View.GONE);
        }
    }

    public static void setDimensions(View view, int width, int height) {
        if (view != null) {
            ViewGroup.LayoutParams lp = view.getLayoutParams();

            if (lp != null) {
                if (width > 0) {
                    lp.width = width;
                }
                if (height > 0) {
                    lp.height = height;
                }
                view.setLayoutParams(lp);
            }
        }
    }

    public static boolean isListRowEmpty(Object obj) {
        if (obj instanceof ListRow) {
            ListRow row = (ListRow) obj;
            VideoGroupObjectAdapter adapter = (VideoGroupObjectAdapter) row.getAdapter();
            return adapter == null || adapter.isEmpty();
        }

        return true;
    }

    /**
     * MOD: Glide refuses destroyed activities.
     */
    public static boolean isContextAlive(android.content.Context context) {
        while (context instanceof android.content.ContextWrapper) {
            if (context instanceof android.app.Activity) {
                android.app.Activity activity = (android.app.Activity) context;
                return !activity.isFinishing() && (android.os.Build.VERSION.SDK_INT < 17 || !activity.isDestroyed());
            }
            context = ((android.content.ContextWrapper) context).getBaseContext();
        }
        return context != null;
    }

    /**
     * Only for animated content (card previews): skips the caches so the animation starts from the beginning.<br/>
     * MOD: static images (thumbnails, avatars) must not use it, otherwise every rebind decodes them again.
     */
    public static RequestOptions glideOptions() {
        return new RequestOptions()
                .diskCacheStrategy(DiskCacheStrategy.NONE) // ensure start animation from beginning
                .skipMemoryCache(true); // ensure start animation from beginning
    }

    public static void enableTransparentDialog(Context context, View rootView) {
        if (context == null || rootView == null || VERSION.SDK_INT <= 19) {
            return;
        }

        // Usually null. Present only on parent fragment.
        View mainContainer = rootView.findViewById(R.id.settings_preference_fragment_container);
        View mainFrame = rootView.findViewById(R.id.main_frame);
        View itemsContainer = rootView.findViewById(R.id.list);
        View title = rootView.findViewById(R.id.decor_title_container);
        int transparent = ContextCompat.getColor(context, R.color.transparent);
        int semiTransparent = ContextCompat.getColor(context, R.color.semi_grey);

        // Disable shadow outline on parent fragment
        if (mainContainer instanceof FrameLayout && VERSION.SDK_INT >= 21) {
            // ViewOutlineProvider: NoClassDefFoundError on API 19
            mainContainer.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        }
        if (mainFrame instanceof LinearLayout) {
            mainFrame.setBackgroundColor(transparent);
        }
        if (itemsContainer instanceof VerticalGridView) {
            // Set background for individual buttons in the list.
            // This is the only way to do this because items haven't been added yet to the container.
            ((VerticalGridView) itemsContainer).setOnChildLaidOutListener(
                    (parent, view, position, id) -> view.setBackgroundResource(R.drawable.transparent_dialog_item_bg)
            );
        }
        if (title instanceof FrameLayout) {
            title.setBackgroundColor(transparent);
            title.setVisibility(View.GONE);
        }
    }

    public static void enableLeftDialog(Context context, View rootView) {
        if (context == null || rootView == null || VERSION.SDK_INT <= 19) {
            return;
        }

        // Usually null. Present only on parent fragment.
        View mainContainer = rootView.findViewById(R.id.settings_preference_fragment_container);

        if (mainContainer instanceof FrameLayout) {
            ((FrameLayout.LayoutParams) mainContainer.getLayoutParams()).gravity = Gravity.START;
        }
    }

    public static void makeMonochrome(ImageView iconView) {
        ColorMatrix colorMatrix = new ColorMatrix();
        colorMatrix.setSaturation(0);
        ColorMatrixColorFilter filter = new ColorMatrixColorFilter(colorMatrix);
        iconView.setColorFilter(filter);
    }

    public static void setGravity(View view, int gravity) {
        if (view == null) {
            return;
        }

        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) lp;
            flp.gravity = gravity;
            view.setLayoutParams(flp);
        }
    }

    public static void setWidth(View view, int width) {
        if (view == null) {
            return;
        }

        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp != null) {
            lp.width = width;
            view.setLayoutParams(lp);
        }
    }

    public static void setPadding(View view, int padding) {
        if (view == null) {
            return;
        }

        view.setPadding(padding, view.getPaddingTop(), padding, view.getPaddingBottom());
    }

    /**
     * Fix SDK 28+ GridLayoutManager broken navigation when using Japanese fonts
     */
    public static void fixApi28BrokenGridNavigation(TextView textView) {
        if (VERSION.SDK_INT >= 28) {
            // 1. Disable dynamic line spacing for special characters (prevents expansion for CJK glyphs)
            textView.setFallbackLineSpacing(false);
        }

        // 2. Remove system font padding to ensure consistent baseline and height
        textView.setIncludeFontPadding(false);

        // 3. Add fixed internal padding to create a "safe zone" for both Latin and Japanese text
        int paddingExtra = (int) (4 * textView.getResources().getDisplayMetrics().density);
        textView.setPadding(textView.getPaddingLeft(), paddingExtra, textView.getPaddingRight(), paddingExtra);
    }

    /**
     * MOD: loads a static avatar as a circle and keeps it in Glide's caches
     */
    public static void loadAvatar(ImageView view, @Nullable String url) {
        if (view == null || !isContextAlive(view.getContext())) { // a null url clears the view
            return;
        }

        Glide.with(view.getContext()).load(url).apply(AVATAR_OPTIONS).into(view);
    }

    /**
     * MOD: same as {@link #loadAvatar(ImageView, String)}, matches chatkit's ImageLoader.loadImage (use ViewUtil::loadAvatar)
     */
    public static void loadAvatar(ImageView view, @Nullable String url, @Nullable Object payload) {
        loadAvatar(view, url);
    }

    /**
     * MOD: card rows: rounded corners from the UI tweak, and no shadow under YouTube TV like cards
     * (they have no box under the text, so the shadow would show as one)
     */
    public static void applyCardStyle(Context context, ListRowPresenter presenter) {
        presenter.enableChildRoundedCorners(isRoundedCornersEnabled(context));
        presenter.setShadowEnabled(!isCardFocusRingEnabled(context));
    }

    /**
     * MOD: card grids, see {@link #applyCardStyle(Context, ListRowPresenter)}
     */
    public static void applyCardStyle(Context context, VerticalGridPresenter presenter) {
        presenter.enableChildRoundedCorners(isRoundedCornersEnabled(context));
        presenter.setShadowEnabled(!isCardFocusRingEnabled(context));
    }

    private static boolean isRoundedCornersEnabled(Context context) {
        return MainUIData.instance(context).isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS);
    }

    /**
     * MOD: YouTube TV shows loaded rows and cards at once. Without the item animator new rows and pages
     * don't fade in (an offscreen pass per row) while the rows below slide.<br/>
     * BaseGridView.setAnimateChildLayout(true) restores the animator it saw before, which is now null, so it stays off.
     */
    public static void disableItemAnimations(RecyclerView grid) {
        if (grid != null) {
            grid.setItemAnimator(null);
        }
    }

    /**
     * MOD: short alpha fade (yt_motion_fast). Does nothing when the view is already there.<br/>
     * Uses a hardware layer while it runs: the faded views are groups with overlapping children.
     */
    public static void fadeTo(View view, float alpha) {
        if (view == null) {
            return;
        }

        view.animate().cancel();

        if (view.getAlpha() == alpha) {
            return;
        }

        view.animate()
                .alpha(alpha)
                .setDuration(view.getResources().getInteger(R.integer.yt_motion_fast))
                .setInterpolator(androidx.leanback.animation.MotionSpec.EASE)
                .withLayer()
                .start();
    }

    /**
     * MOD: theme for GuidedStep fragments (sign-in, add device), meant for their onProvideTheme().
     * -1 keeps leanback's default lookup, so the other color schemes stay as they are.
     */
    public static int getGuidedStepTheme(Context context) {
        return isCardFocusRingEnabled(context) ? R.style.App_Theme_YouTube_GuidedStep : -1;
    }

    /**
     * MOD: the color scheme draws YouTube TV like video cards (rounded thumbnail + focus ring, text without a box)
     */
    public static boolean isCardFocusRingEnabled(android.content.Context context) {
        if (context == null) {
            return false;
        }
        android.util.TypedValue value = new android.util.TypedValue();
        return context.getTheme().resolveAttribute(com.liskovsoft.smartyoutubetv2.tv.R.attr.cardFocusRingEnabled, value, true)
                && value.type == android.util.TypedValue.TYPE_INT_BOOLEAN && value.data != 0;
    }
}
