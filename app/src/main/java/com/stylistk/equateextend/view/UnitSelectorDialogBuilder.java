package com.stylistk.equateextend.view;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.preference.PreferenceManager;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.stylistk.equateextend.Calculator;
import com.stylistk.equateextend.R;
import com.stylistk.equateextend.unit.UnitType;
import com.stylistk.equateextend.unit.UnitTypeList;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dialog that lets the user enable/disable unit categories.
 * Category checkboxes toggle whole unit types on the main screen, the
 * chevrons expand a read-only unit list, the search bar stays pinned at the
 * top and filters live, and the top-right icon selects/deselects all.
 */
public class UnitSelectorDialogBuilder {
	private AlertDialog mAlertDialog;
	private final Context mContext;
	private final Calculator mCalc;
	private final UnitTypeList mUnitTypeList;
	private final Set<String> mDisabledCategories = new HashSet<>();
	private final Set<String> mInitialDisabled = new HashSet<>();
	private Runnable mOnCategoryChanged;
	private OnUnitSelectedListener mOnUnitSelected;
	private boolean mSyncing = false;

	/** Called when a unit row is tapped: dismiss and jump to that unit. */
	public interface OnUnitSelectedListener {
		void onUnitSelected(String typeKey, int unitPos);
	}

	private EditText mSearchBox;
	private ImageView mSelectToggleBtn;
	private ImageView mExpandToggleBtn;
	private LinearLayout mRoot;
	private String mCurrentQuery = "";
	private final Map<String, TextView> mCategoryHeaders = new LinkedHashMap<>();
	private final Map<String, ImageView> mCategoryChevrons = new LinkedHashMap<>();
	private final Map<String, Boolean> mCategoryExpanded = new LinkedHashMap<>();
	private final Map<String, LinearLayout> mCategoryContainers = new LinkedHashMap<>();
	private final Map<String, CheckBox> mCategoryCheckboxes = new LinkedHashMap<>();
	private final Map<String, LinearLayout> mCategoryRows = new LinkedHashMap<>();
	private final Map<String, List<UnitRow>> mUnitRows = new LinkedHashMap<>();

	private static class UnitRow {
		final View view;
		final String search;
		UnitRow(View view, String search) {
			this.view = view;
			this.search = search;
		}
	}

	public UnitSelectorDialogBuilder(Context context) {
		mContext = context;
		mCalc = Calculator.getCalculator(context.getApplicationContext());
		mUnitTypeList = mCalc.getUnitTypeList();

		// The real source of truth is the same preference the settings
		// "Displayed unit types" dialog uses, so both stay in sync.
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
		Set<String> selected = prefs.getStringSet(PrefKeys.UNIT_TYPE_PREF_KEY, null);
		if (selected != null) {
			for (String key : mUnitTypeList.getAllKeys()) {
				if (!selected.contains(key)) mDisabledCategories.add(key);
			}
		} else {
			Set<String> saved = prefs.getStringSet("unit_selector_disabled_cats", null);
			if (saved != null) mDisabledCategories.addAll(saved);
		}
		mInitialDisabled.addAll(mDisabledCategories);
	}

	/** Callback that runs whenever a category is toggled, to update the main screen live. */
	public void setOnCategoryChanged(Runnable callback) {
		mOnCategoryChanged = callback;
	}

	/** Callback that runs when a unit row is tapped. */
	public void setOnUnitSelected(OnUnitSelectedListener listener) {
		mOnUnitSelected = listener;
	}

	private int dp(float v) {
		return ViewUtils.dpToPx(mContext, v);
	}

	/**
	 * Build the unit selector dialog.
	 */
	public void buildDialog() {
		AlertDialog.Builder builder = new AlertDialog.Builder(mContext, R.style.AppTheme_Dialog);
		builder.setCancelable(true);

		LinearLayout outer = new LinearLayout(mContext);
		outer.setOrientation(LinearLayout.VERTICAL);
		outer.setPadding(dp(16), dp(24), dp(16), dp(24));

		// Search row: magnifier + live search field + select/deselect toggle
		LinearLayout searchRow = new LinearLayout(mContext);
		searchRow.setOrientation(LinearLayout.HORIZONTAL);
		searchRow.setGravity(Gravity.CENTER_VERTICAL);

		ImageView searchIcon = new ImageView(mContext);
		searchIcon.setImageResource(R.drawable.ic_search_white);
		searchIcon.setColorFilter(0xFF444444, android.graphics.PorterDuff.Mode.SRC_IN);
		searchIcon.setPadding(dp(4), dp(4), dp(4), dp(4));
		searchRow.addView(searchIcon);

		mSearchBox = new EditText(mContext);
		mSearchBox.setInputType(InputType.TYPE_CLASS_TEXT);
		mSearchBox.setHint(" " + mContext.getString(R.string.find_unit));
		ViewUtils.styleSearchField(mSearchBox, mContext);
		LinearLayout.LayoutParams searchParams =
				new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
		mSearchBox.setLayoutParams(searchParams);
		searchRow.addView(mSearchBox);

		mSelectToggleBtn = new ImageView(mContext);
		mSelectToggleBtn.setPadding(dp(8), dp(4), dp(8), dp(4));
		mSelectToggleBtn.setOnClickListener(v -> toggleSelectAll());

		// Expand/collapse all, using the familiar chevron pair.
		mExpandToggleBtn = new ImageView(mContext);
		mExpandToggleBtn.setImageResource(R.drawable.ic_chevron_up);
		mExpandToggleBtn.setColorFilter(Color.BLACK, android.graphics.PorterDuff.Mode.SRC_IN);
		mExpandToggleBtn.setPadding(dp(8), dp(4), dp(8), dp(4));
		mExpandToggleBtn.setOnClickListener(v -> toggleExpandAll());
		searchRow.addView(mExpandToggleBtn);
		searchRow.addView(mSelectToggleBtn);

		outer.addView(searchRow);

		// Scrollable category list
		ScrollView scrollView = new ScrollView(mContext);
		scrollView.setFillViewport(true);
		ViewUtils.applyThinScrollbar(scrollView, mContext, ViewUtils.SEARCH_LINE_COLOR, 1.25f);
		ViewUtils.applyFadeEdges(scrollView, mContext);
		mRoot = new LinearLayout(mContext);
		mRoot.setOrientation(LinearLayout.VERTICAL);
		scrollView.addView(mRoot);
		outer.addView(scrollView);

		builder.setView(outer);

		builder.setPositiveButton(android.R.string.ok, (dialog, which) -> {
			saveSelection();
			// Only now apply the selection to the main screen; toggles made
			// while the dialog was open stay pending until OK.
			if (mOnCategoryChanged != null) mOnCategoryChanged.run();
			else mCalc.setSelectedUnitTypes(getVisibleCategories());
			mAlertDialog.dismiss();
		});
		builder.setNegativeButton(android.R.string.cancel, (dialog, which) -> {
			// Nothing was applied live, so Cancel simply discards the changes.
			mAlertDialog.dismiss();
		});

		mAlertDialog = builder.create();
		mAlertDialog.show();
		ViewUtils.applyDialogSideMargin(mAlertDialog, mContext, 24);

		mSearchBox.addTextChangedListener(new TextWatcher() {
			@Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
			@Override public void onTextChanged(CharSequence s, int start, int before, int count) {
				filter(s.toString());
			}
			@Override public void afterTextChanged(Editable s) {}
		});

		updateSelectToggleIcon();
		buildContent();
		updateExpandToggleIcon();
	}

	private void buildContent() {
		mRoot.removeAllViews();
		mCategoryHeaders.clear();
		mCategoryChevrons.clear();
		mCategoryExpanded.clear();
		mCategoryContainers.clear();
		mCategoryCheckboxes.clear();
		mCategoryRows.clear();
		mUnitRows.clear();

		List<String> allKeys = mUnitTypeList.getAllKeys();
		for (int t = 0; t < allKeys.size(); t++) {
			String typeKey = allKeys.get(t);
			UnitType unitType = mUnitTypeList.get(typeKey);
			String typeName = unitType.getUnitTypeName();

			LinearLayout categoryRow = new LinearLayout(mContext);
			categoryRow.setOrientation(LinearLayout.HORIZONTAL);
			categoryRow.setGravity(Gravity.CENTER_VERTICAL);
			categoryRow.setPadding(0, dp(10), 0, dp(4));

			CheckBox catCheckbox = new CheckBox(mContext);
			catCheckbox.setButtonTintList(ColorStateList.valueOf(Color.BLACK));
			boolean disabled = mDisabledCategories.contains(typeKey);
			catCheckbox.setChecked(!disabled);
			catCheckbox.setPadding(0, 0, dp(8), 0);
			final String fKey = typeKey;
			catCheckbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
				if (mSyncing) return;
				if (isChecked) mDisabledCategories.remove(fKey);
				else mDisabledCategories.add(fKey);
				updateCategoryVisibility(fKey);
				updateSelectToggleIcon();
			});
			categoryRow.addView(catCheckbox);
			mCategoryCheckboxes.put(typeKey, catCheckbox);

			TextView header = new TextView(mContext);
			header.setText(typeName);
			header.setTextSize(18);
			header.setTypeface(null, Typeface.BOLD);
			header.setTextColor(Color.BLACK);
			LinearLayout.LayoutParams headerParams =
					new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
			headerParams.gravity = Gravity.CENTER_VERTICAL;
			header.setLayoutParams(headerParams);
			categoryRow.addView(header);

			ImageView chevron = new ImageView(mContext);
			chevron.setImageResource(R.drawable.ic_chevron_up);
			chevron.setColorFilter(Color.BLACK, android.graphics.PorterDuff.Mode.SRC_IN);
			chevron.setPadding(dp(4), dp(4), dp(4), dp(4));
			categoryRow.addView(chevron);

			categoryRow.setOnClickListener(v -> toggleCategory(fKey));
			mCategoryRows.put(typeKey, categoryRow);
			mCategoryExpanded.put(typeKey, true);
			mCategoryHeaders.put(typeKey, header);
			mCategoryChevrons.put(typeKey, chevron);
			mRoot.addView(categoryRow);

			// Collapsible, read-only list of this category's units.  Rows are
			// built lazily when the category is expanded so the dialog opens fast.
			LinearLayout unitContainer = new LinearLayout(mContext);
			unitContainer.setOrientation(LinearLayout.VERTICAL);
			// Left indent is set in populateCategory() so the unit names line
			// up exactly with this category's header text.
			unitContainer.setPadding(0, 0, 0, dp(4));
			unitContainer.setVisibility(View.GONE);
			mCategoryContainers.put(typeKey, unitContainer);
			mCategoryExpanded.put(typeKey, false);
			chevron.setRotation(180f);
			mRoot.addView(unitContainer);
		}
	}

	/** Build the read-only unit rows for one category the first time it opens. */
	private void populateCategory(String typeKey, LinearLayout container) {
		if (mUnitRows.containsKey(typeKey)) return;
		// Line the unit rows up with the category header text.
		TextView header = mCategoryHeaders.get(typeKey);
		int indent = header != null && header.getLeft() > 0 ? header.getLeft() : dp(40);
		container.setPadding(indent, 0, 0, dp(4));
		UnitType unitType = mUnitTypeList.get(typeKey);
		List<UnitRow> rows = new ArrayList<>();
		for (int u = 0; u < unitType.size(); u++) {
			com.stylistk.equateextend.unit.Unit unit = unitType.getUnitPosInUnitArray(u);
			if (unit.getAbbreviation().equals("")) continue;

			LinearLayout row = new LinearLayout(mContext);
			row.setOrientation(LinearLayout.HORIZONTAL);
			row.setGravity(Gravity.CENTER_VERTICAL);
			// Twice the previous vertical spacing between unit rows.  The right
			// padding keeps the abbreviation clear of the scroll bar.
			row.setPadding(0, dp(4), dp(6), dp(4));

			TextView nameText = new TextView(mContext);
			nameText.setText(unit.getLongName());
			nameText.setTextColor(Color.BLACK);
			nameText.setTextSize(17);
			nameText.setLayoutParams(new LinearLayout.LayoutParams(
					0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
			row.addView(nameText);

			TextView abbrevText = new TextView(mContext);
			abbrevText.setText(unit.getAbbreviation());
			abbrevText.setTextColor(0xFF444444);
			abbrevText.setTextSize(15);
			abbrevText.setGravity(Gravity.END);
			// Keep the scroll bar from drawing over the abbreviation.
			abbrevText.setPadding(0, 0, dp(6), 0);
			row.addView(abbrevText);

			final int unitPos = u;
			row.setOnClickListener(v -> {
				if (mOnUnitSelected != null) {
					mAlertDialog.dismiss();
					mOnUnitSelected.onUnitSelected(typeKey, unitPos);
				}
			});

			container.addView(row);
			rows.add(new UnitRow(row,
					(unit.getLongName() + " " + unit.getAbbreviation()).toLowerCase()));
		}
		mUnitRows.put(typeKey, rows);
	}

	private void toggleCategory(String typeKey) {
		boolean expanded = Boolean.TRUE.equals(mCategoryExpanded.get(typeKey));
		expanded = !expanded;
		mCategoryExpanded.put(typeKey, expanded);
		LinearLayout container = mCategoryContainers.get(typeKey);
		if (container != null) {
			if (expanded) populateCategory(typeKey, container);
			// Disabled categories can still be expanded for browsing; tapping
			// one of their units enables the category and jumps to it.
			container.setVisibility(expanded ? View.VISIBLE : View.GONE);
		}
		ImageView chevron = mCategoryChevrons.get(typeKey);
		if (chevron != null) chevron.setRotation(expanded ? 0f : 180f);
		applyFilterToCategory(typeKey, mCurrentQuery);
		updateExpandToggleIcon();
	}

	private void updateCategoryVisibility(String typeKey) {
		LinearLayout container = mCategoryContainers.get(typeKey);
		if (container != null) {
			boolean expanded = Boolean.TRUE.equals(mCategoryExpanded.get(typeKey));
			container.setVisibility(expanded ? View.VISIBLE : View.GONE);
		}
	}

	private void toggleExpandAll() {
		boolean allExpanded = true;
		for (String key : mCategoryHeaders.keySet()) {
			if (!Boolean.TRUE.equals(mCategoryExpanded.get(key))) {
				allExpanded = false;
				break;
			}
		}
		setAllExpanded(!allExpanded);
	}

	private void setAllExpanded(boolean expand) {
		for (String typeKey : mCategoryHeaders.keySet()) {
			mCategoryExpanded.put(typeKey, expand);
			LinearLayout container = mCategoryContainers.get(typeKey);
			if (container != null) {
				if (expand) populateCategory(typeKey, container);
				container.setVisibility(expand ? View.VISIBLE : View.GONE);
			}
			ImageView chevron = mCategoryChevrons.get(typeKey);
			if (chevron != null) chevron.setRotation(expand ? 0f : 180f);
		}
		for (String typeKey : mCategoryHeaders.keySet()) {
			applyFilterToCategory(typeKey, mCurrentQuery);
		}
		updateExpandToggleIcon();
	}

	private void updateExpandToggleIcon() {
		boolean allExpanded = true;
		for (String key : mCategoryHeaders.keySet()) {
			if (!Boolean.TRUE.equals(mCategoryExpanded.get(key))) {
				allExpanded = false;
				break;
			}
		}
		// Down chevron = expand all, up chevron = collapse all.
		mExpandToggleBtn.setRotation(allExpanded ? 0f : 180f);
	}

	private void toggleSelectAll() {
		List<String> allKeys = mUnitTypeList.getAllKeys();
		int numTypes = allKeys.size();
		if (mDisabledCategories.size() >= numTypes) {
			mDisabledCategories.clear();
		} else {
			mDisabledCategories.addAll(allKeys);
		}
		mSyncing = true;
		for (Map.Entry<String, CheckBox> entry : mCategoryCheckboxes.entrySet()) {
			boolean enabled = !mDisabledCategories.contains(entry.getKey());
			entry.getValue().setChecked(enabled);
		}
		mSyncing = false;
		for (String key : mCategoryContainers.keySet()) updateCategoryVisibility(key);
		updateSelectToggleIcon();
	}

	private void updateSelectToggleIcon() {
		int numTypes = mUnitTypeList.getAllKeys().size();
		if (mDisabledCategories.size() >= numTypes && numTypes > 0) {
			// Empty box: tapping selects every category.
			mSelectToggleBtn.setImageResource(R.drawable.ic_select_all);
			mSelectToggleBtn.setContentDescription(mContext.getString(R.string.unit_selector_select_all));
		} else {
			// Box with an X: tapping deselects every category.
			mSelectToggleBtn.setImageResource(R.drawable.ic_deselect_all);
			mSelectToggleBtn.setContentDescription(mContext.getString(R.string.unit_selector_deselect_all));
		}
		mSelectToggleBtn.setColorFilter(Color.BLACK, android.graphics.PorterDuff.Mode.SRC_IN);
	}

	private void notifyChanged() {
		if (mOnCategoryChanged != null) mOnCategoryChanged.run();
	}

	private void saveSelection() {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(mContext);
		Set<String> visible = getVisibleCategories();
		// Keep both the settings checklist and this dialog on the same value.
		prefs.edit()
				.putStringSet(PrefKeys.UNIT_TYPE_PREF_KEY, visible)
				.putStringSet("unit_selector_disabled_cats", mDisabledCategories)
				.apply();
	}

	public Set<String> getVisibleCategories() {
		Set<String> visible = new HashSet<>();
		for (String key : mUnitTypeList.getAllKeys()) {
			if (!mDisabledCategories.contains(key)) visible.add(key);
		}
		return visible;
	}

	/** Live search over unit names; category rows without a match are hidden. */
	private void filter(String query) {
		String q = query == null ? "" : query.trim().toLowerCase();
		boolean wasEmpty = mCurrentQuery.isEmpty();
		boolean nowEmpty = q.isEmpty();
		mCurrentQuery = q;
		// Typing expands every category; clearing the field returns to the
		// initial collapsed state.
		if (wasEmpty != nowEmpty) setAllExpanded(!nowEmpty);
		for (String typeKey : mCategoryHeaders.keySet()) {
			boolean show = mCurrentQuery.isEmpty()
					|| mCategoryHeaders.get(typeKey).getText().toString().toLowerCase()
							.contains(mCurrentQuery)
					|| categoryHasMatch(typeKey, mCurrentQuery);
			LinearLayout categoryRow = mCategoryRows.get(typeKey);
			if (categoryRow != null) categoryRow.setVisibility(show ? View.VISIBLE : View.GONE);
			LinearLayout container = mCategoryContainers.get(typeKey);
			if (!show && container != null) container.setVisibility(View.GONE);
			if (show) applyFilterToCategory(typeKey, mCurrentQuery);
		}
	}

	/** Cheap model-side check: does any unit in this category match the query? */
	private boolean categoryHasMatch(String typeKey, String query) {
		if (query.isEmpty()) return true;
		UnitType unitType = mUnitTypeList.get(typeKey);
		for (int u = 0; u < unitType.size(); u++) {
			com.stylistk.equateextend.unit.Unit unit = unitType.getUnitPosInUnitArray(u);
			if (unit.getAbbreviation().equals("")) continue;
			String text = (unit.getLongName() + " " + unit.getAbbreviation()).toLowerCase();
			if (text.contains(query)) return true;
		}
		return false;
	}

	/** Hide unit rows that don't match the query, and the category if it isn't expanded. */
	private void applyFilterToCategory(String typeKey, String query) {
		LinearLayout container = mCategoryContainers.get(typeKey);
		if (container == null) return;
		boolean expanded = Boolean.TRUE.equals(mCategoryExpanded.get(typeKey));
		List<UnitRow> rows = mUnitRows.get(typeKey);
		if (!expanded) {
			container.setVisibility(View.GONE);
			return;
		}
		boolean any = false;
		if (rows != null) {
			for (UnitRow row : rows) {
				boolean match = query.isEmpty() || row.search.contains(query);
				row.view.setVisibility(match ? View.VISIBLE : View.GONE);
				if (match) any = true;
			}
		}
		container.setVisibility(any ? View.VISIBLE : View.GONE);
	}
}
