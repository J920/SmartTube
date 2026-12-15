package com.liskovsoft.smartyoutubetv2.tv.ui.browse.settings;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.leanback.widget.VerticalGridView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.OnItemViewClickedListener;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.Row;
import androidx.leanback.widget.RowPresenter;
import androidx.leanback.widget.FocusHighlight;
import androidx.leanback.widget.VerticalGridPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.utils.SimpleEditDialog;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.SettingsCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.SettingsSection;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.UriBackgroundManager;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.fragments.GridFragment;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

import java.util.ArrayList;
import java.util.List;

public class SettingsGridFragment extends GridFragment implements SettingsSection {
    private static final String TAG = SettingsGridFragment.class.getSimpleName();
    private ArrayObjectAdapter mSettingsAdapter;
    private BrowsePresenter mMainPresenter;
    private UriBackgroundManager mBackgroundManager;
    private final List<SettingsGroup> mPendingUpdates = new ArrayList<>();
    private View mDetailsPanel;
    // MOD: details views, looked up once (showDetails runs on every focus move)
    private ImageView mDetailsIcon;
    private TextView mDetailsTitle;
    private TextView mDetailsDescription;
    private View mDetailsDivider;
    private final Rect mRowRect = new Rect();

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mMainPresenter = BrowsePresenter.instance(getContext());
        mBackgroundManager = ((LeanbackActivity) getActivity()).getBackgroundManager();

        setupAdapter();
        setupEventListeners();
        applyPendingUpdates();

        if (getMainFragmentAdapter().getFragmentHost() != null) {
            getMainFragmentAdapter().getFragmentHost().notifyDataReady(getMainFragmentAdapter());
        }
    }

    @Override
    protected void showOrHideTitle() {
        // NOP. Always show Browse fragment title
    }

    private void applyPendingUpdates() {
        for (SettingsGroup group : mPendingUpdates) {
            update(group);
        }

        mPendingUpdates.clear();
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // MOD: YouTube TV like settings: the details of the focused section on the right of the list
        if (ViewUtil.isCardFocusRingEnabled(getContext()) && view instanceof ViewGroup) {
            mDetailsPanel = LayoutInflater.from(view.getContext()).inflate(R.layout.settings_details_panel, (ViewGroup) view, false);
            ((ViewGroup) view).addView(mDetailsPanel);
            mDetailsPanel.setVisibility(View.INVISIBLE);
            mDetailsIcon = mDetailsPanel.findViewById(R.id.settings_details_icon);
            mDetailsTitle = mDetailsPanel.findViewById(R.id.settings_details_title);
            mDetailsDescription = mDetailsPanel.findViewById(R.id.settings_details_description);
            mDetailsDivider = mDetailsPanel.findViewById(R.id.settings_details_divider);
            view.post(this::positionDetailsPanel);
            // The section slides in and its margin animates with the rail: follow the list.
            // One listener on the root is enough: the grid and row layouts reach the root too.
            view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> positionDetailsPanel());
            View grid = view.findViewById(R.id.browse_grid);
            if (grid != null) {
                // The list column sits on the reading start side: right in Arabic (the leanback grid itself
                // always lays its single column out from the left)
                if (grid.getLayoutParams() instanceof android.widget.FrameLayout.LayoutParams) {
                    android.widget.FrameLayout.LayoutParams lp = (android.widget.FrameLayout.LayoutParams) grid.getLayoutParams();
                    lp.width = grid.getPaddingLeft() + grid.getPaddingRight()
                            + getResources().getDimensionPixelSize(R.dimen.settings_row_width);
                    lp.gravity = android.view.Gravity.START;
                    grid.setLayoutParams(lp);
                }
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mDetailsPanel = null;
        mDetailsIcon = null;
        mDetailsTitle = null;
        mDetailsDescription = null;
        mDetailsDivider = null;
    }

    /**
     * Puts the panel on the side the list leaves free. The list sits on the left also in RTL (leanback grid),
     * so the panel is placed from the real position of the rows, in absolute coordinates.
     */
    private void positionDetailsPanel() {
        if (mDetailsPanel == null || getView() == null) {
            return;
        }

        VerticalGridView grid = getView().findViewById(R.id.browse_grid);
        View row = grid != null && grid.getChildCount() > 0 ? grid.getChildAt(0) : null;
        if (row == null || row.getWidth() == 0) {
            return; // MOD: the root layout listener calls again once the first row is laid out
        }

        // Layout positions: not moved by the slide-in animation of the section
        ViewGroup root = (ViewGroup) mDetailsPanel.getParent();
        mRowRect.set(0, 0, row.getWidth(), row.getHeight());
        root.offsetDescendantRectToMyCoords(row, mRowRect);
        int rootWidth = root.getWidth();
        int rowLeft = mRowRect.left;
        int rowRight = mRowRect.right;
        int gap = getResources().getDimensionPixelSize(R.dimen.settings_details_gap);
        boolean listOnLeft = rowLeft + row.getWidth() / 2 < rootWidth / 2;

        android.widget.FrameLayout.LayoutParams dividerLp = (android.widget.FrameLayout.LayoutParams) mDetailsDivider.getLayoutParams();
        int dividerGravity = listOnLeft ? android.view.Gravity.LEFT : android.view.Gravity.RIGHT;
        if (dividerLp.gravity != dividerGravity) {
            dividerLp.gravity = dividerGravity;
            mDetailsDivider.setLayoutParams(dividerLp);
        }

        int left = listOnLeft ? rowRight + gap : 0;
        int right = listOnLeft ? 0 : rootWidth - rowLeft + gap;
        if (mDetailsPanel.getPaddingLeft() != left || mDetailsPanel.getPaddingRight() != right) {
            mDetailsPanel.setPadding(left, 0, right, 0);
        }
    }

    private void showDetails(SettingsItem item) {
        if (mDetailsPanel == null || item == null) {
            return;
        }

        if (item.imageResId > 0) {
            mDetailsIcon.setImageResource(item.imageResId); // skips the decode when the icon is the same
            mDetailsIcon.setVisibility(View.VISIBLE);
        } else {
            mDetailsIcon.setVisibility(View.INVISIBLE);
        }
        mDetailsTitle.setText(item.title);
        mDetailsDescription.setText(item.description);
        mDetailsDescription.setVisibility(item.description != null ? View.VISIBLE : View.GONE);

        // MOD: instant swap like YouTube TV (a fade here restarted on every D-pad move)
        if (mDetailsPanel.getVisibility() != View.VISIBLE) {
            // The first rows can be laid out by the grid alone (fixed size grid, no root layout pass),
            // so place the panel once here, when the first row is selected
            positionDetailsPanel();
            mDetailsPanel.setVisibility(View.VISIBLE);
        }
    }

    private void setupEventListeners() {
        setOnItemViewClickedListener(new ItemViewClickedListener());
        setOnItemViewSelectedListener((itemViewHolder, item, rowViewHolder, row) -> {
            if (item instanceof SettingsItem) {
                showDetails((SettingsItem) item);
            }
        });
    }

    private void setupAdapter() {
        VerticalGridPresenter presenter;
        if (ViewUtil.isCardFocusRingEnabled(getContext())) {
            // MOD: YouTube TV like settings: one column of rows, no zoom, no shadow
            int rowSpacing = getResources().getDimensionPixelSize(R.dimen.settings_row_spacing);
            presenter = new VerticalGridPresenter(FocusHighlight.ZOOM_FACTOR_NONE, false) {
                @Override
                protected void initializeGridViewHolder(ViewHolder vh) {
                    super.initializeGridViewHolder(vh);
                    vh.getGridView().setVerticalSpacing(rowSpacing);
                    ViewUtil.disableItemAnimations(vh.getGridView());
                }
            };
            presenter.setShadowEnabled(false);
            presenter.setNumberOfColumns(1);
        } else {
            presenter = new VerticalGridPresenter(ViewUtil.FOCUS_ZOOM_FACTOR, ViewUtil.FOCUS_DIMMER_ENABLED);
            ViewUtil.applyCardStyle(getContext(), presenter);
            presenter.setNumberOfColumns(GridFragmentHelper.getMaxColsNum(getContext(), R.dimen.settings_card_width));
        }
        setGridPresenter(presenter);

        if (mSettingsAdapter == null) {
            SettingsCardPresenter gridPresenter = new SettingsCardPresenter();
            mSettingsAdapter = new ArrayObjectAdapter(gridPresenter);
            setAdapter(mSettingsAdapter);
        }
    }

    @Override
    public void clear() {
        if (mSettingsAdapter != null) {
            mSettingsAdapter.clear();
        }
    }

    @Override
    public boolean isEmpty() {
        if (mSettingsAdapter == null) {
            return mPendingUpdates.isEmpty();
        }

        return mSettingsAdapter.size() == 0;
    }

    @Override
    public void update(SettingsGroup group) {
        if (mSettingsAdapter == null) {
            mPendingUpdates.add(group);
            return;
        }

        // Always clear (continuation not supported)
        clear();

        if (group != null) {
            for (SettingsItem item : group.getItems()) {
                mSettingsAdapter.add(item);
            }
        }
    }

    private GeneralData getGeneralData() {
        return GeneralData.instance(getContext());
    }

    private final class ItemViewClickedListener implements OnItemViewClickedListener {
        @Override
        public void onItemClicked(Presenter.ViewHolder itemViewHolder, Object item,
                                  RowPresenter.ViewHolder rowViewHolder, Row row) {

            if (item instanceof SettingsItem) {
                String password = getGeneralData().getSettingsPassword();

                if (password == null) {
                    ((SettingsItem) item).onClick.run();
                } else {
                    SimpleEditDialog.showPassword(
                            getContext(),
                            getContext().getString(R.string.enter_settings_password),
                            null,
                            newValue -> {
                                if (Utils.passwordMatch(password, newValue)) {
                                    ((SettingsItem) item).onClick.run();
                                    return true;
                                }
                                return false;
                            });
                }

                // Close PIP inside Settings section
                //if (PlaybackPresenter.instance(getContext()).isInPipMode()) {
                //    PlaybackPresenter.instance(getContext()).forceFinish();
                //}
            } else {
                Toast.makeText(getContext(), item.toString(), Toast.LENGTH_SHORT).show();
            }
        }
    }
}
