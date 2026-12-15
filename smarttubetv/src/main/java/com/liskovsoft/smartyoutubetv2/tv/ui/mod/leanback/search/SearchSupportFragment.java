package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.search;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.FocusFinder;
import android.view.LayoutInflater;
import android.view.Gravity;
import android.view.ViewTreeObserver;
import android.content.Context;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.search.SearchKeyboardView;
import android.view.View;
import android.view.View.OnFocusChangeListener;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.CompletionInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.leanback.R;
import androidx.leanback.app.BrowseSupportFragment;
import androidx.leanback.app.RowsSupportFragment;
import androidx.leanback.widget.BrowseFrameLayout;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.ObjectAdapter.DataObserver;
import androidx.leanback.widget.OnItemViewClickedListener;
import androidx.leanback.widget.OnItemViewSelectedListener;
import androidx.leanback.widget.Presenter.ViewHolder;
import androidx.leanback.widget.Row;
import androidx.leanback.widget.RowPresenter;
import androidx.leanback.widget.SearchBar;
import androidx.leanback.widget.SearchEditText;
import androidx.leanback.widget.SearchOrbView;
import androidx.leanback.widget.SpeechOrbView;
import androidx.leanback.widget.SpeechRecognitionCallback;
import androidx.leanback.widget.VerticalGridView;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.helpers.KeyHelpers;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.BuildConfig;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static android.content.pm.PackageManager.PERMISSION_GRANTED;

/**
 * A fragment to handle searches. An application will supply an implementation
 * of the {@link SearchResultProvider} interface to handle the search and return
 * an {@link ObjectAdapter} containing the results. The results are rendered
 * into a {@link RowsSupportFragment}, in the same way that they are in a {@link
 * BrowseSupportFragment}.
 *
 * <p>A SpeechRecognizer object will be created for which your application will need to declare
 * android.permission.RECORD_AUDIO in AndroidManifest file. If app's target version is >= 23 and
 * the device version is >= 23, a permission dialog will show first time using speech recognition.
 * 0 will be used as requestCode in requestPermissions() call.
 * {@link #setSpeechRecognitionCallback(SpeechRecognitionCallback)} is deprecated.
 * </p>
 * <p>
 * Speech recognition is automatically started when fragment is created, but
 * not when fragment is restored from an instance state.  Activity may manually
 * call {@link #startRecognition()}, typically in onNewIntent().
 * </p>
 */
public class SearchSupportFragment extends Fragment {
    static final String TAG = SearchSupportFragment.class.getSimpleName();
    static final boolean DEBUG = BuildConfig.DEBUG;

    private static final String EXTRA_LEANBACK_BADGE_PRESENT = "LEANBACK_BADGE_PRESENT";
    private static final String ARG_PREFIX = SearchSupportFragment.class.getCanonicalName();
    private static final String ARG_QUERY =  ARG_PREFIX + ".query";
    private static final String ARG_TITLE = ARG_PREFIX  + ".title";

    static final long SPEECH_RECOGNITION_DELAY_MS = 300;

    static final int RESULTS_CHANGED = 0x1;
    static final int QUERY_COMPLETE = 0x2;

    static final int AUDIO_PERMISSION_REQUEST_CODE = 0;

    /**
     * Search API to be provided by the application.
     */
    public static interface SearchResultProvider {
        /**
         * <p>Method invoked some time prior to the first call to onQueryTextChange to retrieve
         * an ObjectAdapter that will contain the results to future updates of the search query.</p>
         *
         * <p>As results are retrieved, the application should use the data set notification methods
         * on the ObjectAdapter to instruct the SearchSupportFragment to update the results.</p>
         *
         * @return ObjectAdapter The result object adapter.
         */
        public ObjectAdapter getResultsAdapter();

        /**
         * <p>Method invoked when the search query is updated.</p>
         *
         * <p>This is called as soon as the query changes; it is up to the application to add a
         * delay before actually executing the queries if needed.
         *
         * <p>This method might not always be called before onQueryTextSubmit gets called, in
         * particular for voice input.
         *
         * @param newQuery The current search query.
         * @return whether the results changed as a result of the new query.
         */
        public boolean onQueryTextChange(String newQuery);

        /**
         * Method invoked when the search query is submitted, either by dismissing the keyboard,
         * pressing search or next on the keyboard or when voice has detected the end of the query.
         *
         * @param query The query entered.
         * @return whether the results changed as a result of the query.
         */
        public boolean onQueryTextSubmit(String query);
    }

    final DataObserver mAdapterObserver = new DataObserver() {
        @Override
        public void onChanged() {
            // onChanged() may be called multiple times e.g. the provider add
            // rows to ArrayObjectAdapter one by one.
            mHandler.removeCallbacks(mResultsChangedCallback);
            mHandler.post(mResultsChangedCallback);
        }
    };

    final Handler mHandler = new Handler();

    final Runnable mResultsChangedCallback = new Runnable() {
        @Override
        public void run() {
            if (DEBUG) Log.v(TAG, "results changed, new size " + mResultAdapter.size());
            if (mRowsSupportFragment != null
                    && mRowsSupportFragment.getAdapter() != mResultAdapter) {
                if (!(mRowsSupportFragment.getAdapter() == null && mResultAdapter.size() == 0)) {
                    mRowsSupportFragment.setAdapter(mResultAdapter);
                    mRowsSupportFragment.setSelectedPosition(0);
                }
            }
            updateSearchBarVisibility();
            mStatus |= RESULTS_CHANGED;
            if ((mStatus & QUERY_COMPLETE) != 0) {
                updateFocus();
            }
            updateSearchBarNextFocusId();
        }
    };

    /**
     * Runs when a new provider is set AND when the fragment view is created.
     */
    private final Runnable mSetSearchResultProvider = new Runnable() {
        @Override
        public void run() {
            if (mRowsSupportFragment == null) {
                // We'll retry once we have a rows fragment
                return;
            }
            // Retrieve the result adapter
            ObjectAdapter adapter = mProvider.getResultsAdapter();
            if (DEBUG) Log.v(TAG, "Got results adapter " + adapter);
            if (adapter != mResultAdapter) {
                boolean firstTime = mResultAdapter == null;
                releaseAdapter();
                mResultAdapter = adapter;
                if (mResultAdapter != null) {
                    mResultAdapter.registerObserver(mAdapterObserver);
                }
                if (DEBUG) {
                    Log.v(TAG, "mResultAdapter " + mResultAdapter + " size "
                            + (mResultAdapter == null ? 0 : mResultAdapter.size()));
                }
                // delay the first time to avoid setting a empty result adapter
                // until we got first onChange() from the provider
                if (!(firstTime && (mResultAdapter == null || mResultAdapter.size() == 0))) {
                    mRowsSupportFragment.setAdapter(mResultAdapter);
                }
                executePendingQuery();
            }
            updateSearchBarNextFocusId();

            if (DEBUG) {
                Log.v(TAG, "mAutoStartRecognition " + mAutoStartRecognition
                        + " mResultAdapter " + mResultAdapter
                        + " adapter " + mRowsSupportFragment.getAdapter());
            }
            if (mAutoStartRecognition) {
                mHandler.removeCallbacks(mStartRecognitionRunnable);
                mHandler.postDelayed(mStartRecognitionRunnable, SPEECH_RECOGNITION_DELAY_MS);
            } else {
                updateFocus();
            }
        }
    };

    final Runnable mStartRecognitionRunnable = new Runnable() {
        @Override
        public void run() {
            mAutoStartRecognition = false;
            startRecognitionInt();
        }
    };

    RowsSupportFragment mRowsSupportFragment;
    SearchBar mSearchBar;
    SearchEditText mSearchTextEditor;
    SpeechOrbView mSpeechOrbView;
    SearchResultProvider mProvider;
    String mPendingQuery = null;
    SearchOrbView mSearchOrbView;
    SearchOrbView mSearchSettingsOrbView;

    OnItemViewSelectedListener mOnItemViewSelectedListener;
    private OnItemViewClickedListener mOnItemViewClickedListener;
    ObjectAdapter mResultAdapter;
    private SpeechRecognitionCallback mSpeechRecognitionCallback;

    private String mTitle;
    private Drawable mBadgeDrawable;
    private ExternalQuery mExternalQuery;
    private boolean mIsKeyboardAutoShowEnabled;
    private boolean mIsKeyboardFixEnabled;
    private boolean mIsTypingCorrectionDisabled;

    private SpeechRecognizer mSpeechRecognizer;

    int mStatus;
    boolean mAutoStartRecognition = false; // MOD: don't start search immediately
    
    private boolean mPendingStartRecognition;
    private SearchBar.SearchBarPermissionListener mPermissionListener =
            new SearchBar.SearchBarPermissionListener() {
        @Override
        public void requestAudioPermission() {
            try {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},
                        AUDIO_PERMISSION_REQUEST_CODE);
            } catch (ActivityNotFoundException e) {
                e.printStackTrace();
                MessageHelpers.showMessage(getContext(), e.getMessage());
            }
        }
    };

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        if (requestCode == AUDIO_PERMISSION_REQUEST_CODE && permissions.length > 0) {
            if (permissions[0].equals(Manifest.permission.RECORD_AUDIO)
                    && grantResults[0] == PERMISSION_GRANTED) {
                startRecognition();
            } else {
                MessageHelpers.showMessage(getContext(), com.liskovsoft.smartyoutubetv2.common.R.string.not_supported_by_device);
            }
        }
    }

    /**
     * @param args Bundle to use for the arguments, if null a new Bundle will be created.
     */
    public static Bundle createArgs(Bundle args, String query) {
        return createArgs(args, query, null);
    }

    public static Bundle createArgs(Bundle args, String query, String title)  {
        if (args == null) {
            args = new Bundle();
        }
        args.putString(ARG_QUERY, query);
        args.putString(ARG_TITLE, title);
        return args;
    }

    /**
     * Creates a search fragment with a given search query.
     *
     * <p>You should only use this if you need to start the search fragment with a
     * pre-filled query.
     *
     * @param query The search query to begin with.
     * @return A new SearchSupportFragment.
     */
    public static SearchSupportFragment newInstance(String query) {
        SearchSupportFragment fragment = new SearchSupportFragment();
        Bundle args = createArgs(null, query);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        if (mAutoStartRecognition) {
            mAutoStartRecognition = savedInstanceState == null;
        }
        super.onCreate(savedInstanceState);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.lb_search_fragment, container, false);

        FrameLayout searchFrame = (FrameLayout) root.findViewById(R.id.lb_search_frame);
        mSearchBar = (SearchBar) searchFrame.findViewById(R.id.lb_search_bar);
        mSearchBar.setOnFocusChangeListener((v, focused) -> {
            Log.d(TAG, "search bar focused");
        });
        mSearchBar.setSearchBarListener(new SearchBar.SearchBarListener() {
            @Override
            public void onSearchQueryChange(String query) {
                if (DEBUG) Log.v(TAG, String.format("onSearchQueryChange %s %s", query,
                        null == mProvider ? "(null)" : mProvider));
                if (null != mProvider) {
                    retrieveResults(query);
                } else {
                    mPendingQuery = query;
                }
            }

            @Override
            public void onSearchQuerySubmit(String query) {
                if (DEBUG) Log.v(TAG, String.format("onSearchQuerySubmit %s", query));
                submitQuery(query);
            }

            @Override
            public void onKeyboardDismiss(String query) {
                if (DEBUG) Log.v(TAG, String.format("onKeyboardDismiss %s", query));
                // MOD: don't focus on results row after hiding keyboard
                //queryComplete();
            }
        });
        mSearchBar.setSpeechRecognitionCallback(mSpeechRecognitionCallback);
        mSearchBar.setPermissionListener(mPermissionListener);
        applyExternalQuery();

        // MOD: inner search bar views for improved focus handling

        mSearchTextEditor = mSearchBar.findViewById(R.id.lb_search_text_editor);
        mSearchTextEditor.setSelectAllOnFocus(true); // Select all on focus (easy clear previous search)
        mSearchTextEditor.setOnFocusChangeListener((v, focused) -> {
            Log.d(TAG, "on search field focused");

            // User clicked on tag and tries to edit search query
            if (focused && !TextUtils.isEmpty(getSearchBarText())) {
                SearchPresenter.instance(v.getContext()).disposeActions();
            }

            // MOD: with the on-screen keyboard the field is only reached on purpose (UP), TextView still opens the IME on click
            if (mIsKeyboardAutoShowEnabled && focused && mSearchKeyboard == null) {
                Helpers.showKeyboardAlt(v.getContext(), v);
            }
        });
        mSearchTextEditor.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // NOP
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                // NOP
            }

            @Override
            public void afterTextChanged(Editable s) {
                Utils.enableScreensaver(getActivity(), true);
            }
        });
        if (mIsKeyboardFixEnabled) {
            KeyHelpers.fixEnterKey(mSearchTextEditor);
        }
        if (mIsTypingCorrectionDisabled) {
            mSearchTextEditor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        }
        // BUGFIX: focus lost with keyboard???
        //mSearchTextEditor.setOnKeyboardDismissListener(this::focusOnSearchField);

        // MOD: commit search button
        mSearchOrbView = mSearchBar.findViewById(com.liskovsoft.smartyoutubetv2.tv.R.id.lb_search_bar_search_orb);
        mSearchOrbView.setOnFocusChangeListener((v, focused) -> {
            if (focused) {
                Helpers.hideKeyboard(getContext(), v);
            }
        });
        mSearchOrbView.setOnOrbClickedListener(v -> submitQuery(getSearchBarText()));

        // MOD: search settings button
        mSearchSettingsOrbView = mSearchBar.findViewById(com.liskovsoft.smartyoutubetv2.tv.R.id.search_settings_orb);
        mSearchSettingsOrbView.setOnFocusChangeListener((v, focused) -> {
            if (focused) {
                Helpers.hideKeyboard(getContext(), v);
            }
        });
        mSearchSettingsOrbView.setOnOrbClickedListener(v -> onSearchSettingsClicked());

        mSpeechOrbView = mSearchBar.findViewById(R.id.lb_search_bar_speech_orb);
        OnFocusChangeListener previousListener = mSpeechOrbView.getOnFocusChangeListener();
        mSpeechOrbView.setOnFocusChangeListener((v, focused) -> {
            if (!focused) {
                stopSpeechService();
            }

            // Fix: Enable edit field dynamic style: white/grey, listening/non listening
            if (previousListener != null) {
                previousListener.onFocusChange(v, focused);
            }
        });

        // End MOD

        readArguments(getArguments());
        if (null != mBadgeDrawable) {
            setBadgeDrawable(mBadgeDrawable);
        }
        if (null != mTitle) {
            setTitle(mTitle);
        }

        // Inject the RowsSupportFragment in the results container
        if (getChildFragmentManager().findFragmentById(R.id.lb_results_frame) == null) {
            mRowsSupportFragment = new RowsSupportFragment();
            getChildFragmentManager().beginTransaction()
                    .replace(R.id.lb_results_frame, mRowsSupportFragment).commitAllowingStateLoss();
        } else {
            mRowsSupportFragment = (RowsSupportFragment) getChildFragmentManager()
                    .findFragmentById(R.id.lb_results_frame);
        }
        mRowsSupportFragment.setOnItemViewSelectedListener(new OnItemViewSelectedListener() {
            @Override
            public void onItemSelected(ViewHolder itemViewHolder, Object item,
                                       RowPresenter.ViewHolder rowViewHolder, Row row) {
                if (DEBUG) {
                    int position = mRowsSupportFragment.getSelectedPosition();
                    Log.v(TAG, String.format("onItemSelected %d", position));
                }
                updateSearchBarVisibility();
                if (null != mOnItemViewSelectedListener) {
                    mOnItemViewSelectedListener.onItemSelected(itemViewHolder, item,
                            rowViewHolder, row);
                }
            }
        });
        mRowsSupportFragment.setOnItemViewClickedListener(mOnItemViewClickedListener);
        mRowsSupportFragment.setExpand(true);
        if (null != mProvider) {
            onSetSearchResultProvider();
        }
        addSearchKeyboard(root);
        return root;
    }

    // MOD: YouTube TV like on-screen keyboard
    private SearchKeyboardView mSearchKeyboard;
    private View mResultsFrame;
    private ViewTreeObserver.OnGlobalFocusChangeListener mKeyboardFocusListener;

    private void addSearchKeyboard(View root) {
        // MOD: the keyboard is part of the YouTube TV styling, other color schemes keep the upstream search
        if (!(root instanceof BrowseFrameLayout) || mSearchTextEditor == null
                || !ViewUtil.isCardFocusRingEnabled(root.getContext())) {
            return;
        }
        BrowseFrameLayout frame = (BrowseFrameLayout) root;
        mSearchKeyboard = new SearchKeyboardView(root.getContext());
        mSearchKeyboard.setTarget(mSearchTextEditor, () -> submitQuery(getSearchBarText()));
        // Keyboard at the start edge, suggestions and results on its end side (START/END mirror in RTL)
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        lp.topMargin = dimen(com.liskovsoft.smartyoutubetv2.tv.R.dimen.search_keyboard_margin_top);
        lp.setMarginStart(dimen(com.liskovsoft.smartyoutubetv2.tv.R.dimen.search_keyboard_margin_start));
        frame.addView(mSearchKeyboard, lp);

        addSuggestionsPanel(frame, lp.topMargin);

        mResultsFrame = root.findViewById(R.id.lb_results_frame);
        setSearchKeyboardVisible(true);

        mKeyboardFocusListener = this::onSearchFocusChanged;
        // MOD: follow the window observer, so the listener never outlives the view
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                v.getViewTreeObserver().addOnGlobalFocusChangeListener(mKeyboardFocusListener);
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                v.getViewTreeObserver().removeOnGlobalFocusChangeListener(mKeyboardFocusListener);
            }
        });
        frame.setOnFocusSearchListener(this::onSearchFocusSearch);
    }

    /**
     * MOD: the keyboard stays while typing and leaves the whole screen to the results once they hold focus.<br/>
     * Not hidden on submit: that would drop focus from the pressed key or suggestion before the results exist.
     */
    private void onSearchFocusChanged(View oldFocus, View newFocus) {
        if (newFocus == null || mResultsFrame == null) {
            return;
        }
        if (isDescendant(mResultsFrame, newFocus)) {
            if (hasResultRows()) {
                setSearchKeyboardVisible(false);
            } else if (mSearchKeyboard.getVisibility() == View.VISIBLE) {
                // Nothing to browse yet: go to the keyboard instead
                mSearchKeyboard.requestFocus();
            }
        } else if (isDescendant(mSearchBar, newFocus)) {
            // Back to typing (UP from the results)
            setSearchKeyboardVisible(true);
        }
    }

    /**
     * MOD: explicit routes between keyboard, suggestions and results, so they don't depend on pixel overlap.<br/>
     * "Toward the end" is RIGHT in LTR and LEFT in RTL. Everything else uses the system focus finder.
     */
    private View onSearchFocusSearch(View focused, int direction) {
        if (mSearchKeyboard == null || mSearchKeyboard.getVisibility() != View.VISIBLE) {
            return null;
        }
        int toEnd = ViewCompat.getLayoutDirection(mSearchKeyboard) == ViewCompat.LAYOUT_DIRECTION_RTL ? View.FOCUS_LEFT : View.FOCUS_RIGHT;
        boolean outward = direction == toEnd || direction == View.FOCUS_DOWN;

        if (isDescendant(mSearchKeyboard, focused)) {
            // Inside the keyboard return the key found here, so the system doesn't search the whole screen again
            View next = FocusFinder.getInstance().findNextFocus(mSearchKeyboard, focused, direction);
            if (next != null || !outward) {
                return next; // null: UP to the search bar, or the start edge
            }
            View suggestion = direction == toEnd ? findNearestSuggestion(focused) : null;
            return suggestion != null ? suggestion : getResultsOr(focused);
        }

        if (isDescendant(mSuggestionsPanel, focused)
                && (direction == toEnd || (direction == View.FOCUS_DOWN && focused == getLastSuggestion()))) {
            return getResultsOr(focused);
        }

        if (direction == View.FOCUS_DOWN && isDescendant(mSearchBar, focused)) {
            return mSearchKeyboard; // Back on its last key, not on whatever sits under the bar
        }

        return null;
    }

    /**
     * The results grid (it restores its selected card), or the fallback when there is nothing to browse.
     */
    private View getResultsOr(View fallback) {
        VerticalGridView grid = mRowsSupportFragment != null ? mRowsSupportFragment.getVerticalGridView() : null;
        return grid != null && hasResultRows() && mResultsFrame != null
                && mResultsFrame.getVisibility() == View.VISIBLE ? grid : fallback;
    }

    private boolean hasResultRows() {
        return mResultAdapter != null && mResultAdapter.size() > 0;
    }

    /**
     * MOD: BACK from the results, the suggestions or the search bar returns to the keyboard (on its last key).
     *
     * @return false when there is no keyboard or it is already focused, so BACK leaves the screen as before
     */
    public boolean onBackPressed() {
        View root = getView();
        View focused = root != null ? root.findFocus() : null;
        if (mSearchKeyboard == null || focused == null || isDescendant(mSearchKeyboard, focused)) {
            return false;
        }
        mStatus &= ~QUERY_COMPLETE; // Result rows that load later must not take focus back
        setSearchKeyboardVisible(true); // GONE views can't take focus
        mSearchKeyboard.requestFocus();
        return true;
    }

    private void setSearchKeyboardVisible(boolean visible) {
        if (mSearchKeyboard == null) {
            return;
        }
        mSearchKeyboard.setVisibility(visible ? View.VISIBLE : View.GONE);
        updateEndSide();
        if (mResultsFrame != null && mResultsFrame.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) mResultsFrame.getLayoutParams();
            // MOD: the keyboard is at the start edge now, so the results move to the end side of it
            int marginStart = visible ? dimen(com.liskovsoft.smartyoutubetv2.tv.R.dimen.search_keyboard_area_width) : 0;
            if (lp.getMarginStart() != marginStart) {
                lp.setMarginStart(marginStart);
                mResultsFrame.setLayoutParams(lp);
            }
        }
    }

    /**
     * MOD: beside the keyboard there is either the suggestions list (while typing) or the results (after a search),
     * never both on top of each other. Without the keyboard the results take the whole screen.
     */
    private void updateEndSide() {
        boolean keyboard = mSearchKeyboard != null && mSearchKeyboard.getVisibility() == View.VISIBLE;
        if (mSuggestionsPanel != null) {
            if (keyboard && mResultsShown && mSuggestionsPanel.hasFocus()) {
                mSearchKeyboard.requestFocus(); // A hidden focused row would hand focus to the first view of the screen
            }
            mSuggestionsPanel.setVisibility(keyboard && !mResultsShown ? View.VISIBLE : View.GONE);
        }
        if (mResultsFrame != null && mSearchKeyboard != null) {
            mResultsFrame.setVisibility(!keyboard || mResultsShown ? View.VISIBLE : View.INVISIBLE);
        }
    }

    private void setResultsShown(boolean shown) {
        if (mResultsShown != shown) {
            mResultsShown = shown;
            updateEndSide();
        }
    }

    private boolean mResultsShown;
    private String mResultsQuery;

    // MOD: YouTube TV like suggestions list
    private LinearLayout mSuggestionsPanel;
    private static final int MAX_SUGGESTIONS = 9;
    // MOD: the rows are built once and only rebound while typing (no allocations per key, focus never drops)
    private final TextView[] mSuggestionTexts = new TextView[MAX_SUGGESTIONS];
    private final Object[] mSuggestionItems = new Object[MAX_SUGGESTIONS];
    private int mSuggestionCount;
    private OnSuggestionListener mSuggestionListener;

    public interface OnSuggestionListener {
        CharSequence getSuggestionLabel(Object item);
        void onSuggestionClicked(Object item);
        void onSuggestionLongPressed(Object item);
    }

    /**
     * MOD: the suggestions are shown in the vertical list (next to the keyboard) instead of the results.
     */
    public boolean isSuggestionsListEnabled() {
        return mSuggestionsPanel != null;
    }

    /**
     * MOD: rebinds the existing rows in place. The items are copied, so the caller may reuse its list.
     */
    protected void showSuggestions(List<?> items, OnSuggestionListener listener) {
        if (mSuggestionsPanel == null) {
            return;
        }
        mSuggestionListener = listener;
        int count = Math.min(items.size(), MAX_SUGGESTIONS);
        moveFocusOffHiddenSuggestion(count);
        for (int i = 0; i < MAX_SUGGESTIONS; i++) {
            boolean visible = i < count;
            mSuggestionItems[i] = visible ? items.get(i) : null;
            if (visible) {
                CharSequence label = listener.getSuggestionLabel(mSuggestionItems[i]);
                if (!TextUtils.equals(mSuggestionTexts[i].getText(), label)) {
                    mSuggestionTexts[i].setText(label);
                }
            }
            mSuggestionsPanel.getChildAt(i).setVisibility(visible ? View.VISIBLE : View.GONE);
        }
        mSuggestionCount = count;
    }

    /**
     * Moves focus before its row hides: a hidden focused view hands focus to the first focusable view of the screen.
     */
    private void moveFocusOffHiddenSuggestion(int newCount) {
        View focused = mSuggestionsPanel.findFocus();
        if (focused == null || mSuggestionsPanel.indexOfChild(focused) < newCount) {
            return;
        }
        if (newCount > 0) {
            mSuggestionsPanel.getChildAt(newCount - 1).requestFocus();
        } else if (mSearchKeyboard != null) {
            mSearchKeyboard.requestFocus(); // Back on the last pressed key
        }
    }

    private View getLastSuggestion() {
        return mSuggestionCount > 0 ? mSuggestionsPanel.getChildAt(mSuggestionCount - 1) : null;
    }

    /**
     * The visible suggestion closest in height to the given view (used when entering the list from the keyboard).
     */
    private View findNearestSuggestion(View from) {
        if (mSuggestionsPanel.getVisibility() != View.VISIBLE) {
            return null; // The results are shown instead
        }
        int[] location = new int[2];
        from.getLocationInWindow(location);
        int fromCenter = location[1] + from.getHeight() / 2;
        View nearest = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int i = 0; i < mSuggestionCount; i++) {
            View row = mSuggestionsPanel.getChildAt(i);
            row.getLocationInWindow(location);
            int distance = Math.abs(location[1] + row.getHeight() / 2 - fromCenter);
            if (distance < bestDistance) {
                bestDistance = distance;
                nearest = row;
            }
        }
        return nearest;
    }

    private void addSuggestionsPanel(FrameLayout root, int topMargin) {
        Context context = root.getContext();
        mSuggestionsPanel = new LinearLayout(context);
        mSuggestionsPanel.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                dimen(com.liskovsoft.smartyoutubetv2.tv.R.dimen.search_suggestions_width),
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        lp.topMargin = topMargin;
        lp.setMarginStart(dimen(com.liskovsoft.smartyoutubetv2.tv.R.dimen.search_keyboard_area_width)
                + dimen(com.liskovsoft.smartyoutubetv2.tv.R.dimen.search_suggestions_margin_start));
        root.addView(mSuggestionsPanel, lp);

        ColorStateList contentColor = ContextCompat.getColorStateList(context, com.liskovsoft.smartyoutubetv2.tv.R.color.rail_item_content);
        Typeface typeface = Typeface.create("sans-serif-medium", Typeface.BOLD);
        for (int i = 0; i < MAX_SUGGESTIONS; i++) {
            mSuggestionsPanel.addView(createSuggestionRow(i, contentColor, typeface));
        }
    }

    private View createSuggestionRow(int index, ColorStateList contentColor, Typeface typeface) {
        Context context = mSuggestionsPanel.getContext();
        LinearLayout item = new LinearLayout(context);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setFocusable(true);
        item.setFocusableInTouchMode(false);
        item.setClickable(true);
        item.setVisibility(View.GONE);
        item.setBackgroundResource(com.liskovsoft.smartyoutubetv2.tv.R.drawable.search_key_background);
        int paddingH = dimen(com.liskovsoft.smartyoutubetv2.tv.R.dimen.search_suggestion_padding_horizontal);
        int paddingV = dimen(com.liskovsoft.smartyoutubetv2.tv.R.dimen.search_suggestion_padding_vertical);
        item.setPaddingRelative(paddingH, paddingV, paddingH, paddingV);
        // One listener per row, it reads the item bound right now
        item.setOnClickListener(v -> {
            if (mSuggestionListener != null && mSuggestionItems[index] != null) {
                mSuggestionListener.onSuggestionClicked(mSuggestionItems[index]);
            }
        });
        item.setOnLongClickListener(v -> {
            if (mSuggestionListener != null && mSuggestionItems[index] != null) {
                mSuggestionListener.onSuggestionLongPressed(mSuggestionItems[index]);
            }
            return true;
        });

        ImageView icon = new ImageView(context);
        icon.setImageResource(com.liskovsoft.smartyoutubetv2.tv.R.drawable.rail_outline_search);
        icon.setDuplicateParentStateEnabled(true);
        ImageViewCompat.setImageTintList(icon, contentColor);
        int iconSize = dimen(com.liskovsoft.smartyoutubetv2.tv.R.dimen.search_suggestion_icon_size);
        item.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView text = new TextView(context);
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setDuplicateParentStateEnabled(true);
        text.setTextColor(contentColor);
        text.setTypeface(typeface);
        text.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(com.liskovsoft.smartyoutubetv2.tv.R.dimen.search_suggestion_text_size));
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        textLp.setMarginStart(dimen(com.liskovsoft.smartyoutubetv2.tv.R.dimen.search_suggestion_text_margin));
        item.addView(text, textLp);
        mSuggestionTexts[index] = text;

        LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        itemLp.bottomMargin = dimen(com.liskovsoft.smartyoutubetv2.tv.R.dimen.search_suggestion_spacing);
        item.setLayoutParams(itemLp);
        return item;
    }

    private int dimen(int resId) {
        return getResources().getDimensionPixelSize(resId);
    }

    private static boolean isDescendant(View parent, View view) {
        for (View v = view; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
            if (v == parent) {
                return true;
            }
        }
        return false;
    }

    private void resultsAvailable() {
        if ((mStatus & QUERY_COMPLETE) != 0) {
            focusOnResults();
        }
        updateSearchBarNextFocusId();
    }

    @Override
    public void onStart() {
        super.onStart();

        VerticalGridView list = mRowsSupportFragment.getVerticalGridView();
        int mContainerListAlignTop =
                getResources().getDimensionPixelSize(R.dimen.lb_search_browse_rows_align_top);
        list.setItemAlignmentOffset(0);
        list.setItemAlignmentOffsetPercent(VerticalGridView.ITEM_ALIGN_OFFSET_PERCENT_DISABLED);
        list.setWindowAlignmentOffset(mContainerListAlignTop);
        list.setWindowAlignmentOffsetPercent(VerticalGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED);
        list.setWindowAlignment(VerticalGridView.WINDOW_ALIGN_NO_EDGE);
        // VerticalGridView should not be focusable (see b/26894680 for details).
        list.setFocusable(false);
        list.setFocusableInTouchMode(false);
        // MOD: disable scroll
        //list.setFocusScrollStrategy(VerticalGridView.FOCUS_SCROLL_ITEM);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mSpeechRecognitionCallback == null && null == mSpeechRecognizer) {
            mSpeechRecognizer = SpeechRecognizer.createSpeechRecognizer(
                    getContext());
            mSearchBar.setSpeechRecognizer(mSpeechRecognizer);
        }
        if (mPendingStartRecognition) {
            mPendingStartRecognition = false;
            // MOD: remove focus from other fields when doing voice search
            mSpeechOrbView.requestFocus();
            startRecognitionInt();
        } else {
            // Ensure search bar state consistency when using external recognizer
            mSearchBar.stopRecognition();
        }
    }

    @Override
    public void onPause() {
        releaseRecognizer();
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        // MOD: drop the keyboard views (the focus listener goes with the window, see addSearchKeyboard)
        mSearchKeyboard = null;
        mSuggestionsPanel = null;
        mResultsFrame = null;
        mSuggestionCount = 0;
        Arrays.fill(mSuggestionItems, null);
        Arrays.fill(mSuggestionTexts, null);
        super.onDestroyView();
    }

    @Override
    public void onDestroy() {
        releaseAdapter();
        super.onDestroy();
    }

    /**
     * Returns RowsSupportFragment that shows result rows. RowsSupportFragment is initialized after
     * SearchSupportFragment.onCreateView().
     *
     * @return RowsSupportFragment that shows result rows.
     */
    public RowsSupportFragment getRowsSupportFragment() {
        return mRowsSupportFragment;
    }

    /**
     * NOTE: fix Service not registered: android.speech.SpeechRecognizer$Connection<br/>
     * Leanback version 1.0.0
     */
    private void releaseRecognizer() {
        try {
            if (null != mSpeechRecognizer) {
                mSearchBar.setSpeechRecognizer(null);
                mSpeechRecognizer.destroy();
                mSpeechRecognizer = null;
            }
        } catch (IllegalArgumentException e) {
            e.printStackTrace();
            Log.e(TAG, e.getMessage());
        }
    }

    /**
     * NOTE: Activity should be resumed in order to recognize the voice<br/>
     * Because SpeechRecognizer added to SearchBar after resume. See: {@link SearchSupportFragment#onResume()}<br/>
     * Starts speech recognition.  Typical use case is that
     * activity receives onNewIntent() call when user clicks a MIC button.
     * Note that SearchSupportFragment automatically starts speech recognition
     * at first time created, there is no need to call startRecognition()
     * when fragment is created.
     */
    public void startRecognition() {
        if (isResumed()) {
            startRecognitionInt();
        } else {
            mPendingStartRecognition = true;
        }
    }

    private void startRecognitionInt() {
        try {
            mSearchBar.startRecognition();
        } catch (SecurityException e) {
            // Not allowed to bind to service Intent
            e.printStackTrace();
        }
    }

    /**
     * Sets the search provider that is responsible for returning results for the
     * search query.
     */
    public void setSearchResultProvider(SearchResultProvider searchResultProvider) {
        if (mProvider != searchResultProvider) {
            mProvider = searchResultProvider;
            onSetSearchResultProvider();
        }
    }

    /**
     * Sets an item selection listener for the results.
     *
     * @param listener The item selection listener to be invoked when an item in
     *        the search results is selected.
     */
    public void setOnItemViewSelectedListener(OnItemViewSelectedListener listener) {
        mOnItemViewSelectedListener = listener;
    }

    /**
     * Sets an item clicked listener for the results.
     *
     * @param listener The item clicked listener to be invoked when an item in
     *        the search results is clicked.
     */
    public void setOnItemViewClickedListener(OnItemViewClickedListener listener) {
        if (listener != mOnItemViewClickedListener) {
            mOnItemViewClickedListener = listener;
            if (mRowsSupportFragment != null) {
                mRowsSupportFragment.setOnItemViewClickedListener(mOnItemViewClickedListener);
            }
        }
    }

    /**
     * Sets the title string to be be shown in an empty search bar. The title
     * may be placed in a call-to-action, such as "Search <i>title</i>" or
     * "Speak to search <i>title</i>".
     */
    public void setTitle(String title) {
        mTitle = title;
        if (null != mSearchBar) {
            mSearchBar.setTitle(title);
        }
    }

    /**
     * Returns the title set in the search bar.
     */
    public String getTitle() {
        if (null != mSearchBar) {
            return mSearchBar.getTitle();
        }
        return null;
    }

    /**
     * Sets the badge drawable that will be shown inside the search bar next to
     * the title.
     */
    public void setBadgeDrawable(Drawable drawable) {
        mBadgeDrawable = drawable;
        if (null != mSearchBar) {
            mSearchBar.setBadgeDrawable(drawable);
        }
    }

    /**
     * Returns the badge drawable in the search bar.
     */
    public Drawable getBadgeDrawable() {
        if (null != mSearchBar) {
            return mSearchBar.getBadgeDrawable();
        }
        return null;
    }

    /**
     * Sets background color of not-listening state search orb.
     *
     * @param colors SearchOrbView.Colors.
     */
    public void setSearchAffordanceColors(SearchOrbView.Colors colors) {
        if (mSearchBar != null) {
            mSearchBar.setSearchAffordanceColors(colors);
        }
    }

    /**
     * Sets background color of listening state search orb.
     *
     * @param colors SearchOrbView.Colors.
     */
    public void setSearchAffordanceColorsInListening(SearchOrbView.Colors colors) {
        if (mSearchBar != null) {
            mSearchBar.setSearchAffordanceColorsInListening(colors);
        }
    }

    /**
     * Displays the completions shown by the IME. An application may provide
     * a list of query completions that the system will show in the IME.
     *
     * @param completions A list of completions to show in the IME. Setting to
     *        null or empty will clear the list.
     */
    public void displayCompletions(List<String> completions) {
        mSearchBar.displayCompletions(completions);
    }

    /**
     * Displays the completions shown by the IME. An application may provide
     * a list of query completions that the system will show in the IME.
     *
     * @param completions A list of completions to show in the IME. Setting to
     *        null or empty will clear the list.
     */
    public void displayCompletions(CompletionInfo[] completions) {
        mSearchBar.displayCompletions(completions);
    }

    /**
     * Sets this callback to have the fragment pass speech recognition requests
     * to the activity rather than using a SpeechRecognizer object.
     * @deprecated Launching voice recognition activity is no longer supported. App should declare
     *             android.permission.RECORD_AUDIO in AndroidManifest file.
     */
    @Deprecated
    public void setSpeechRecognitionCallback(SpeechRecognitionCallback callback) {
        mSpeechRecognitionCallback = callback;
        if (mSearchBar != null) {
            mSearchBar.setSpeechRecognitionCallback(mSpeechRecognitionCallback);
        }
        if (callback != null) {
            releaseRecognizer();
        }
    }

    /**
     * Sets the text of the search query and optionally submits the query. Either
     * {@link SearchResultProvider#onQueryTextChange onQueryTextChange} or
     * {@link SearchResultProvider#onQueryTextSubmit onQueryTextSubmit} will be
     * called on the provider if it is set.
     *
     * @param query The search query to set.
     * @param submit Whether to submit the query.
     */
    public void setSearchQuery(String query, boolean submit) {
        if (DEBUG) Log.v(TAG, "setSearchQuery " + query + " submit " + submit);
        if (query == null) {
            return;
        }
        mExternalQuery = new ExternalQuery(query, submit);
        applyExternalQuery();
        if (mAutoStartRecognition) {
            mAutoStartRecognition = false;
            mHandler.removeCallbacks(mStartRecognitionRunnable);
        }
    }

    /**
     * Sets the text of the search query based on the {@link RecognizerIntent#EXTRA_RESULTS} in
     * the given intent, and optionally submit the query.  If more than one result is present
     * in the results list, the first will be used.
     *
     * @param intent Intent received from a speech recognition service.
     * @param submit Whether to submit the query.
     */
    public void setSearchQuery(Intent intent, boolean submit) {
        ArrayList<String> matches = intent.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (matches != null && matches.size() > 0) {
            setSearchQuery(matches.get(0), submit);
        }
    }

    /**
     * Returns an intent that can be used to request speech recognition.
     * Built from the base {@link RecognizerIntent#ACTION_RECOGNIZE_SPEECH} plus
     * extras:
     *
     * <ul>
     * <li>{@link RecognizerIntent#EXTRA_LANGUAGE_MODEL} set to
     * {@link RecognizerIntent#LANGUAGE_MODEL_FREE_FORM}</li>
     * <li>{@link RecognizerIntent#EXTRA_PARTIAL_RESULTS} set to true</li>
     * <li>{@link RecognizerIntent#EXTRA_PROMPT} set to the search bar hint text</li>
     * </ul>
     *
     * For handling the intent returned from the service, see
     * {@link #setSearchQuery(Intent, boolean)}.
     */
    public Intent getRecognizerIntent() {
        Intent recognizerIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        if (mSearchBar != null && mSearchBar.getHint() != null) {
            recognizerIntent.putExtra(RecognizerIntent.EXTRA_PROMPT, mSearchBar.getHint());
        }
        recognizerIntent.putExtra(EXTRA_LEANBACK_BADGE_PRESENT, mBadgeDrawable != null);
        return recognizerIntent;
    }

    public void onSearchSettingsClicked() {
        // NOP
    }

    public void focusOnSearchField() {
        // MOD: the on-screen keyboard is the entry point (the text field stays reachable with UP for other IMEs)
        if (mSearchKeyboard != null) {
            setSearchKeyboardVisible(true);
            mSearchKeyboard.requestFocus();
            return;
        }
        mSearchTextEditor.requestFocus(); // MOD: focus on search field
    }

    protected String getSearchBarText() {
        return mSearchTextEditor.getText().toString();
    }

    /**
     * Select rows container after query submit<br/>
     * May helps with "hide kbd on back properly"
     *
     * @return true when the results took focus
     */
    protected boolean focusOnResults() {
        if (mRowsSupportFragment == null || mRowsSupportFragment.getVerticalGridView() == null
                || !hasResultRows()) {
            return false;
        }

        VerticalGridView grid = mRowsSupportFragment.getVerticalGridView();
        if (grid.getChildCount() == 0) {
            // MOD: the rows were just set and have no views yet: take focus once they are laid out
            grid.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                    v.removeOnLayoutChangeListener(this);
                    if ((mStatus & QUERY_COMPLETE) != 0) {
                        focusOnResults();
                    }
                }
            });
            return false;
        }

        // MOD: hide kbd on back properly
        if (grid.requestFocus()) {
            // MOD: auto focus once per submit, so result rows that load later never take focus back
            mStatus &= ~(RESULTS_CHANGED | QUERY_COMPLETE);
            return true;
        }

        return false;
    }

    protected void selectAllText() {
        if (mSearchTextEditor != null) {
            mSearchTextEditor.selectAll();
        }
    }

    protected void setKeyboardAutoShowEnabled(boolean enable) {
        // Show/Hide kbd on activity first launch
        if (getActivity() != null) {
            // NOTE: You should set 'unspecified' instead of 'visible' to fix 'keyboard popup in the player' bug.
            getActivity().getWindow().setSoftInputMode(enable ? WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED : WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        }
        mIsKeyboardAutoShowEnabled = enable;
    }

    protected void setKeyboardFixEnabled(boolean enable) {
        mIsKeyboardFixEnabled = enable;
    }

    protected void setTypingCorrectionDisabled(boolean disable) {
        mIsTypingCorrectionDisabled = disable;
    }

    protected void showListening() {
        if (mSpeechOrbView != null) {
            mSpeechOrbView.showListening();
        }
    }

    protected void showNotListening() {
        if (mSpeechOrbView != null) {
            mSpeechOrbView.showNotListening();
        }

        //if (mSearchTextEditor != null) {
        //    // Hide "Speak to search" when not listening
        //    mSearchTextEditor.setHint("");
        //}
    }

    private void onSetSearchResultProvider() {
        mHandler.removeCallbacks(mSetSearchResultProvider);
        mHandler.post(mSetSearchResultProvider);
    }

    void retrieveResults(String searchQuery) {
        if (DEBUG) Log.v(TAG, "retrieveResults " + searchQuery);
        // MOD: typing a new query brings the suggestions back in place of the results
        if (mResultsShown && !TextUtils.equals(searchQuery, mResultsQuery)) {
            setResultsShown(false);
        }
        // The search bar reports its text a moment later: the text of the submitted query must not cancel
        // the move to the results (e.g. after choosing a suggestion)
        if (mProvider.onQueryTextChange(searchQuery) && !TextUtils.equals(searchQuery, mResultsQuery)) {
            mStatus &= ~QUERY_COMPLETE;
        }
    }

    protected void submitQuery(String query) {
        if (query == null) {
            return;
        }

        queryComplete();
        // MOD: the keyboard hides once the results take focus (see onSearchFocusChanged), not here
        mResultsQuery = query;
        setResultsShown(true);
        if (null != mProvider) {
            mProvider.onQueryTextSubmit(query);
        }
    }

    void queryComplete() {
        if (DEBUG) Log.v(TAG, "queryComplete");
        mStatus |= QUERY_COMPLETE;
        focusOnResults();
    }

    void updateSearchBarVisibility() {
        int position = mRowsSupportFragment != null ? mRowsSupportFragment.getSelectedPosition() : -1;
        try {
            mSearchBar.setVisibility(position <=0 || mResultAdapter == null
                    || mResultAdapter.size() == 0 ? View.VISIBLE : View.GONE);
        } catch (NullPointerException e) {
            // Fatal Exception: java.lang.NullPointerException
            // Attempt to invoke interface method 'void android.view.autofill.IAutoFillManager.addClient(android.view.autofill
            // .IAutoFillManagerClient, android.content.ComponentName, int, com.android.internal.os.IResultReceiver)' on a null object reference
            e.printStackTrace();
        }
    }

    void updateSearchBarNextFocusId() {
        if (mSearchBar == null || mResultAdapter == null) {
            return;
        }
        final int viewId = (mResultAdapter.size() == 0 || mRowsSupportFragment == null
                || mRowsSupportFragment.getVerticalGridView() == null)
                        ? 0 : mRowsSupportFragment.getVerticalGridView().getId();
        
        mSearchBar.setNextFocusDownId(viewId);
    }

    void updateFocus() {
        if (mResultAdapter != null && mResultAdapter.size() > 0
                && mRowsSupportFragment != null && mRowsSupportFragment.getAdapter() == mResultAdapter) {
            focusOnResults();
        } else {
            // MOD: Comment to fix moving focus to voice button when activity started
            //mSearchBar.requestFocus();
        }
    }

    void releaseAdapter() {
        if (mResultAdapter != null) {
            mResultAdapter.unregisterObserver(mAdapterObserver);
            mResultAdapter = null;
        }
    }

    void executePendingQuery() {
        if (null != mPendingQuery && null != mResultAdapter) {
            String query = mPendingQuery;
            mPendingQuery = null;
            retrieveResults(query);
        }
    }

    private void applyExternalQuery() {
        if (mExternalQuery == null || mSearchBar == null) {
            return;
        }
        mSearchBar.setSearchQuery(mExternalQuery.mQuery);
        if (mExternalQuery.mSubmit) {
            submitQuery(mExternalQuery.mQuery);
        }
        mExternalQuery = null;
    }

    private void readArguments(Bundle args) {
        if (null == args) {
            return;
        }
        if (args.containsKey(ARG_QUERY)) {
            setSearchQuery(args.getString(ARG_QUERY));
        }

        if (args.containsKey(ARG_TITLE)) {
            setTitle(args.getString(ARG_TITLE));
        }
    }

    private void setSearchQuery(String query) {
        mSearchBar.setSearchQuery(query);
    }

    protected void stopSpeechService() {
        // NOP
    }

    static class ExternalQuery {
        String mQuery;
        boolean mSubmit;

        ExternalQuery(String query, boolean submit) {
            mQuery = query;
            mSubmit = submit;
        }
    }
}
