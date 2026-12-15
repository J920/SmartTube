package com.liskovsoft.smartyoutubetv2.tv.ui.playback.other;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;

import com.google.android.exoplayer2.Format;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerEngine;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.HQDialogController;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.switcher.SegmentedSwitcherView;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.switcher.SegmentedSwitcherView.Option;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * MOD: two switchers in the player's second row.<br/>
 * Video quality: the current resolution and the last other resolution picked by the user.<br/>
 * Audio language: the current language and the last other language picked by the user.<br/>
 * Each switcher's arrow shows every resolution or language of the video.
 */
public class PlayerSwitchersController {
    private static final String PREFS_NAME = "player_switchers";
    private static final String KEY_QUALITY_HISTORY = "quality_history";
    private static final String KEY_LANGUAGE_HISTORY = "language_history";
    private static final int MAX_OPTIONS = 2;
    private static final int MAX_HISTORY = 4;
    private static final int HFR_MIN_FPS = 32;
    private static final java.util.regex.Pattern LANGUAGE_TAG = java.util.regex.Pattern.compile("^([A-Za-z]{2,3}(?:[-_][A-Za-z0-9]{2,8})*)");
    private final Context mContext;
    private final PlayerEngine mEngine;
    private final SharedPreferences mPrefs;
    private View mRoot;
    private final List<Integer> mQualityKeys = new ArrayList<>();
    private final List<String> mLanguageKeys = new ArrayList<>();
    private Drawable.ConstantState mLanguageIcon;
    // MOD: one listener per switcher, not a new one on every refresh
    private final SegmentedSwitcherView.Listener mQualityListener = new SegmentedSwitcherView.Listener() {
        @Override
        public void onOptionClicked(SegmentedSwitcherView v, int index) {
            if (index >= 0 && index < mQualityKeys.size()) {
                selectQuality(mQualityKeys.get(index));
            }
        }

        @Override
        public void onShowAllClicked(SegmentedSwitcherView v) {
            showAllFormats(R.string.switcher_video_quality, mEngine.getVideoFormats());
        }
    };
    private final SegmentedSwitcherView.Listener mLanguageListener = new SegmentedSwitcherView.Listener() {
        @Override
        public void onOptionClicked(SegmentedSwitcherView v, int index) {
            if (index >= 0 && index < mLanguageKeys.size()) {
                selectLanguage(mLanguageKeys.get(index));
            }
        }

        @Override
        public void onShowAllClicked(SegmentedSwitcherView v) {
            showAllFormats(R.string.switcher_audio_language, mEngine.getAudioFormats());
        }
    };

    public PlayerSwitchersController(Context context, PlayerEngine engine) {
        mContext = context.getApplicationContext();
        mEngine = engine;
        mPrefs = mContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void setRoot(@Nullable View root) {
        mRoot = root;
    }

    /**
     * Rebuilds both switchers from the formats of the current video.
     */
    public void refresh() {
        if (mRoot == null) {
            return;
        }

        SegmentedSwitcherView quality = mRoot.findViewById(R.id.quality_switcher);
        SegmentedSwitcherView language = mRoot.findViewById(R.id.language_switcher);

        if (quality != null) {
            refreshQuality(quality);
        }

        if (language != null) {
            refreshLanguage(language);
        }
    }

    // Video quality

    private void refreshQuality(SegmentedSwitcherView view) {
        Map<Integer, List<FormatItem>> byKey = groupVideoFormats();
        FormatItem current = mEngine.getVideoFormat();
        int currentKey = current != null ? qualityKey(current) : 0;

        List<Integer> keys = new ArrayList<>();
        addOptions(keys, Collections.singletonList(currentKey), byKey);
        addOptions(keys, parseInts(loadHistory(KEY_QUALITY_HISTORY)), byKey);
        // Not enough history yet: the best other resolution
        addOptions(keys, byKey.keySet(), byKey);

        if (keys.isEmpty()) {
            view.setVisibility(View.GONE);
            return;
        }

        Collections.sort(keys, Collections.reverseOrder());
        mQualityKeys.clear();
        mQualityKeys.addAll(keys);

        List<Option> options = new ArrayList<>();
        for (Integer key : keys) {
            options.add(new Option(qualityLabel(key), null));
        }

        view.setOptions(options, keys.indexOf(currentKey));
        view.setContentDescription(mContext.getString(R.string.switcher_video_quality));
        view.setListener(mQualityListener);
        view.setVisibility(View.VISIBLE);
    }

    private void selectQuality(int key) {
        List<FormatItem> candidates = groupVideoFormats().get(key);
        if (candidates == null || candidates.isEmpty()) {
            return;
        }

        applyVideoFormat(pickSameCodec(candidates, mEngine.getVideoFormat()));
    }

    private void applyVideoFormat(FormatItem format) {
        if (format == null) {
            return;
        }

        FormatItem current = mEngine.getVideoFormat();
        // The resolution that played until now stays as the other option
        if (current != null && current.getHeight() > 0) {
            pushHistory(KEY_QUALITY_HISTORY, String.valueOf(qualityKey(current)));
        }

        mEngine.setFormat(format);
        // Same as the quality dialog: a preset keeps the choice for this video only
        HQDialogController.persistFormat(PlayerData.instance(mContext), format);

        if (format.getHeight() > 0) {
            pushHistory(KEY_QUALITY_HISTORY, String.valueOf(qualityKey(format)));
        }
        refresh();
    }

    /**
     * Resolution groups, the highest first.
     */
    private Map<Integer, List<FormatItem>> groupVideoFormats() {
        List<FormatItem> formats = mEngine.getVideoFormats();
        List<Integer> keys = new ArrayList<>();
        Map<Integer, List<FormatItem>> groups = new LinkedHashMap<>();
        if (formats == null) {
            return groups;
        }

        Map<Integer, List<FormatItem>> unsorted = new LinkedHashMap<>();
        for (FormatItem format : formats) {
            if (format == null || format.getHeight() <= 0) {
                continue;
            }
            int key = qualityKey(format);
            List<FormatItem> group = unsorted.get(key);
            if (group == null) {
                group = new ArrayList<>();
                unsorted.put(key, group);
                keys.add(key);
            }
            group.add(format);
        }

        Collections.sort(keys, Collections.reverseOrder());
        for (Integer key : keys) {
            groups.put(key, unsorted.get(key));
        }

        return groups;
    }

    /**
     * Height and high frame rate in one number: 1080 * 10 + 1 for 1080p60.
     */
    private static int qualityKey(FormatItem format) {
        // Vertical videos: the short side is the resolution name (a 1080x1920 short is 1080p)
        int height = format.getWidth() > 0 && format.getWidth() < format.getHeight() ? format.getWidth() : format.getHeight();
        return height * 10 + (format.getFrameRate() > HFR_MIN_FPS ? 1 : 0);
    }

    private static String qualityLabel(int key) {
        int height = key / 10;
        boolean hfr = key % 10 == 1;
        String label;
        if (height >= 4320) {
            label = "8K";
        } else if (height >= 2160) {
            label = "4K";
        } else {
            label = height + "p";
        }
        return hfr ? label + "60" : label;
    }

    // Audio language

    private void refreshLanguage(SegmentedSwitcherView view) {
        Map<String, List<FormatItem>> byLanguage = groupAudioFormats();
        FormatItem current = mEngine.getAudioFormat();
        String currentLanguage = current != null ? languageKey(current.getLanguage()) : null;

        if (byLanguage.isEmpty()) {
            view.setVisibility(View.GONE);
            return;
        }

        List<String> keys = new ArrayList<>();
        addOptions(keys, Collections.singletonList(currentLanguage), byLanguage);
        addOptions(keys, loadHistory(KEY_LANGUAGE_HISTORY), byLanguage);
        // Not enough history yet: the original track first, then the others
        addOptions(keys, originalLanguages(byLanguage), byLanguage);
        addOptions(keys, byLanguage.keySet(), byLanguage);

        // Stable order: as the video lists its tracks
        List<String> ordered = new ArrayList<>();
        for (String language : byLanguage.keySet()) {
            if (keys.contains(language)) {
                ordered.add(language);
            }
        }
        mLanguageKeys.clear();
        mLanguageKeys.addAll(ordered);

        List<Option> options = new ArrayList<>();
        for (String language : ordered) {
            options.add(new Option(languageLabel(language, byLanguage.keySet()), languageIcon()));
        }

        view.setOptions(options, currentLanguage != null ? ordered.indexOf(currentLanguage) : -1);
        view.setContentDescription(mContext.getString(R.string.switcher_audio_language));
        view.setListener(mLanguageListener);
        view.setVisibility(View.VISIBLE);
    }

    /**
     * A new copy of the language icon (the switcher tints each one), from a cached constant state.
     */
    private Drawable languageIcon() {
        if (mLanguageIcon == null) {
            Drawable icon = ContextCompat.getDrawable(mContext, R.drawable.switcher_language);
            mLanguageIcon = icon != null ? icon.getConstantState() : null;
        }
        return mLanguageIcon != null ? mLanguageIcon.newDrawable(mContext.getResources()) : null;
    }

    private void selectLanguage(String language) {
        List<FormatItem> candidates = groupAudioFormats().get(language);
        if (candidates == null || candidates.isEmpty()) {
            return;
        }

        applyAudioFormat(pickSameCodec(candidates, mEngine.getAudioFormat()));
    }

    private void applyAudioFormat(FormatItem format) {
        if (format == null) {
            return;
        }

        FormatItem current = mEngine.getAudioFormat();
        // The language that played until now stays as the other option
        String currentLanguage = current != null ? languageKey(current.getLanguage()) : null;
        if (currentLanguage != null) {
            pushHistory(KEY_LANGUAGE_HISTORY, currentLanguage);
        }
        mEngine.setFormat(format);
        HQDialogController.persistFormat(PlayerData.instance(mContext), format);

        String language = languageKey(format.getLanguage());
        if (language != null) {
            pushHistory(KEY_LANGUAGE_HISTORY, language);
        }
        refresh();
    }

    private Map<String, List<FormatItem>> groupAudioFormats() {
        Map<String, List<FormatItem>> groups = new LinkedHashMap<>();
        List<FormatItem> formats = mEngine.getAudioFormats();
        if (formats == null) {
            return groups;
        }

        for (FormatItem format : formats) {
            String language = format != null ? languageKey(format.getLanguage()) : null;
            if (language == null) {
                continue;
            }
            List<FormatItem> group = groups.get(language);
            if (group == null) {
                group = new ArrayList<>();
                groups.put(language, group);
            }
            group.add(format);
        }

        return groups;
    }

    private static List<String> originalLanguages(Map<String, List<FormatItem>> byLanguage) {
        List<String> result = new ArrayList<>();
        for (Map.Entry<String, List<FormatItem>> entry : byLanguage.entrySet()) {
            if (isOriginal(entry.getValue())) {
                result.add(entry.getKey());
            }
        }
        return result;
    }

    private static boolean isOriginal(List<FormatItem> formats) {
        for (FormatItem format : formats) {
            String language = format.getLanguage();
            if (format.isDefault() || (language != null && language.toLowerCase(Locale.ROOT).contains("original"))) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static String languageKey(@Nullable String language) {
        if (language == null) {
            return null;
        }
        // Track languages may carry a note, e.g. "en-US (original)" or "ar (dubbed)": keep the tag only
        java.util.regex.Matcher matcher = LANGUAGE_TAG.matcher(language.trim());
        if (!matcher.find()) {
            return null;
        }
        String key = matcher.group(1).replace('_', '-').toLowerCase(Locale.ROOT);
        if (key.equals("und") || key.equals("null")) {
            return null;
        }
        return key;
    }

    private static String languageLabel(String key, Iterable<String> all) {
        Locale locale = Locale.forLanguageTag(key);
        String language = locale.getLanguage();
        boolean sameLanguageTwice = false;
        for (String other : all) {
            if (!other.equals(key) && Locale.forLanguageTag(other).getLanguage().equals(language)) {
                sameLanguageTwice = true;
                break;
            }
        }
        String label = sameLanguageTwice ? locale.getDisplayName() : locale.getDisplayLanguage();
        if (label == null || label.isEmpty()) {
            label = key;
        }
        return label.substring(0, 1).toUpperCase(Locale.getDefault()) + label.substring(1);
    }

    // Shared

    /**
     * Every video or audio format of the video, the same list as in the player's settings.
     */
    private void showAllFormats(@StringRes int titleId, @Nullable List<FormatItem> formats) {
        if (formats == null || formats.isEmpty()) {
            return;
        }

        AppDialogPresenter dialog = AppDialogPresenter.instance(mContext);
        String title = mContext.getString(titleId);
        dialog.appendRadioCategory(title, UiOptionItem.from(formats, option -> {
            FormatItem format = UiOptionItem.toFormat(option);
            if (format != null && format.getType() == FormatItem.TYPE_VIDEO) {
                applyVideoFormat(format);
            } else {
                applyAudioFormat(format);
            }
            dialog.closeDialog();
        }, mContext.getString(R.string.option_disabled)));
        fitVideoIntoDialog();
        dialog.showDialog(title);
    }

    /**
     * Adds the candidates the video has, not added yet, up to {@link #MAX_OPTIONS}.
     */
    private static <K> void addOptions(List<K> keys, Iterable<K> candidates, Map<K, ?> available) {
        for (K key : candidates) {
            if (keys.size() >= MAX_OPTIONS) {
                return;
            }
            if (available.containsKey(key) && !keys.contains(key)) {
                keys.add(key);
            }
        }
    }

    /**
     * Same as the other player panels: the video shrinks next to the list instead of hiding under it.
     */
    private void fitVideoIntoDialog() {
        HQDialogController controller = PlaybackPresenter.instance(mContext).getController(HQDialogController.class);
        if (controller != null) {
            controller.fitVideoIntoDialog();
        }
    }

    /**
     * Prefers the codec that plays now, then the highest bitrate.
     */
    private static FormatItem pickSameCodec(List<FormatItem> candidates, @Nullable FormatItem current) {
        String codec = codecFamily(current);
        FormatItem best = null;
        int bestScore = Integer.MIN_VALUE;
        for (FormatItem candidate : candidates) {
            int score = 0;
            if (codec != null && codec.equals(codecFamily(candidate))) {
                score += 1_000_000_000;
            }
            Format format = candidate.getTrack() != null ? candidate.getTrack().format : null;
            if (format != null && format.bitrate > 0) {
                score += Math.min(format.bitrate / 1000, 999_999_999);
            }
            if (best == null || score > bestScore) {
                best = candidate;
                bestScore = score;
            }
        }
        return best;
    }

    @Nullable
    private static String codecFamily(@Nullable FormatItem item) {
        Format format = item != null && item.getTrack() != null ? item.getTrack().format : null;
        if (format == null || format.codecs == null) {
            return null;
        }
        int dot = format.codecs.indexOf('.');
        return dot > 0 ? format.codecs.substring(0, dot) : format.codecs;
    }

    private List<String> loadHistory(String key) {
        String value = mPrefs.getString(key, "");
        List<String> result = new ArrayList<>();
        for (String item : value.split(",")) {
            if (!item.isEmpty()) {
                result.add(item);
            }
        }
        return result;
    }

    /**
     * The newest choice first.
     */
    private void pushHistory(String key, String item) {
        List<String> history = loadHistory(key);
        history.remove(item);
        history.add(0, item);
        while (history.size() > MAX_HISTORY) {
            history.remove(history.size() - 1);
        }
        StringBuilder value = new StringBuilder();
        for (String entry : history) {
            if (value.length() > 0) {
                value.append(',');
            }
            value.append(entry);
        }
        mPrefs.edit().putString(key, value.toString()).apply();
    }

    private static List<Integer> parseInts(List<String> values) {
        List<Integer> result = new ArrayList<>();
        for (String value : values) {
            try {
                result.add(Integer.parseInt(value));
            } catch (NumberFormatException e) {
                // skip
            }
        }
        return result;
    }
}
