package com.stylistk.equateextend.view;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.preference.PreferenceManager;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ImageSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.stylistk.equateextend.Calculator;
import com.stylistk.equateextend.CurrencyHelper;
import com.stylistk.equateextend.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Price comparison dialog: enter a price and an amount for each product and
 * see the price per unit, ranked cheapest first.  All rows compare in one
 * dimension, because a price per kg and a price per litre cannot be ranked
 * against each other.
 */
public class PricePerUnitDialogBuilder {
	private static final String PREF_DIMENSION = "price_compare_dimension";

	private final Context mContext;
	private final String mCode;
	private final SharedPreferences mPrefs;

	private String mDimension = "Count";
	private TextView mDimensionChip;
	private LinearLayout mRowsContainer;
	private LinearLayout mResultLines;
	private View mScroll;
	private final List<Row> mRows = new ArrayList<>();
	// Plain-text results for the SHARE button.
	private final StringBuilder mSummary = new StringBuilder();

	// CLEAR turns into UNDO until the next edit.
	private Button mActionButton;
	private boolean mCanUndo;
	private boolean mRestoring;
	// Suppresses the content-driven refit while CLEAR/UNDO rebuilds rows.
	private boolean mBatching;
	private List<RowState> mUndoRows = new ArrayList<>();
	private String mUndoDimension;
	// State at open, so CLEAR undoes this session's changes and stays inert
	// when nothing changed.
	private final String mInitialDimension;

	private static class RowState {
		final String price;
		final String amount;
		final int unitIndex;
		final String currencyCode;

		RowState(String price, String amount, int unitIndex, String currencyCode) {
			this.price = price;
			this.amount = amount;
			this.unitIndex = unitIndex;
			this.currencyCode = currencyCode;
		}
	}

	private static class UnitDef {
		final String name;
		final double toBase;

		UnitDef(String name, double toBase) {
			this.name = name;
			this.toBase = toBase;
		}
	}

	private static class Row {
		final LinearLayout view;
		final TextView label;
		final EditText price;
		final EditText amount;
		final TextView unitLabel;
		final TextView currencyLabel;
		String currencyCode;
		int unitIndex;
		boolean hadContent;

		Row(LinearLayout view, TextView label, EditText price, EditText amount,
			 TextView unitLabel, TextView currencyLabel) {
			this.view = view;
			this.label = label;
			this.price = price;
			this.amount = amount;
			this.unitLabel = unitLabel;
			this.currencyLabel = currencyLabel;
		}
	}

	public PricePerUnitDialogBuilder(Context context) {
		mContext = context;
		mCode = CurrencyHelper.getHomeCode(context);
		mPrefs = PreferenceManager.getDefaultSharedPreferences(context);
		String saved = mPrefs.getString(PREF_DIMENSION, null);
		for (String dimension : DIMENSIONS) {
			if (dimension.equals(saved)) {
				mDimension = dimension;
				break;
			}
		}
		mInitialDimension = mDimension;
	}

	private static final String[] DIMENSIONS = {
			"Count", "Weight", "Volume", "Length", "Area"
	};

	/** Units per dimension, each with its factor to the display base unit. */
	private static List<UnitDef> unitsFor(String dimension) {
		List<UnitDef> units = new ArrayList<>();
		switch (dimension) {
			case "Weight":
				units.add(new UnitDef("g", 0.001));
				units.add(new UnitDef("kg", 1));
				units.add(new UnitDef("oz", 0.028349523125));
				units.add(new UnitDef("lb", 0.45359237));
				break;
			case "Volume":
				units.add(new UnitDef("mL", 0.001));
				units.add(new UnitDef("L", 1));
				units.add(new UnitDef("fl oz", 0.0295735295625));
				units.add(new UnitDef("cup", 0.2365882365));
				units.add(new UnitDef("gal", 3.785411784));
				break;
			case "Length":
				units.add(new UnitDef("mm", 0.001));
				units.add(new UnitDef("cm", 0.01));
				units.add(new UnitDef("m", 1));
				units.add(new UnitDef("in", 0.0254));
				units.add(new UnitDef("ft", 0.3048));
				units.add(new UnitDef("yd", 0.9144));
				units.add(new UnitDef("km", 1000));
				units.add(new UnitDef("mi", 1609.344));
				break;
			case "Area":
				units.add(new UnitDef("cm\u00B2", 0.0001));
				units.add(new UnitDef("m\u00B2", 1));
				units.add(new UnitDef("in\u00B2", 0.00064516));
				units.add(new UnitDef("ft\u00B2", 0.09290304));
				units.add(new UnitDef("acre", 4046.8564224));
				break;
			default: // Count
				units.add(new UnitDef("each", 1));
				units.add(new UnitDef("dozen", 12));
				break;
		}
		return units;
	}

	private static String baseLabel(String dimension) {
		switch (dimension) {
			case "Weight": return "kg";
			case "Volume": return "L";
			case "Length": return "m";
			case "Area": return "m\u00B2";
			default: return "item";
		}
	}

	/** Build and show the dialog. */
	public void show() {
		AlertDialog.Builder builder = new AlertDialog.Builder(mContext, R.style.AppTheme_Dialog);
		builder.setCustomTitle(buildTitleRow());

		LinearLayout root = new LinearLayout(mContext);
		root.setOrientation(LinearLayout.VERTICAL);
		root.setPadding(dp(24), dp(4), dp(24), dp(8));

		TextView hint = new TextView(mContext);
		hint.setText("Enter a price, amount, and unit for each product.");
		hint.setTextColor(0xFF444444);
		hint.setTextSize(13);
		hint.setPadding(0, 0, 0, dp(6));
		root.addView(hint);

		mRowsContainer = new LinearLayout(mContext);
		mRowsContainer.setOrientation(LinearLayout.VERTICAL);
		root.addView(mRowsContainer);
		addRow();
		addRow();

		// Rows still appear and disappear on their own, but an explicit
		// button means nobody has to discover that.
		LinearLayout addButtonRow = new LinearLayout(mContext);
		addButtonRow.setOrientation(LinearLayout.HORIZONTAL);
		addButtonRow.setGravity(Gravity.END);
		addButtonRow.setPadding(0, dp(4), 0, 0);
		TextView addButton = new TextView(mContext);
		addButton.setText("+ Add item");
		addButton.setTextSize(15);
		addButton.setTextColor(Color.BLACK);
		addButton.setPadding(dp(10), dp(6), dp(10), dp(6));
		addButton.setOnClickListener(v -> {
			addRow();
			recalc();
		});
		addButtonRow.addView(addButton);
		root.addView(addButtonRow);

		View divider = new View(mContext);
		divider.setBackgroundColor(0x33000000);
		LinearLayout.LayoutParams dividerParams =
				new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
		dividerParams.topMargin = dp(10);
		dividerParams.bottomMargin = dp(8);
		root.addView(divider, dividerParams);

		mResultLines = new LinearLayout(mContext);
		mResultLines.setOrientation(LinearLayout.VERTICAL);
		root.addView(mResultLines);

		ScrollView scroll = new ScrollView(mContext);
		scroll.addView(root);
		ViewUtils.applyThinScrollbar(scroll, mContext,
				ViewUtils.DIALOG_SCROLLBAR_COLOR, ViewUtils.DIALOG_SCROLLBAR_WIDTH_DP);
		scroll.setScrollbarFadingEnabled(true);
		mScroll = scroll;
		builder.setView(scroll);
		builder.setPositiveButton("Done", null);
		builder.setNegativeButton("CLEAR", null);
		builder.setNeutralButton("SHARE", null);

		AlertDialog dialog = builder.show();
		StyleHelper.applyDialog(dialog);
		Button done = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
		if (done != null) done.setTextColor(Color.BLACK);
		mActionButton = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
		if (mActionButton != null) {
			mActionButton.setTextColor(Color.BLACK);
			mActionButton.setOnClickListener(v -> onClearOrUndo());
		}
		Button share = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
		if (share != null) {
			share.setTextColor(Color.BLACK);
			share.setText("");
			share.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_share, 0, 0, 0);
			share.setContentDescription("Share");
			share.setOnClickListener(v -> shareSummary());
		}
		ViewUtils.putNeutralButtonAtLeft(dialog);

		applyDimension();
		sizeDialog(dialog, scroll);
	}

	// ------------------------------------------------------------- clear/undo

	private void onClearOrUndo() {
		mBatching = true;
		if (mCanUndo) {
			mRestoring = true;
			restoreRows();
			mRestoring = false;
			setCanUndo(false);
		} else {
			// Nothing entered and nothing changed: CLEAR stays inert.
			if (!hasChangesToClear()) {
				mBatching = false;
				return;
			}
			snapshotRows();
			mRestoring = true;
			clearRows();
			mRestoring = false;
			setCanUndo(true);
		}
		mBatching = false;
		recalc();
	}

	/** Whether CLEAR would actually change anything. */
	private boolean hasChangesToClear() {
		if (!mDimension.equals(mInitialDimension)) return true;
		if (mRows.size() != 2) return true;
		for (Row row : mRows) {
			if (!text(row.price).isEmpty()) return true;
			if (!text(row.amount).isEmpty()) return true;
			if (row.unitIndex != 0) return true;
			if (!row.currencyCode.equals(mCode)) return true;
		}
		return false;
	}

	private void setCanUndo(boolean canUndo) {
		mCanUndo = canUndo;
		if (mActionButton != null) mActionButton.setText(canUndo ? "UNDO" : "CLEAR");
	}

	private void snapshotRows() {
		mUndoDimension = mDimension;
		mUndoRows = new ArrayList<>();
		for (Row row : mRows)
			mUndoRows.add(new RowState(text(row.price), text(row.amount), row.unitIndex,
					row.currencyCode));
	}

	private void clearRows() {
		setDimension(mInitialDimension);
		mRowsContainer.removeAllViews();
		mRows.clear();
		addRow();
		addRow();
	}

	private void restoreRows() {
		if (mUndoDimension != null) setDimension(mUndoDimension);
		mRowsContainer.removeAllViews();
		mRows.clear();
		for (RowState state : mUndoRows) {
			addRow();
			Row row = mRows.get(mRows.size() - 1);
			row.unitIndex = state.unitIndex;
			row.unitLabel.setText(unitLabel(row));
			row.currencyCode = state.currencyCode;
			row.currencyLabel.setText(currencyLabel(row));
			row.price.setText(state.price);
			row.amount.setText(state.amount);
		}
		if (mRows.isEmpty()) addRow();
	}

	/** Switch the active dimension and redraw its chip, without recalculating. */
	private void setDimension(String dimension) {
		if (dimension == null || dimension.equals(mDimension)) return;
		mDimension = dimension;
		mPrefs.edit().putString(PREF_DIMENSION, mDimension).apply();
		updateDimensionChip();
	}

	private View buildTitleRow() {
		LinearLayout row = new LinearLayout(mContext);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);

		TextView title = ViewUtils.createDialogHeader(mContext, "Compare Prices");
		row.addView(title, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

		// Icon only: the dropdown list carries the names.
		mDimensionChip = new TextView(mContext);
		mDimensionChip.setTextSize(16);
		mDimensionChip.setTextColor(Color.BLACK);
		mDimensionChip.setMinWidth(0);
		mDimensionChip.setMinimumWidth(0);
		mDimensionChip.setGravity(Gravity.CENTER);
		mDimensionChip.setTypeface(null, Typeface.BOLD);
		mDimensionChip.setPadding(dp(4), dp(8), dp(14), dp(6));
		mDimensionChip.setBackground(null);
		mDimensionChip.setContentDescription("Unit type");
		mDimensionChip.setOnClickListener(v -> showDimensionPicker());
		LinearLayout.LayoutParams chipParams =
				new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
						LinearLayout.LayoutParams.WRAP_CONTENT);
		chipParams.rightMargin = dp(8);
		row.addView(mDimensionChip, chipParams);
		updateDimensionChip();
		return row;
	}

	/** Redraw the corner button with just the active dimension's icon. */
	private void updateDimensionChip() {
		if (mDimensionChip == null) return;
		Drawable icon = ContextCompat.getDrawable(mContext, dimensionIcon(mDimension));
		if (icon != null) {
			icon = icon.mutate();
			icon.setTint(Color.BLACK);
			int size = dp(20);
			icon.setBounds(0, 0, size, size);
		}
		mDimensionChip.setText(" \u25BE");
		mDimensionChip.setCompoundDrawables(icon, null, null, null);
		mDimensionChip.setContentDescription(mDimension);
	}

	private void showDimensionPicker() {
		int selected = 0;
		for (int i = 0; i < DIMENSIONS.length; i++)
			if (DIMENSIONS[i].equals(mDimension)) selected = i;
		// Left-aligned rows keep the leading icons in a column, and the list
		// is centred under the unit type button.
		ViewUtils.showDropdown(mDimensionChip, dimensionItems(), selected,
				ViewUtils.DROPDOWN_CENTER, index -> {
			mDimension = DIMENSIONS[index];
			mPrefs.edit().putString(PREF_DIMENSION, mDimension).apply();
			updateDimensionChip();
			// Unit indexes belong to the old dimension, so drop any undo.
			mUndoRows = new ArrayList<>();
			setCanUndo(false);
			applyDimension();
		});
	}

	/** The dimension entries with a small icon in front of each name. */
	private CharSequence[] dimensionItems() {
		CharSequence[] items = new CharSequence[DIMENSIONS.length];
		int color = ThemeHelper.isLight(mContext) ? Color.BLACK : Color.WHITE;
		for (int i = 0; i < DIMENSIONS.length; i++) {
			SpannableString text = new SpannableString("  " + DIMENSIONS[i]);
			Drawable icon = ContextCompat.getDrawable(mContext, dimensionIcon(DIMENSIONS[i]));
			if (icon != null) {
				icon = icon.mutate();
				icon.setTint(color);
				// Keep the icon inside the text line, or every row grows
				// taller and the list starts scrolling for no reason.
				int size = dp(14);
				icon.setBounds(0, 0, size, size);
				text.setSpan(new ImageSpan(icon, ImageSpan.ALIGN_CENTER), 0, 1,
						Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
			}
			items[i] = text;
		}
		return items;
	}

	private int dimensionIcon(String dimension) {
		switch (dimension) {
			case "Weight": return R.drawable.ic_dim_weight;
			case "Volume": return R.drawable.ic_dim_volume;
			case "Length": return R.drawable.ic_dim_length;
			case "Area": return R.drawable.ic_dim_area;
			default: return R.drawable.ic_dim_count;
		}
	}

	/** Push the current dimension's unit list into every row. */
	private void applyDimension() {
		for (Row row : mRows) {
			row.unitIndex = 0;
			row.unitLabel.setText(unitLabel(row));
		}
		recalc();
	}

	/**
	 * The input-side name of a unit.  "each" reads badly between a price and
	 * an amount, so the entry rows say "count"; the results keep "each".
	 */
	private String inputUnitName(String name) {
		return mDimension.equals("Count") && name.equals("each") ? "count" : name;
	}

	private String unitLabel(Row row) {
		List<UnitDef> units = unitsFor(mDimension);
		int index = Math.max(0, Math.min(row.unitIndex, units.size() - 1));
		return inputUnitName(units.get(index).name) + " \u25BE";
	}

	private void showUnitPicker(Row row) {
		List<UnitDef> units = unitsFor(mDimension);
		String[] names = new String[units.size()];
		for (int i = 0; i < units.size(); i++) names[i] = inputUnitName(units.get(i).name);
		ViewUtils.showDropdown(row.unitLabel, names, row.unitIndex, index -> {
			row.unitIndex = index;
			row.unitLabel.setText(unitLabel(row));
			recalc();
		});
	}

	/** Currency shown on a row: its symbol (or code) plus a dropdown chevron. */
	private String currencyLabel(Row row) {
		return CurrencyHelper.symbolFor(row.currencyCode) + " \u25BE";
	}

	/**
	 * Item A's currency is the currency of every result, following the same
	 * rule as item A's unit.  Even an empty A keeps that role.
	 */
	private String primaryCurrency() {
		if (mRows.isEmpty()) return mCode;
		String code = mRows.get(0).currencyCode;
		return code == null ? mCode : code;
	}

	private void showCurrencyPicker(Row row) {
		final List<String> codes = CurrencyHelper.getCurrencyCodes(mContext);
		if (codes.isEmpty()) return;
		String[] items = new String[codes.size()];
		int selected = 0;
		for (int i = 0; i < codes.size(); i++) {
			items[i] = CurrencyHelper.labelFor(codes.get(i));
			if (codes.get(i).equals(row.currencyCode)) selected = i;
		}
		ViewUtils.showDropdown(row.currencyLabel, items, selected, index -> {
			String code = codes.get(index);
			boolean changed = !code.equals(row.currencyCode);
			row.currencyCode = code;
			row.currencyLabel.setText(currencyLabel(row));
			if (changed && !code.equals(mCode)) {
				// A rate for this currency may be missing or stale.  The
				// updater reports its own success or "no internet" failure.
				Calculator.getCalculator(mContext.getApplicationContext())
						.refreshAllDynamicUnits(true);
			}
			recalc();
		});
	}

	private void addRow() {
		LinearLayout line = new LinearLayout(mContext);
		line.setOrientation(LinearLayout.HORIZONTAL);
		line.setGravity(Gravity.CENTER_VERTICAL);
		line.setPadding(0, dp(3), 0, dp(3));

		TextView label = new TextView(mContext);
		label.setText((char) ('A' + mRows.size()) + ".");
		label.setTextColor(0xFF444444);
		label.setTextSize(15);
		label.setPadding(0, 0, dp(4), 0);
		line.addView(label);

		// Each item may be priced in its own currency; the results convert
		// to item A's currency.  Show the symbol, or the code when it has no
		// glyph, plus a chevron for the dropdown.
		TextView currency = new TextView(mContext);
		currency.setTextSize(14);
		currency.setTextColor(Color.BLACK);
		currency.setGravity(Gravity.CENTER);
		currency.setPadding(dp(8), dp(4), dp(6), dp(4));
		currency.setBackground(currencyButtonBackground());
		LinearLayout.LayoutParams currencyParams = new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		currencyParams.rightMargin = dp(6);
		line.addView(currency, currencyParams);

		EditText price = searchField("Price");
		// Price stays the wider field: a 6-digit price with a decimal still
		// fits, while Amount gets enough to show its hint and a few digits.
		LinearLayout.LayoutParams priceParams = new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f);
		priceParams.rightMargin = dp(2);
		line.addView(price, priceParams);

		// A thin rule separates the two entries without reading as a slash.
		View divider = new View(mContext);
		divider.setBackgroundColor(0x33000000);
		LinearLayout.LayoutParams dividerParams =
				new LinearLayout.LayoutParams(dp(1), dp(18));
		dividerParams.leftMargin = dp(6);
		dividerParams.rightMargin = dp(6);
		dividerParams.gravity = Gravity.CENTER_VERTICAL;
		line.addView(divider, dividerParams);

		EditText amount = searchField("Amount");
		amount.setGravity(Gravity.END);
		// An even share with Price: at 0.8 the "Amount" hint was clipped.
		LinearLayout.LayoutParams amountParams = new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
		amountParams.leftMargin = dp(2);
		line.addView(amount, amountParams);

		// Plain text + chevron; the longest unit is "dozen", which must fit
		// on one line with the chevron.
		TextView unit = new TextView(mContext);
		unit.setTextSize(14);
		unit.setTextColor(Color.BLACK);
		unit.setSingleLine(true);
		unit.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
		// No right padding: the text sits as close to the edge as the result
		// values below it.
		unit.setPadding(dp(4), dp(8), 0, dp(6));
		unit.setBackground(null);
		// Five characters ("count", "dozen", "fl oz") plus the chevron and
		// a little padding: no wider than the longest unit needs.
		LinearLayout.LayoutParams unitParams = new LinearLayout.LayoutParams(
				dp(58), ViewGroup.LayoutParams.WRAP_CONTENT);
		unitParams.leftMargin = dp(6);
		line.addView(unit, unitParams);

		final Row row = new Row(line, label, price, amount, unit, currency);
		row.currencyCode = mCode;
		currency.setText(currencyLabel(row));
		currency.setOnClickListener(v -> showCurrencyPicker(row));
		unit.setText(unitLabel(row));
		unit.setOnClickListener(v -> showUnitPicker(row));

		mRows.add(row);
		mRowsContainer.addView(line);
	}

	private void onFieldChanged() {
		if (mRestoring) {
			recalc();
			return;
		}
		if (mCanUndo) setCanUndo(false);
		for (Row row : mRows) {
			if (!text(row.price).isEmpty() || !text(row.amount).isEmpty())
				row.hadContent = true;
		}
		pruneEmptyRows();
		if (!mRows.isEmpty()) {
			Row last = mRows.get(mRows.size() - 1);
			if (!text(last.price).isEmpty() && !text(last.amount).isEmpty()) addRow();
		}
		recalc();
	}

	/** Drop any row whose price and amount were both cleared, keeping one. */
	private void pruneEmptyRows() {
		for (int i = mRows.size() - 2; i >= 0; i--) {
			Row row = mRows.get(i);
			if (row.hadContent && text(row.price).isEmpty() && text(row.amount).isEmpty()) {
				mRows.remove(i);
				mRowsContainer.removeView(row.view);
			}
		}
		relabelRows();
	}

	private void relabelRows() {
		for (int i = 0; i < mRows.size(); i++) {
			mRows.get(i).label.setText((char) ('A' + i) + ".");
		}
	}

	private void recalc() {
		if (mResultLines == null) return;
		mResultLines.removeAllViews();
		mSummary.setLength(0);

		List<String> labels = new ArrayList<>();
		List<Double> values = new ArrayList<>();
		List<Row> sourceRows = new ArrayList<>();
		List<UnitDef> sourceUnits = new ArrayList<>();
		List<UnitDef> units = unitsFor(mDimension);

		String primary = primaryCurrency();
		List<Row> unconvertible = new ArrayList<>();
		for (int i = 0; i < mRows.size(); i++) {
			Row row = mRows.get(i);
			double price = priceOf(row.price);
			double amount = CurrencyHelper.parseQuantity(text(row.amount));
			if (price <= 0 || amount <= 0) continue;
			int index = Math.max(0, Math.min(row.unitIndex, units.size() - 1));
			double perBase = price / (amount * units.get(index).toBase);
			if (!row.currencyCode.equals(primary)) {
				if (!CurrencyHelper.canConvert(mContext, row.currencyCode, primary)) {
					// Never rank an unconverted amount as if it were 1:1.
					unconvertible.add(row);
					continue;
				}
				// Convert first, rank the converted value: rounding before
				// this point could flip two close results.
				perBase = CurrencyHelper.convert(mContext, perBase,
						row.currencyCode, primary);
			}
			labels.add(String.valueOf((char) ('A' + i)));
			values.add(perBase);
			sourceRows.add(row);
			sourceUnits.add(units.get(index));
		}

		if (values.size() < 2) {
			// Nothing to rank yet: one quiet line per product, showing its
			// unit, or its price per unit once both fields are filled.
			// Always read in item A's unit, even while only its own unit
			// button is being changed.
			int aIndex = mRows.isEmpty() ? 0
					: Math.max(0, Math.min(mRows.get(0).unitIndex, units.size() - 1));
			UnitDef displayUnit = units.get(aIndex);
			for (int i = 0; i < mRows.size(); i++) {
				Row row = mRows.get(i);
				int index = Math.max(0, Math.min(row.unitIndex, units.size() - 1));
				UnitDef unit = units.get(index);
				double price = priceOf(row.price);
				double amount = CurrencyHelper.parseQuantity(text(row.amount));
				String value;
				if (price > 0 && amount > 0) {
					double perBase = price / (amount * unit.toBase);
					if (!row.currencyCode.equals(primary)) {
						if (!CurrencyHelper.canConvert(mContext,
								row.currencyCode, primary)) {
							value = "no " + primary + " rate";
						} else {
							perBase = CurrencyHelper.convert(mContext, perBase,
									row.currencyCode, primary);
							value = CurrencyHelper.formatPerUnit(primary,
									perBase * displayUnit.toBase)
									+ " / " + displayUnit.name;
						}
					} else {
						value = CurrencyHelper.formatPerUnit(primary,
								perBase * displayUnit.toBase)
								+ " / " + displayUnit.name;
					}
				} else {
					value = "~ / " + displayUnit.name;
				}

				LinearLayout line = new LinearLayout(mContext);
				line.setOrientation(LinearLayout.HORIZONTAL);
				line.setPadding(0, dp(3), 0, dp(3));

				TextView left = new TextView(mContext);
				left.setText(String.valueOf((char) ('A' + i)) + ".");
				left.setTextColor(0xFF444444);
				left.setTextSize(15);

				TextView right = new TextView(mContext);
				right.setText(value);
				right.setTextColor(0xFF444444);
				right.setTextSize(15);
				right.setGravity(Gravity.END);

				line.addView(left);
				line.addView(right, new LinearLayout.LayoutParams(
						0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
				mResultLines.addView(line);
			}
			if (mScroll != null && !mBatching) ViewUtils.refitScrollContent(mScroll, 0.8f);
			return;
		}

		// Cheapest first.
		List<Integer> ranked = new ArrayList<>();
		for (int i = 0; i < values.size(); i++) ranked.add(i);
		Collections.sort(ranked, (a, b) -> Double.compare(values.get(a), values.get(b)));

		double best = values.get(ranked.get(0));
		// Two products at the same price are equally cheapest, so neither
		// gets a "+0%" that implies it lost.
		boolean hasTie = false;
		if (ranked.size() > 1 && best > 0) {
			hasTie = (values.get(ranked.get(1)) - best) / best * 100 < 0.5;
		}
		// Show every result in item A's unit, so the list reads consistently.
		int displayIndex = 0;
		if (!mRows.isEmpty()) {
			displayIndex = Math.max(0, Math.min(mRows.get(0).unitIndex, units.size() - 1));
		}
		UnitDef display = units.get(displayIndex);
		for (int rank = 0; rank < ranked.size(); rank++) {
			int index = ranked.get(rank);
			double more = best > 0 ? (values.get(index) - best) / best * 100 : 0;
			boolean tied = more < 0.5;
			String suffix;
			if (tied) {
				suffix = hasTie ? "(\u00B10%)" : "(cheapest)";
			} else {
				suffix = String.format(Locale.getDefault(), "(+%.0f%%)", more);
			}

			LinearLayout line = new LinearLayout(mContext);
			line.setOrientation(LinearLayout.HORIZONTAL);
			line.setPadding(0, dp(3), 0, dp(3));

			TextView left = new TextView(mContext);
			left.setText(labelWithSuffix(labels.get(index), suffix));
			left.setTextSize(16);
			left.setTextColor(Color.BLACK);

			TextView right = new TextView(mContext);
			right.setText(CurrencyHelper.formatPerUnit(primary,
					values.get(index) * display.toBase) + " / " + display.name);
			right.setTextSize(15);
			right.setTextColor(Color.BLACK);
			right.setGravity(Gravity.END);

			if (tied) {
				left.setTypeface(null, Typeface.BOLD);
				right.setTypeface(null, Typeface.BOLD);
			}

			line.addView(left, new LinearLayout.LayoutParams(
					0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
			line.addView(right);
			mResultLines.addView(line);

			// B: $90.00 / 5oz = $0.635 / g (cheapest)
			Row source = sourceRows.get(index);
			mSummary.append(labels.get(index)).append(": ")
					.append(CurrencyHelper.formatAmount(source.currencyCode,
							priceOf(source.price)))
					.append(" / ").append(text(source.amount))
					.append(sourceUnits.get(index).name)
					.append(" = ")
					.append(CurrencyHelper.formatPerUnit(primary,
							values.get(index) * display.toBase))
					.append(" / ").append(display.name)
					.append(' ').append(suffix).append('\n');
		}
		for (Row row : unconvertible) {
			String warning = (char) ('A' + mRows.indexOf(row))
					+ ".  no " + primary + " rate";
			TextView warn = new TextView(mContext);
			warn.setText(warning);
			warn.setTextColor(0xFFB26A00);
			warn.setTextSize(15);
			warn.setPadding(0, dp(3), 0, dp(3));
			mResultLines.addView(warn);
			mSummary.append(warning).append('\n');
		}
		if (mScroll != null && !mBatching) ViewUtils.refitScrollContent(mScroll, 0.8f);
	}

	private void shareSummary() {
		Intent send = new Intent(Intent.ACTION_SEND);
		send.setType("text/plain");
		send.putExtra(Intent.EXTRA_SUBJECT, "Prices Compared");
		send.putExtra(Intent.EXTRA_TEXT, "Prices Compared:\n" + mSummary);
		Intent chooser = Intent.createChooser(send, "Share");
		chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
		mContext.startActivity(chooser);
	}

	private CharSequence labelWithSuffix(String label, String suffix) {
		SpannableString text = new SpannableString(label + "  " + suffix);
		int start = label.length();
		text.setSpan(new StyleSpan(Typeface.ITALIC), start, text.length(),
				Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
		text.setSpan(new RelativeSizeSpan(0.82f), start, text.length(),
				Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
		return text;
	}

	private String text(EditText field) {
		return field.getText().toString().trim();
	}

	private double priceOf(EditText field) {
		return CurrencyHelper.parseAmount(mCode, text(field));
	}

	private EditText searchField(String hint) {
		EditText field = new EditText(mContext);
		field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
		field.setHint(hint);
		ViewUtils.styleSearchField(field, mContext);
		field.addTextChangedListener(new TextWatcher() {
			@Override
			public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

			@Override
			public void onTextChanged(CharSequence s, int start, int before, int count) {}

			@Override
			public void afterTextChanged(Editable s) {
				onFieldChanged();
			}
		});
		return field;
	}

	/**
	 * Keep a stable in-between dialog size and pin the Done button to the
	 * bottom.
	 */
	/**
	 * Comfortable vertical breathing room; grows with the content and only
	 * scrolls once it passes most of the screen.
	 */
	private void sizeDialog(AlertDialog dialog, View content) {
		ViewUtils.applyDialogSideMargin(dialog, mContext, 36);
		ViewUtils.fitDialogToContent(dialog, content, 0.8f);
	}

	private int dp(float value) {
		return ViewUtils.dpToPx(mContext, value);
	}

	/**
	 * Background for the currency dropdown: the brand amber.  The pressed
	 * state brightens in light mode and darkens in dark mode, so the
	 * highlight stays visible against either dialog background.  The shape
	 * follows the visual style, matching the dropdown list.
	 */
	private Drawable currencyButtonBackground() {
		int pressed = ThemeHelper.isLight(mContext) ? 0xFFFFD34D : 0xFFD99E00;
		StateListDrawable states = new StateListDrawable();
		states.addState(new int[]{android.R.attr.state_pressed}, buttonShape(pressed));
		states.addState(new int[]{}, buttonShape(StyleHelper.AMBER));
		return states;
	}

	/** Rounded pill in Material style, chamfered rectangle in Edge style. */
	private Drawable buttonShape(int color) {
		if (StyleHelper.isEdge(mContext)) return StyleHelper.chamfer(mContext, color, 12);
		GradientDrawable bg = new GradientDrawable();
		bg.setColor(color);
		bg.setCornerRadius(dp(100));
		return bg;
	}
}
