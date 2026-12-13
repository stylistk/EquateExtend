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
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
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
import com.stylistk.equateextend.ResourceArrayParser;
import com.stylistk.equateextend.math.MathFunctions;
import com.stylistk.equateextend.math.TrigFunctions;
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
	// Category order as edited by dragging.  Applied to the calculator on OK.
	private final List<String> mCategoryOrder = new ArrayList<>();
	// Header rows in on-screen order, used to find the drop target.
	private final List<LinearLayout> mCategoryRowList = new ArrayList<>();
	// Expansion survives a rebuild after a drag reorder.
	private final Map<String, Boolean> mSavedExpanded = new LinkedHashMap<>();
	// Whether the fx page is shown on the unit strip.
	private boolean mFxEnabled;
	// Whether the Trig page is shown on the unit strip.
	private boolean mTrigEnabled;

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
		mFxEnabled = prefs.getBoolean(MathFunctions.PREF_FX_ENABLED, true);
		mTrigEnabled = prefs.getBoolean(TrigFunctions.PREF_TRIG_ENABLED, true);
		buildCategoryOrder(prefs);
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

	/**
	 * Fill mCategoryOrder from the saved page order, then any missing unit
	 * type, and finally every math page so they are always listed.
	 */
	private void buildCategoryOrder(SharedPreferences prefs) {
		List<String> unitKeys = mUnitTypeList.getAllKeys();
		mCategoryOrder.clear();
		String raw = prefs.getString(MathFunctions.PREF_PAGE_ORDER, null);
		if (raw != null) {
			for (String key : raw.split(",")) {
				if (MathFunctions.isMathPageKey(key)) {
					if (!mCategoryOrder.contains(key)) mCategoryOrder.add(key);
				} else if (unitKeys.contains(key) && !mCategoryOrder.contains(key)) {
					mCategoryOrder.add(key);
				}
			}
		}
		for (String key : unitKeys)
			if (!mCategoryOrder.contains(key)) mCategoryOrder.add(key);
		// Fresh install: the math pages lead the strip, trig ahead of fx.
		// With a saved order, a missing page slots in ahead of fx.
		if (!mCategoryOrder.contains(TrigFunctions.TRIG_PAGE_KEY)) {
			if (raw == null) {
				mCategoryOrder.add(0, TrigFunctions.TRIG_PAGE_KEY);
			} else {
				int fx = mCategoryOrder.indexOf(MathFunctions.FX_PAGE_KEY);
				if (fx >= 0) mCategoryOrder.add(fx, TrigFunctions.TRIG_PAGE_KEY);
				else mCategoryOrder.add(TrigFunctions.TRIG_PAGE_KEY);
			}
		}
		if (!mCategoryOrder.contains(MathFunctions.FX_PAGE_KEY)) {
			if (raw == null) {
				int trig = mCategoryOrder.indexOf(TrigFunctions.TRIG_PAGE_KEY);
				mCategoryOrder.add(trig + 1, MathFunctions.FX_PAGE_KEY);
			} else {
				mCategoryOrder.add(MathFunctions.FX_PAGE_KEY);
			}
		}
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
		// No right padding: the scrolling list reaches the dialog edge so its
		// indicator sits there.  The list content keeps its own right inset.
		outer.setPadding(dp(16), dp(24), 0, dp(24));

		// Search row: magnifier + live search field + select/deselect toggle
		LinearLayout searchRow = new LinearLayout(mContext);
		searchRow.setOrientation(LinearLayout.HORIZONTAL);
		searchRow.setGravity(Gravity.CENTER_VERTICAL);
		// The outer layout has no right padding (the list needs the edge), so
		// the search row keeps its own: the toggle icons stay 24dp in.
		searchRow.setPadding(0, 0, dp(16), 0);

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
		mSelectToggleBtn.setPadding(dp(8), dp(4), dp(4), dp(4));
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
		ViewUtils.applyThinScrollbar(scrollView, mContext, ViewUtils.DIALOG_SCROLLBAR_COLOR, ViewUtils.DIALOG_SCROLLBAR_WIDTH_DP);
		scrollView.setScrollbarFadingEnabled(true);
		mRoot = new LinearLayout(mContext);
		mRoot.setOrientation(LinearLayout.VERTICAL);
		// The 16dp right inset the rows used to get from the outer layout
		// now lives here, so the indicator can reach the dialog edge.
		mRoot.setPadding(0, 0, dp(16), 0);
		scrollView.addView(mRoot);
		outer.addView(scrollView);

		builder.setView(outer);

		builder.setPositiveButton(android.R.string.ok, (dialog, which) -> {
			// Save the page order (unit types plus fx) and apply the unit-only
			// order before the selection so setOrdered() rebuilds it in place.
			List<String> unitOrder = new ArrayList<>();
			StringBuilder pageOrder = new StringBuilder();
			for (String key : mCategoryOrder) {
				if (pageOrder.length() > 0) pageOrder.append(',');
				pageOrder.append(key);
				if (!MathFunctions.isMathPageKey(key)) unitOrder.add(key);
			}
			PreferenceManager.getDefaultSharedPreferences(mContext).edit()
					  .putString(MathFunctions.PREF_PAGE_ORDER, pageOrder.toString())
					  .putBoolean(MathFunctions.PREF_FX_ENABLED, mFxEnabled)
					  .putBoolean(TrigFunctions.PREF_TRIG_ENABLED, mTrigEnabled)
					  .apply();
			mUnitTypeList.setFullOrder(unitOrder);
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
		StyleHelper.applyDialog(mAlertDialog);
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
		// Bound the list so it scrolls under a pinned search row.
		ViewUtils.capScrollableHeight(scrollView, 0.6f);
	}

	private void buildContent() {
		// Remember expansion so a rebuild after a drag reorder keeps it.
		if (!mCategoryExpanded.isEmpty()) mSavedExpanded.putAll(mCategoryExpanded);
		mRoot.removeAllViews();
		mCategoryHeaders.clear();
		mCategoryChevrons.clear();
		mCategoryExpanded.clear();
		mCategoryContainers.clear();
		mCategoryCheckboxes.clear();
		mCategoryRows.clear();
		mCategoryRowList.clear();
		mUnitRows.clear();

		for (String typeKey : new ArrayList<>(mCategoryOrder)) {
			if (MathFunctions.isMathPageKey(typeKey)) {
				buildMathRow(typeKey);
				continue;
			}
			UnitType unitType = mUnitTypeList.get(typeKey);
			// The strip stays short ("Fuel Eco"); this list has room for the
			// full name ("Fuel Economy").
			String typeName = ResourceArrayParser.getLongNameFromTabName(
					  unitType.getUnitTypeName(), mContext.getResources());
			final String fKey = typeKey;

			LinearLayout categoryRow = new LinearLayout(mContext);
			categoryRow.setOrientation(LinearLayout.HORIZONTAL);
			categoryRow.setGravity(Gravity.CENTER_VERTICAL);
			categoryRow.setPadding(0, dp(10), 0, dp(4));

			// Drag handle at the leading edge.  Only the grip drags; a tap
			// anywhere else still expands or collapses the category, so the
			// list keeps scrolling normally.
			TextView grip = new TextView(mContext);
			grip.setText("\u283F");
			grip.setTextSize(20);
			grip.setTextColor(0xFF444444);
			grip.setPadding(dp(6), 0, dp(10), 0);
			grip.setContentDescription("Reorder " + typeName);
			categoryRow.addView(grip);

			CheckBox catCheckbox = new CheckBox(mContext);
			catCheckbox.setButtonTintList(ColorStateList.valueOf(Color.BLACK));
			boolean disabled = mDisabledCategories.contains(typeKey);
			catCheckbox.setChecked(!disabled);
			catCheckbox.setPadding(0, 0, dp(8), 0);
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
			mCategoryHeaders.put(typeKey, header);
			mCategoryChevrons.put(typeKey, chevron);
			mRoot.addView(categoryRow);
			mCategoryRowList.add(categoryRow);

			boolean expanded = Boolean.TRUE.equals(mSavedExpanded.get(typeKey));
			mCategoryExpanded.put(typeKey, expanded);
			chevron.setRotation(expanded ? 0f : 180f);

			// Collapsible, read-only list of this category's units.  Rows are
			// built lazily when the category is expanded so the dialog opens fast.
			LinearLayout unitContainer = new LinearLayout(mContext);
			unitContainer.setOrientation(LinearLayout.VERTICAL);
			// Left indent is set in populateCategory() so the unit names line
			// up exactly with this category's header text.
			unitContainer.setPadding(0, 0, 0, dp(4));
			unitContainer.setVisibility(expanded ? View.VISIBLE : View.GONE);
			mCategoryContainers.put(typeKey, unitContainer);
			mRoot.addView(unitContainer);
			// Populate after layout so the unit rows can line up with the
			// header's real left edge, exactly like an expansion by tap.
			if (expanded) unitContainer.post(() -> populateCategory(typeKey, unitContainer));

			attachGripDrag(grip, categoryRow, typeKey);
		}
		// Rows are created after applyDialog(), so the Edge style has not seen
		// them yet: walk the rebuilt tree once more to square their checkboxes.
		StyleHelper.applyTree(mRoot);
	}

	/**
	 * Math pages are not unit types: each has a grip, a show/hide checkbox, a
	 * title and a chevron that reveals the keys it offers.
	 */
	private void buildMathRow(final String pageKey) {
		final String title = MathFunctions.getPageLongTitle(pageKey);
		LinearLayout row = new LinearLayout(mContext);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setPadding(0, dp(10), 0, dp(4));

		TextView grip = new TextView(mContext);
		grip.setText("\u283F");
		grip.setTextSize(20);
		grip.setTextColor(0xFF444444);
		grip.setPadding(dp(6), 0, dp(10), 0);
		grip.setContentDescription("Reorder " + title);
		row.addView(grip);

		CheckBox cb = new CheckBox(mContext);
		cb.setButtonTintList(ColorStateList.valueOf(Color.BLACK));
		cb.setChecked(isMathPageEnabled(pageKey));
		cb.setPadding(0, 0, dp(8), 0);
		cb.setOnCheckedChangeListener(
				  (buttonView, isChecked) -> setMathPageEnabled(pageKey, isChecked));
		row.addView(cb);
		// Also tracked here so select/deselect all reaches math pages too.
		mCategoryCheckboxes.put(pageKey, cb);

		TextView header = new TextView(mContext);
		header.setText(title);
		header.setTextSize(18);
		header.setTypeface(null, Typeface.BOLD);
		header.setTextColor(Color.BLACK);
		header.setLayoutParams(new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
		row.addView(header);

		ImageView chevron = new ImageView(mContext);
		chevron.setImageResource(R.drawable.ic_chevron_up);
		chevron.setColorFilter(Color.BLACK, android.graphics.PorterDuff.Mode.SRC_IN);
		chevron.setPadding(dp(4), dp(4), dp(4), dp(4));
		row.addView(chevron);

		row.setOnClickListener(v -> toggleCategory(pageKey));

		mRoot.addView(row);
		mCategoryRowList.add(row);
		mCategoryRows.put(pageKey, row);
		mCategoryHeaders.put(pageKey, header);
		mCategoryChevrons.put(pageKey, chevron);

		boolean expanded = Boolean.TRUE.equals(mSavedExpanded.get(pageKey));
		mCategoryExpanded.put(pageKey, expanded);
		chevron.setRotation(expanded ? 0f : 180f);

		LinearLayout container = new LinearLayout(mContext);
		container.setOrientation(LinearLayout.VERTICAL);
		container.setPadding(0, 0, 0, dp(4));
		container.setVisibility(expanded ? View.VISIBLE : View.GONE);
		mCategoryContainers.put(pageKey, container);
		mRoot.addView(container);
		if (expanded) container.post(() -> populateCategory(pageKey, container));

		attachGripDrag(grip, row, pageKey);
	}

	private boolean isMathPageEnabled(String pageKey) {
		return TrigFunctions.TRIG_PAGE_KEY.equals(pageKey) ? mTrigEnabled : mFxEnabled;
	}

	private void setMathPageEnabled(String pageKey, boolean enabled) {
		if (TrigFunctions.TRIG_PAGE_KEY.equals(pageKey)) mTrigEnabled = enabled;
		else mFxEnabled = enabled;
	}

	/** Let the braille grip drag its category header to a new position. */
	private void attachGripDrag(final TextView grip, final LinearLayout row,
								final String typeKey) {
		grip.setOnTouchListener(new View.OnTouchListener() {
			private int dragIndex;
			private float downY;
			private ArrayList<Float> baseY;

			private void captureBaseY() {
				baseY = new ArrayList<>(mCategoryRowList.size());
				for (LinearLayout r : mCategoryRowList) {
					int[] loc = new int[2];
					r.getLocationOnScreen(loc);
					baseY.add((float) loc[1] + r.getHeight() / 2f);
				}
			}

			@Override
			public boolean onTouch(View v, MotionEvent event) {
				switch (event.getActionMasked()) {
					case MotionEvent.ACTION_DOWN:
						dragIndex = mCategoryOrder.indexOf(typeKey);
						downY = event.getRawY();
						captureBaseY();
						v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
						row.setAlpha(0.6f);
						row.setTranslationY(0f);
						ViewUtils.disallowAncestorIntercept(v, true);
						return true;
					case MotionEvent.ACTION_MOVE:
						if (dragIndex < 0) return true;
						row.setTranslationY(event.getRawY() - downY);
						return true;
					case MotionEvent.ACTION_UP:
					case MotionEvent.ACTION_CANCEL:
						ViewUtils.disallowAncestorIntercept(v, false);
						row.setAlpha(1f);
						row.setTranslationY(0f);
						if (dragIndex >= 0 && event.getActionMasked() == MotionEvent.ACTION_UP) {
							int target = indexOfRowAtY(baseY, event.getRawY());
							if (target < 0) target = 0;
							if (target >= mCategoryOrder.size()) target = mCategoryOrder.size() - 1;
							if (target != dragIndex) {
								String key = mCategoryOrder.remove(dragIndex);
								mCategoryOrder.add(target, key);
								buildContent();
							}
						}
						return true;
				}
				return false;
			}
		});
	}

	private static int indexOfRowAtY(ArrayList<Float> baseY, float rawY) {
		int best = -1;
		float bestDist = Float.MAX_VALUE;
		for (int i = 0; i < baseY.size(); i++) {
			float dist = Math.abs(rawY - baseY.get(i));
			if (dist < bestDist) {
				bestDist = dist;
				best = i;
			}
		}
		return best;
	}

	/** Build the read-only unit rows for one category the first time it opens. */
	private void populateCategory(String typeKey, LinearLayout container) {
		if (mUnitRows.containsKey(typeKey)) return;
		// Line the rows up with the category header text.
		TextView header = mCategoryHeaders.get(typeKey);
		int indent = header != null && header.getLeft() > 0 ? header.getLeft() : dp(40);
		container.setPadding(indent, 0, 0, dp(4));
		List<UnitRow> rows = new ArrayList<>();
		if (MathFunctions.isMathPageKey(typeKey)) {
			populateMathRows(typeKey, rows, container);
			mUnitRows.put(typeKey, rows);
			StyleHelper.applyTree(container);
			return;
		}
		UnitType unitType = mUnitTypeList.get(typeKey);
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
		StyleHelper.applyTree(container);
	}

	/**
	 * Read-only list of a math page's functions, with the symbol on the right
	 * like a unit abbreviation.  fx keeps its saved key order; trig is fixed.
	 */
	private void populateMathRows(String pageKey, List<UnitRow> rows, LinearLayout container) {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(mContext);
		List<MathFunctions.Fn> order = new ArrayList<>();
		if (MathFunctions.FX_PAGE_KEY.equals(pageKey)) {
			String raw = prefs.getString(MathFunctions.PREF_FX_ORDER, null);
			if (raw != null) {
				for (String id : raw.split(",")) {
					MathFunctions.Fn fn = MathFunctions.getById(id);
					if (fn != null && !containsFn(order, fn.id)) order.add(fn);
				}
			}
		}
		for (MathFunctions.Fn fn : getMathCatalog(pageKey))
			if (!containsFn(order, fn.id)) order.add(fn);

		for (MathFunctions.Fn fn : order) {
			LinearLayout row = new LinearLayout(mContext);
			row.setOrientation(LinearLayout.HORIZONTAL);
			row.setGravity(Gravity.CENTER_VERTICAL);
			row.setPadding(0, dp(4), dp(6), dp(4));

			TextView nameText = new TextView(mContext);
			nameText.setText(fn.name);
			nameText.setTextColor(Color.BLACK);
			nameText.setTextSize(17);
			nameText.setLayoutParams(new LinearLayout.LayoutParams(
					0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
			row.addView(nameText);

			TextView symbolText = new TextView(mContext);
			symbolText.setText(fn.label);
			symbolText.setTextColor(0xFF444444);
			symbolText.setTextSize(15);
			symbolText.setGravity(Gravity.END);
			symbolText.setPadding(0, 0, dp(6), 0);
			row.addView(symbolText);

			container.addView(row);
			rows.add(new UnitRow(row, (fn.name + " " + fn.label).toLowerCase()));
		}
	}

	/** The function catalog behind a math page key. */
	private static List<MathFunctions.Fn> getMathCatalog(String pageKey) {
		return TrigFunctions.TRIG_PAGE_KEY.equals(pageKey)
				  ? TrigFunctions.getCatalog() : MathFunctions.getCatalog();
	}

	private static boolean containsFn(List<MathFunctions.Fn> list, String id) {
		for (MathFunctions.Fn fn : list)
			if (fn.id.equals(id)) return true;
		return false;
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

	private boolean isCategoryEnabled(String key) {
		if (MathFunctions.isMathPageKey(key)) return isMathPageEnabled(key);
		return !mDisabledCategories.contains(key);
	}

	private boolean allCategoriesDisabled() {
		for (String key : mCategoryOrder) if (isCategoryEnabled(key)) return false;
		return !mCategoryOrder.isEmpty();
	}

	private void toggleSelectAll() {
		// Math and trig pages are checkboxes here as well, so they take part.
		boolean enable = allCategoriesDisabled();
		mSyncing = true;
		for (String key : mCategoryOrder) {
			if (MathFunctions.isMathPageKey(key)) {
				setMathPageEnabled(key, enable);
			} else if (enable) {
				mDisabledCategories.remove(key);
			} else {
				mDisabledCategories.add(key);
			}
			CheckBox box = mCategoryCheckboxes.get(key);
			if (box != null) box.setChecked(enable);
		}
		mSyncing = false;
		for (String key : mCategoryContainers.keySet()) updateCategoryVisibility(key);
		updateSelectToggleIcon();
	}

	private void updateSelectToggleIcon() {
		if (allCategoriesDisabled()) {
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
		if (MathFunctions.isMathPageKey(typeKey)) {
			for (MathFunctions.Fn fn : getMathCatalog(typeKey))
				if ((fn.name + " " + fn.label).toLowerCase().contains(query)) return true;
			return false;
		}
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
