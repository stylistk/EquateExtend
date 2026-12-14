package com.stylistk.equateextend.view;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.preference.PreferenceManager;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.Menu;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;

import com.stylistk.equateextend.CurrencyHelper;
import com.stylistk.equateextend.R;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bill splitter dialog with two swipeable pages:
 * <ul>
 *   <li><b>Even</b>: one subtotal, a number of people, tax and tip.</li>
 *   <li><b>Proportional</b>: one line per receipt item, each assigned to a
 *       person or shared, with tax and tip spread in proportion to what each
 *       person ordered.</li>
 * </ul>
 * Results are laid out like a receipt and update live.
 */
public class BillSplitDialogBuilder {
	private static final String PREF_CURRENCY = "bill_split_currency";
	private static final String PREF_CONVERT_CURRENCY = "bill_split_convert_currency";
	private static final String PREF_MODE = "bill_split_proportional";
	/** Shared width of the subtotal field and the tip entry plus percent sign. */
	private static final int MONEY_FIELD_WIDTH_DP = 76;

	private final Context mContext;
	private SharedPreferences mPrefs;
	private String mSymbol;
	private String mCode;
	private String mConvertCode;

	// CLEAR turns into UNDO until the next edit.
	private Button mActionButton;
	private boolean mCanUndo;
	private boolean mSuppressUndoReset;
	// Suppresses the content-driven refit while CLEAR/UNDO rebuilds rows, so
	// the dialog does not resize between the intermediate states.
	private boolean mBatching;
	private String mUndoSubtotal;
	private String mUndoTax;
	private String mUndoTip;
	private int mUndoPeople;
	private String mUndoCode;
	private String mUndoConvertCode;
	private List<String[]> mUndoItems;
	// State at open, so CLEAR can undo this session's changes and stay inert
	// when nothing changed.
	private String mInitialCode;
	private String mInitialConvertCode;

	private boolean mProportional;
	private int mPeople = 2;

	// Shared controls.
	private TextView mTaxLabel;
	private EditText mTax;
	private EditText mTip;
	private TextView mTipPercent;
	private LinearLayout mTipBox;
	private LinearLayout mReceipt;
	private TextView mSymbolChip;
	private View mBillReset;
	private TextView mEvenTab;
	private TextView mPropTab;
	private View mEvenIndicator;
	private View mPropIndicator;
	private View mEvenPage;
	private View mPropPage;
	private final List<TextView> mMoneySymbols = new ArrayList<>();
	private final List<TextView> mTipChips = new ArrayList<>();
	// Plain-text receipt for the SHARE button.
	private final StringBuilder mSummary = new StringBuilder();

	// Even page.
	private EditText mSubtotal;
	private EditText mPeopleField;
	private boolean mUpdatingPeople;

	// Money is entered to the cent, never a thousandth.
	private final InputFilter mTwoDecimals = (source, start, end, dest, dstart, dend) -> {
		StringBuilder sb = new StringBuilder(dest);
		sb.replace(dstart, dend, source.subSequence(start, end).toString());
		String text = sb.toString();
		int separator = Math.max(text.lastIndexOf('.'), text.lastIndexOf(','));
		if (separator >= 0 && text.length() - separator - 1 > 2) return "";
		return null;
	};

	// Proportional page.
	private LinearLayout mItemsList;
	private TextView mPropSubtotal;
	private double mLastPropTotal;
	private View mScroll;
	private final List<ItemRow> mItems = new ArrayList<>();

	private static class ItemRow {
		final LinearLayout view;
		final TextView index;
		final EditText name;
		final EditText amount;

		ItemRow(LinearLayout view, TextView index, EditText name, EditText amount) {
			this.view = view;
			this.index = index;
			this.name = name;
			this.amount = amount;
		}
	}

	public BillSplitDialogBuilder(Context context) {
		mContext = context;
	}

	/** Build and show the dialog. */
	public void show() {
		mPrefs = PreferenceManager.getDefaultSharedPreferences(mContext);
		mCode = mPrefs.getString(PREF_CURRENCY, CurrencyHelper.getHomeCode(mContext));
		mConvertCode = mPrefs.getString(PREF_CONVERT_CURRENCY,
				CurrencyHelper.getHomeCode(mContext));
		mSymbol = CurrencyHelper.symbolFor(mCode);
		mInitialCode = mCode;
		mInitialConvertCode = mConvertCode;
		mProportional = mPrefs.getBoolean(PREF_MODE, false);

		AlertDialog.Builder builder = new AlertDialog.Builder(mContext, R.style.AppTheme_Dialog);
		builder.setCustomTitle(buildTitleRow());

		LinearLayout root = new LinearLayout(mContext);
		root.setOrientation(LinearLayout.VERTICAL);
		root.setPadding(dp(24), dp(4), dp(24), dp(8));

		root.addView(buildTabs());

		mEvenPage = buildEvenPage();
		mPropPage = buildPropPage();
		View pages = buildSwipePages(mEvenPage, mPropPage);
		root.addView(pages);

		// Tax amount and tip percentage are shared by both pages.
		root.addView(buildTaxRow());
		root.addView(buildTipRow());
		root.addView(buildTipChips());

		View divider = new View(mContext);
		divider.setBackgroundColor(0x33000000);
		LinearLayout.LayoutParams dividerParams =
				new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
		dividerParams.topMargin = dp(10);
		dividerParams.bottomMargin = dp(8);
		root.addView(divider, dividerParams);

		mReceipt = new LinearLayout(mContext);
		mReceipt.setOrientation(LinearLayout.VERTICAL);
		root.addView(mReceipt);

		ScrollView scroll = new ScrollView(mContext);
		scroll.addView(root);
		ViewUtils.applyThinScrollbar(scroll, mContext, ViewUtils.DIALOG_SCROLLBAR_COLOR, ViewUtils.DIALOG_SCROLLBAR_WIDTH_DP);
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

		// Choose the page before measuring, so the dialog starts at the
		// height the visible page actually needs.
		updatePeople();
		applyMode();
		recalc();
		sizeDialog(dialog, scroll);

		// Tax and tip entries share both edges; the subtotal stays wider.
		if (mTipPercent != null && mTax != null && mTipBox != null) {
			mTipPercent.post(() -> {
				int width = mTax.getWidth() + mTipPercent.getWidth();
				if (width <= 0) return;
				ViewGroup.LayoutParams lp = mTipBox.getLayoutParams();
				lp.width = width;
				mTipBox.setLayoutParams(lp);
			});
		}
	}

	// ------------------------------------------------------------- clear/undo

	private void onClearOrUndo() {
		mBatching = true;
		if (mCanUndo) {
			mSuppressUndoReset = true;
			restoreEntries();
			mSuppressUndoReset = false;
			setCanUndo(false);
		} else {
			// Nothing entered and nothing changed: CLEAR stays inert instead
			// of flipping to UNDO and resizing the dialog.
			if (!hasChangesToClear()) {
				mBatching = false;
				return;
			}
			snapshotEntries();
			mSuppressUndoReset = true;
			clearEntries();
			mSuppressUndoReset = false;
			setCanUndo(true);
		}
		mBatching = false;
		recalc();
	}

	/** Whether CLEAR would actually change anything. */
	private boolean hasChangesToClear() {
		if (!text(mSubtotal).trim().isEmpty()) return true;
		if (!text(mTax).trim().isEmpty()) return true;
		if (!text(mTip).trim().isEmpty()) return true;
		if (mPeople != 2) return true;
		if (mCode != null && !mCode.equals(mInitialCode)) return true;
		if (mConvertCode != null && !mConvertCode.equals(mInitialConvertCode)) return true;
		if (mItems.size() != 2) return true;
		for (ItemRow row : mItems) {
			if (!text(row.name).trim().isEmpty()) return true;
			if (!text(row.amount).trim().isEmpty()) return true;
		}
		return false;
	}

	private void setCanUndo(boolean canUndo) {
		mCanUndo = canUndo;
		if (mActionButton != null) mActionButton.setText(canUndo ? "UNDO" : "CLEAR");
	}

	private void snapshotEntries() {
		mUndoSubtotal = text(mSubtotal);
		mUndoTax = text(mTax);
		mUndoTip = text(mTip);
		mUndoPeople = mPeople;
		mUndoCode = mCode;
		mUndoConvertCode = mConvertCode;
		mUndoItems = new ArrayList<>();
		for (ItemRow row : mItems)
			mUndoItems.add(new String[]{text(row.name), text(row.amount)});
	}

	private void clearEntries() {
		if (mSubtotal != null) mSubtotal.setText("");
		if (mTax != null) mTax.setText("");
		if (mTip != null) mTip.setText("");
		mPeople = 2;
		updatePeople();
		applyCurrency(mInitialCode);
		applyConvertCurrency(mInitialConvertCode);
		clearItemRows();
		addItemRow();
		addItemRow();
	}

	private void restoreEntries() {
		if (mUndoItems == null) return;
		if (mSubtotal != null) mSubtotal.setText(mUndoSubtotal);
		if (mTax != null) mTax.setText(mUndoTax);
		if (mTip != null) mTip.setText(mUndoTip);
		mPeople = mUndoPeople;
		updatePeople();
		applyCurrency(mUndoCode);
		applyConvertCurrency(mUndoConvertCode);
		clearItemRows();
		for (String[] item : mUndoItems) {
			addItemRow();
			ItemRow row = mItems.get(mItems.size() - 1);
			row.name.setText(item[0]);
			row.amount.setText(item[1]);
		}
		if (mItems.isEmpty()) addItemRow();
	}

	private void clearItemRows() {
		mItemsList.removeAllViews();
		mItems.clear();
	}

	private View buildTitleRow() {
		LinearLayout row = new LinearLayout(mContext);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);

		TextView title = ViewUtils.createDialogHeader(mContext, "Split Bills");
		row.addView(title, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

		// Symbol + chevron as a plain button, just wide enough for CHF.
		mSymbolChip = new TextView(mContext);
		mSymbolChip.setText(mSymbol + " \u25BE");
		mSymbolChip.setTextColor(Color.BLACK);
		mSymbolChip.setTextSize(16);
		mSymbolChip.setMinWidth(0);
		mSymbolChip.setMinimumWidth(0);
		mSymbolChip.setGravity(Gravity.CENTER);
		mSymbolChip.setTypeface(null, Typeface.BOLD);
		mSymbolChip.setPadding(dp(6), dp(8), dp(14), dp(6));
		mSymbolChip.setBackground(null);
		mSymbolChip.setContentDescription("Currency");
		mSymbolChip.setOnClickListener(v -> showCurrencyPicker());
		LinearLayout.LayoutParams chipParams =
				new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
						LinearLayout.LayoutParams.WRAP_CONTENT);
		chipParams.rightMargin = dp(8);
		mBillReset = resetButton(() -> setCurrency(CurrencyHelper.getHomeCode(mContext)));
		updateHomeResetAlpha(mBillReset, mCode);
		row.addView(mBillReset);
		row.addView(mSymbolChip, chipParams);
		return row;
	}

	/** A small single-arrow reload icon that resets a currency to home. */
	private View resetButton(Runnable action) {
		ImageView icon = new ImageView(mContext);
		icon.setImageResource(R.drawable.ic_refresh_single);
		icon.setColorFilter(Color.BLACK);
		icon.setPadding(dp(4), dp(4), dp(4), dp(4));
		icon.setContentDescription("Reset to home currency");
		icon.setOnClickListener(v -> action.run());
		LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(24), dp(24));
		params.gravity = Gravity.CENTER_VERTICAL;
		icon.setLayoutParams(params);
		return icon;
	}

	private void updateHomeResetAlpha(View icon, String code) {
		if (icon == null) return;
		boolean atHome = code != null && code.equals(CurrencyHelper.getHomeCode(mContext));
		icon.setAlpha(atHome ? 0.3f : 1f);
	}

	private void showCurrencyPicker() {
		final List<String> codes = CurrencyHelper.getCurrencyCodes(mContext);
		if (codes.isEmpty()) return;
		String[] items = new String[codes.size()];
		int selected = 0;
		for (int i = 0; i < codes.size(); i++) {
			items[i] = CurrencyHelper.labelFor(codes.get(i));
			if (codes.get(i).equals(mCode)) selected = i;
		}
		ViewUtils.showDropdown(mSymbolChip, items, selected,
				index -> setCurrency(codes.get(index)));
	}

	private void setCurrency(String code) {
		applyCurrency(code);
		recalc();
	}

	/** Update the currency UI and preference without recomputing. */
	private void applyCurrency(String code) {
		if (code == null) code = CurrencyHelper.getHomeCode(mContext);
		mCode = code;
		mSymbol = CurrencyHelper.symbolFor(code);
		if (mPrefs != null) mPrefs.edit().putString(PREF_CURRENCY, code).apply();
		if (mSymbolChip != null) mSymbolChip.setText(mSymbol + " \u25BE");
		updateHomeResetAlpha(mBillReset, mCode);
		for (TextView view : mMoneySymbols) view.setText(mSymbol);
	}

	private void applyConvertCurrency(String code) {
		if (code == null) code = CurrencyHelper.getHomeCode(mContext);
		mConvertCode = code;
		if (mPrefs != null) mPrefs.edit().putString(PREF_CONVERT_CURRENCY, code).apply();
	}

	private View buildTabs() {
		LinearLayout row = new LinearLayout(mContext);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setPadding(0, 0, 0, dp(4));

		LinearLayout evenBox = new LinearLayout(mContext);
		evenBox.setOrientation(LinearLayout.VERTICAL);
		mEvenTab = tabHeader("Even");
		mEvenIndicator = tabIndicator();
		evenBox.addView(mEvenTab);
		evenBox.addView(mEvenIndicator);
		evenBox.setOnClickListener(v -> setMode(false));

		LinearLayout propBox = new LinearLayout(mContext);
		propBox.setOrientation(LinearLayout.VERTICAL);
		mPropTab = tabHeader("Proportional");
		mPropIndicator = tabIndicator();
		propBox.addView(mPropTab);
		propBox.addView(mPropIndicator);
		propBox.setOnClickListener(v -> setMode(true));

		row.addView(evenBox, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
		row.addView(propBox, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
		return row;
	}

	private TextView tabHeader(String text) {
		TextView tab = new TextView(mContext);
		tab.setText(text);
		tab.setTextSize(17);
		tab.setGravity(Gravity.CENTER);
		tab.setPadding(0, dp(6), 0, dp(4));
		return tab;
	}

	/** Black underline under the active tab, thinner than a field underline. */
	private View tabIndicator() {
		View indicator = new View(mContext);
		indicator.setBackgroundColor(Color.BLACK);
		LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, dp(2 * 2f / 3f));
		params.leftMargin = dp(12);
		params.rightMargin = dp(12);
		indicator.setLayoutParams(params);
		return indicator;
	}

	private void setMode(boolean proportional) {
		if (mProportional == proportional) return;
		mProportional = proportional;
		if (mPrefs != null) mPrefs.edit().putBoolean(PREF_MODE, proportional).apply();
		applyMode();
		// Carry the itemized total over to an empty Even subtotal, so
		// switching to a flat split does not lose the work.
		if (!proportional && mSubtotal != null
				&& mSubtotal.getText().toString().trim().isEmpty()
				&& mLastPropTotal > 0) {
			mSubtotal.setText(CurrencyHelper.plainNumber(mCode, mLastPropTotal));
			mSubtotal.setSelection(mSubtotal.getText().length());
		}
		recalc();
	}

	private void applyMode() {
		if (mEvenPage == null) return;
		mEvenPage.setVisibility(mProportional ? View.GONE : View.VISIBLE);
		mPropPage.setVisibility(mProportional ? View.VISIBLE : View.GONE);
		styleTab(mEvenTab, mEvenIndicator, !mProportional);
		styleTab(mPropTab, mPropIndicator, mProportional);
	}

	private void styleTab(TextView tab, View indicator, boolean active) {
		tab.setTextColor(active ? Color.BLACK : 0xFF666666);
		tab.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
		indicator.setVisibility(active ? View.VISIBLE : View.INVISIBLE);
	}

	/** Two pages in a frame, switched by tabs and by a horizontal swipe. */
	private View buildSwipePages(View evenPage, View propPage) {
		final GestureDetector detector = new GestureDetector(mContext,
				new GestureDetector.SimpleOnGestureListener() {
					@Override
					public boolean onFling(MotionEvent e1, MotionEvent e2,
										   float velocityX, float velocityY) {
						if (e1 == null || e2 == null) return false;
						float dx = e2.getX() - e1.getX();
						float dy = e2.getY() - e1.getY();
						if (Math.abs(dx) > dp(48) && Math.abs(dx) > Math.abs(dy)) {
							setMode(dx < 0);
							return true;
						}
						return false;
					}
				});
		// dispatchTouchEvent sees the gesture even when it starts on a text
		// field, which a plain OnTouchListener would not.
		final android.widget.FrameLayout pages =
				new android.widget.FrameLayout(mContext) {
					@Override
					public boolean dispatchTouchEvent(MotionEvent ev) {
						detector.onTouchEvent(ev);
						return super.dispatchTouchEvent(ev);
					}
				};
		pages.addView(evenPage);
		pages.addView(propPage);
		return pages;
	}

	private View buildEvenPage() {
		LinearLayout page = new LinearLayout(mContext);
		page.setOrientation(LinearLayout.VERTICAL);
		page.setPadding(0, dp(6), 0, dp(6));

		mSubtotal = searchField("0.00");
		mSubtotal.setGravity(Gravity.END);
		page.addView(moneyRow("Subtotal", mSubtotal));

		LinearLayout peopleRow = new LinearLayout(mContext);
		peopleRow.setOrientation(LinearLayout.HORIZONTAL);
		peopleRow.setGravity(Gravity.CENTER_VERTICAL);
		peopleRow.setPadding(0, dp(4), 0, dp(4));

		TextView label = new TextView(mContext);
		label.setText("People");
		label.setTextColor(Color.BLACK);
		label.setTextSize(16);
		peopleRow.addView(label, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

		// The + and - take the same footprint as the percent sign below, so
		// the people controls sit in the same right-hand column.
		TextView minus = compactButton("\u2212");
		minus.setOnClickListener(v -> {
			if (mPeople > 1) mPeople--;
			updatePeople();
		});
		peopleRow.addView(minus);

		mPeopleField = new EditText(mContext);
		mPeopleField.setInputType(InputType.TYPE_CLASS_NUMBER);
		mPeopleField.setText(String.valueOf(mPeople));
		mPeopleField.setTextSize(18);
		mPeopleField.setTextColor(Color.BLACK);
		mPeopleField.setGravity(Gravity.CENTER);
		mPeopleField.setMinHeight(0);
		mPeopleField.setPadding(0, dp(6), 0, dp(6));
		mPeopleField.setBackground(androidx.core.content.ContextCompat.getDrawable(
				mContext, R.drawable.search_field_underline));
		mPeopleField.addTextChangedListener(new TextWatcher() {
			@Override
			public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

			@Override
			public void onTextChanged(CharSequence s, int start, int before, int count) {}

			@Override
			public void afterTextChanged(Editable s) {
				if (mUpdatingPeople) return;
				try {
					int value = Integer.parseInt(s.toString().trim());
					if (value >= 1) {
						mPeople = value;
						recalc();
					}
				} catch (NumberFormatException ignored) {
				}
			}
		});
		// Same width as the tax field underline below.
		peopleRow.addView(mPeopleField, new LinearLayout.LayoutParams(
				dp(46), ViewGroup.LayoutParams.WRAP_CONTENT));

		TextView plus = compactButton("+");
		plus.setOnClickListener(v -> {
			mPeople++;
			updatePeople();
		});
		peopleRow.addView(plus);

		page.addView(peopleRow);
		return page;
	}

	/** A bare 14dp text control, matching the percent sign's footprint. */
	private TextView compactButton(String text) {
		TextView button = new TextView(mContext);
		button.setText(text);
		button.setTextSize(18);
		button.setTextColor(Color.BLACK);
		button.setGravity(Gravity.CENTER);
		button.setMinWidth(0);
		button.setMinimumWidth(0);
		button.setPadding(0, 0, 0, 0);
		button.setBackground(null);
		button.setLayoutParams(new LinearLayout.LayoutParams(
				dp(14), ViewGroup.LayoutParams.WRAP_CONTENT));
		return button;
	}

	private void updatePeople() {
		if (mPeopleField != null) {
			mUpdatingPeople = true;
			mPeopleField.setText(String.valueOf(mPeople));
			mPeopleField.setSelection(mPeopleField.getText().length());
			mUpdatingPeople = false;
		}
		recalc();
	}

	private View buildPropPage() {
		LinearLayout page = new LinearLayout(mContext);
		page.setOrientation(LinearLayout.VERTICAL);
		page.setPadding(0, dp(6), 0, dp(6));

		LinearLayout headers = new LinearLayout(mContext);
		headers.setOrientation(LinearLayout.HORIZONTAL);
		headers.setPadding(0, dp(4), 0, 0);
		TextView nameHeader = columnHeader("Ordered by");
		TextView itemHeader = columnHeader("Item");
		itemHeader.setGravity(Gravity.END);
		TextView numberSpacer = new TextView(mContext);
		numberSpacer.setMinWidth(dp(14));
		headers.addView(numberSpacer);
		headers.addView(nameHeader, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
		headers.addView(itemHeader, new LinearLayout.LayoutParams(
				dp(60), ViewGroup.LayoutParams.WRAP_CONTENT));
		TextView spacer = new TextView(mContext);
		spacer.setMinWidth(dp(20));
		headers.addView(spacer);
		page.addView(headers);

		mItemsList = new LinearLayout(mContext);
		mItemsList.setOrientation(LinearLayout.VERTICAL);
		page.addView(mItemsList);
		addItemRow();
		addItemRow();

		LinearLayout addRow = new LinearLayout(mContext);
		addRow.setPadding(0, dp(4), 0, 0);
		addRow.setGravity(Gravity.END);
		TextView add = chip("+ Add item");
		add.setOnClickListener(v -> {
			addItemRow();
			recalc();
		});
		addRow.addView(add);
		page.addView(addRow);

		// Read-only items total: a "Subtotal" label and its value joined by
		// one continuous underline, from the item fields' left edge to the
		// tip entry's right edge.
		FrameLayout subtotalBox = new FrameLayout(mContext);
		LinearLayout subtotalRow = new LinearLayout(mContext);
		subtotalRow.setOrientation(LinearLayout.HORIZONTAL);
		subtotalRow.setGravity(Gravity.CENTER_VERTICAL);

		TextView subtotalLabel = new TextView(mContext);
		subtotalLabel.setText("Subtotal");
		subtotalLabel.setTextColor(Color.BLACK);
		subtotalLabel.setTextSize(16);
		subtotalLabel.setPadding(0, dp(6), 0, dp(6));
		subtotalRow.addView(subtotalLabel);

		mPropSubtotal = new TextView(mContext);
		mPropSubtotal.setTextColor(Color.BLACK);
		mPropSubtotal.setTextSize(16);
		mPropSubtotal.setGravity(Gravity.END);
		mPropSubtotal.setPadding(dp(8), dp(6), 0, dp(6));
		subtotalRow.addView(mPropSubtotal, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
		subtotalBox.addView(subtotalRow, new FrameLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

		View subtotalLine = new View(mContext);
		subtotalLine.setBackgroundColor(0x66333333);
		FrameLayout.LayoutParams lineParams = new FrameLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, dp(2));
		lineParams.gravity = Gravity.BOTTOM;
		subtotalBox.addView(subtotalLine, lineParams);

		LinearLayout.LayoutParams subtotalParams = new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		subtotalParams.leftMargin = dp(14);
		subtotalParams.rightMargin = dp(14);
		page.addView(subtotalBox, subtotalParams);
		return page;
	}

	private TextView columnHeader(String text) {
		TextView header = new TextView(mContext);
		header.setText(text);
		header.setTextColor(Color.BLACK);
		header.setTextSize(13);
		header.setPadding(dp(2), 0, dp(6), 0);
		return header;
	}

	private void addItemRow() {
		LinearLayout line = new LinearLayout(mContext);
		line.setOrientation(LinearLayout.HORIZONTAL);
		line.setGravity(Gravity.BOTTOM);
		line.setPadding(0, dp(2), 0, dp(2));

		TextView index = new TextView(mContext);
		index.setTextColor(Color.BLACK);
		index.setTextSize(14);
		index.setPadding(0, 0, 0, dp(8));
		line.addView(index, new LinearLayout.LayoutParams(
				dp(14), ViewGroup.LayoutParams.WRAP_CONTENT));

		EditText name = searchField("");
		name.setInputType(InputType.TYPE_CLASS_TEXT
				| InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
		name.setHint("(Shared)");
		name.setTextSize(15);
		line.addView(name, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

		TextView symbol = new TextView(mContext);
		symbol.setText(mSymbol);
		symbol.setTextColor(Color.BLACK);
		symbol.setTextSize(15);
		symbol.setPadding(dp(2), 0, dp(2), dp(7));
		mMoneySymbols.add(symbol);
		line.addView(symbol);

		EditText amount = searchField("0.00");
		amount.setTextSize(15);
		amount.setGravity(Gravity.END);
		amount.setFilters(new InputFilter[]{mTwoDecimals});
		LinearLayout.LayoutParams amountParams = new LinearLayout.LayoutParams(
				dp(60), ViewGroup.LayoutParams.WRAP_CONTENT);
		// Pull the underline back so it does not run past the remove button.
		amountParams.rightMargin = dp(2);
		line.addView(amount, amountParams);

		TextView remove = new TextView(mContext);
		remove.setText("\u00D7");
		remove.setTextColor(Color.BLACK);
		remove.setTextSize(18);
		remove.setGravity(Gravity.CENTER);
		remove.setIncludeFontPadding(false);
		remove.setMinWidth(0);
		remove.setMinimumWidth(0);
		// Narrow, flush right: no fixed box around the glyph, only a small
		// gap from the amount field.
		remove.setPadding(dp(4), 0, 0, dp(4));
		line.addView(remove, new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

		final ItemRow row = new ItemRow(line, index, name, amount);
		remove.setOnClickListener(v -> {
			if (mItems.size() <= 1) return;
			mItems.remove(row);
			mItemsList.removeView(line);
			renumberItems();
			recalc();
		});
		TextWatcher watcher = new TextWatcher() {
			@Override
			public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

			@Override
			public void onTextChanged(CharSequence s, int start, int before, int count) {}

			@Override
			public void afterTextChanged(Editable s) {
				recalc();
			}
		};
		name.addTextChangedListener(watcher);
		amount.addTextChangedListener(watcher);

		mItems.add(row);
		mItemsList.addView(line);
		renumberItems();
	}

	private void renumberItems() {
		for (int i = 0; i < mItems.size(); i++) {
			mItems.get(i).index.setText((i + 1) + ".");
		}
	}

	private View buildTaxRow() {
		LinearLayout row = new LinearLayout(mContext);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		// The right padding puts the tax underline's right edge on the tip
		// entry's right edge.
		row.setPadding(0, dp(2), dp(14), dp(2));

		mTaxLabel = new TextView(mContext);
		mTaxLabel.setText("Tax (0%)");
		mTaxLabel.setTextColor(Color.BLACK);
		mTaxLabel.setTextSize(16);
		row.addView(mTaxLabel, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

		TextView symbol = new TextView(mContext);
		symbol.setText(mSymbol);
		symbol.setTextColor(Color.BLACK);
		symbol.setTextSize(16);
		symbol.setPadding(0, 0, dp(4), 0);
		mMoneySymbols.add(symbol);
		row.addView(symbol);

		mTax = searchField("0.00");
		mTax.setGravity(Gravity.END);
		row.addView(mTax, new LinearLayout.LayoutParams(
				dp(46), ViewGroup.LayoutParams.WRAP_CONTENT));
		return row;
	}

	private View buildTipRow() {
		LinearLayout row = new LinearLayout(mContext);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setPadding(0, dp(2), 0, dp(2));

		TextView label = new TextView(mContext);
		label.setText("Tip");
		label.setTextColor(Color.BLACK);
		label.setTextSize(16);
		row.addView(label, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

		// The tip field and its percent sign share one box.  Its width is
		// set after layout to the tax field plus the percent sign, so the tip
		// entry starts where the tax entry starts and ends where it ends.
		LinearLayout tipBox = new LinearLayout(mContext);
		tipBox.setOrientation(LinearLayout.HORIZONTAL);
		mTipBox = tipBox;

		mTip = searchField("");
		mTip.setGravity(Gravity.END);
		tipBox.addView(mTip, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

		TextView percent = new TextView(mContext);
		percent.setText("%");
		percent.setTextColor(Color.BLACK);
		percent.setTextSize(16);
		// No underline under the percent sign.
		percent.setPadding(dp(2), dp(6), 0, dp(6));
		percent.setBackground(null);
		mTipPercent = percent;
		tipBox.addView(percent);
		row.addView(tipBox, new LinearLayout.LayoutParams(
				dp(60), ViewGroup.LayoutParams.WRAP_CONTENT));

		return row;
	}

	/** Preset tips as plain text: grey normally, bold black when selected. */
	private View buildTipChips() {
		LinearLayout row = new LinearLayout(mContext);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setPadding(0, dp(2), 0, dp(2));
		int[] values = {0, 10, 15, 18, 20};
		for (int value : values) {
			TextView chip = new TextView(mContext);
			chip.setText(value + "%");
			chip.setTextSize(15);
			chip.setGravity(Gravity.CENTER);
			chip.setPadding(0, dp(6), 0, dp(6));
			chip.setTag(value);
			chip.setBackground(null);
			chip.setOnClickListener(v -> {
				mTip.setText(String.valueOf(value));
				mTip.setSelection(mTip.getText().length());
			});
			mTipChips.add(chip);
			LinearLayout.LayoutParams params =
					new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
			row.addView(chip, params);
		}
		return row;
	}

	private void styleTipChips() {
		double current = num(mTip);
		for (TextView chip : mTipChips) {
			int value = (Integer) chip.getTag();
			boolean selected = Math.abs(value - current) < 0.01;
			chip.setTextColor(selected ? Color.BLACK : 0xFF666666);
			chip.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
		}
	}

	// ---------------------------------------------------------------- result

	/** Recompute the receipt from the current fields. */
	private void recalc() {
		if (mReceipt == null) return;
		// Any edit after a clear retires the undo offer.
		if (!mSuppressUndoReset && mCanUndo) setCanUndo(false);
		mReceipt.removeAllViews();
		mSummary.setLength(0);
		styleTipChips();

		double taxAmount = num(mTax);
		double tipPct = pct(mTip);

		if (!mProportional) {
			recalcEven(taxAmount, tipPct);
		} else {
			recalcProportional(taxAmount, tipPct);
		}
		// Switching pages can leave the dialog taller than needed; settle it
		// to the new content on the next layout.
		if (mScroll != null && !mBatching) ViewUtils.refitScrollContent(mScroll, 0.8f);
	}

	private void recalcEven(double tax, double tipPct) {
		double subtotal = num(mSubtotal);
		int people = Math.max(1, mPeople);
		double tip = subtotal * tipPct;
		double total = subtotal + tax + tip;
		double each = total / people;

		updateTaxLabel(subtotal);

		if (tip > 0) receiptRow("Tip", money(tip), STYLE_ITALIC);
		receiptRow("Total", money(total), STYLE_BOLD);
		receiptDivider();
		convertRow();
		receiptRow("Per Person (" + people + ")", tallyMoney(each), STYLE_BOLD);

		if (tip > 0) mSummary.append("Tip: ").append(money(tip)).append('\n');
		mSummary.append("Total: ").append(money(total)).append('\n');
		appendConversion(total);
		mSummary.append('\n');
		mSummary.append("\u2022 Per Person (").append(people).append("): ")
				.append(tallyMoney(each)).append('\n');
	}

	/** A converted grand total below the local one, when the tally currency differs. */
	private void appendConversion(double total) {
		if (mConvertCode == null || mConvertCode.equals(mCode)) return;
		double converted = CurrencyHelper.convert(mContext, total, mCode, mConvertCode);
		mSummary.append(mCode).append(" \u2192 ").append(mConvertCode).append(' ')
				.append(CurrencyHelper.formatAmount(mConvertCode, converted)).append('\n');
	}

	private void recalcProportional(double tax, double tipPct) {
		double shared = 0;
		double itemsTotal = 0;
		Map<String, Double> byName = new LinkedHashMap<>();

		for (ItemRow row : mItems) {
			double amount = num(row.amount);
			if (amount <= 0) continue;
			String name = row.name.getText().toString().trim();
			// An empty name, or "(shared)" in any capitalization, is shared.
			if (name.isEmpty() || name.equalsIgnoreCase("(shared)")) {
				shared += amount;
			} else {
				Double previous = byName.get(name);
				byName.put(name, previous == null ? amount : previous + amount);
			}
			itemsTotal += amount;
		}

		// Shared items are split evenly between the named people.
		List<String> names = new ArrayList<>(byName.keySet());
		int people = names.size();
		double sharedEach = people > 0 ? shared / people : 0;

		double tip = itemsTotal * tipPct;
		double extras = tax + tip;
		double total = itemsTotal + extras;
		updateTaxLabel(itemsTotal);
		mLastPropTotal = itemsTotal;
		if (mPropSubtotal != null) {
			// Only the number is bold; the currency symbol stays regular.
			String amount = CurrencyHelper.formatAmount(mCode, itemsTotal);
			int numberStart = 0;
			while (numberStart < amount.length()
					&& !Character.isDigit(amount.charAt(numberStart))) numberStart++;
			android.text.SpannableString styled =
					new android.text.SpannableString(amount);
			styled.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),
					numberStart, amount.length(),
					android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
			mPropSubtotal.setText(styled);
		}

		if (tip > 0) receiptRow("Tip", money(tip), STYLE_ITALIC);
		receiptRow("Total", money(total), STYLE_BOLD);
		receiptDivider();
		convertRow();

		if (tip > 0) mSummary.append("Tip: ").append(money(tip)).append('\n');
		mSummary.append("Total: ").append(money(total)).append('\n');
		appendConversion(total);
		mSummary.append('\n');

		if (people == 0) {
			String tally = tallyMoney(shared);
			receiptRow("(Shared)", tally, STYLE_BOLD);
			mSummary.append("\u2022 (Shared): ").append(tally).append('\n');
			return;
		}

		// Each person's share of the extras is proportional to their items.
		for (String name : names) {
			double own = byName.get(name);
			double share = own + sharedEach;
			double extraShare = itemsTotal > 0 ? extras * share / itemsTotal : 0;
			double value = share + extraShare;
			String tally = tallyMoney(value);
			receiptRow(name, tally, STYLE_BOLD);
			mSummary.append("\u2022 ").append(name).append(": ").append(tally).append('\n');
		}
	}

	/** The tally's currency, with a dropdown right above the per-person rows. */
	private void convertRow() {
		LinearLayout row = new LinearLayout(mContext);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setPadding(0, dp(4), 0, dp(2));

		boolean converting = !mConvertCode.equals(mCode);

		TextView label = new TextView(mContext);
		label.setText("Convert to:");
		label.setTextColor(Color.BLACK);
		label.setTextSize(16);
		// Italic matches the chip: both mark that a conversion is active.
		label.setTypeface(null, converting ? Typeface.ITALIC : Typeface.NORMAL);
		row.addView(label, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

		TextView chip = new TextView(mContext);
		chip.setText(CurrencyHelper.labelFor(mConvertCode) + " \u25BE");
		chip.setTextColor(Color.BLACK);
		chip.setTextSize(15);
		// Italic (not bold) separates the active conversion from the plain
		// rows above and below without shouting over the tallies.
		chip.setTypeface(null, converting ? Typeface.ITALIC : Typeface.NORMAL);
		chip.setGravity(Gravity.CENTER);
		chip.setPadding(dp(6), dp(6), dp(2), dp(6));
		chip.setBackground(null);
		chip.setOnClickListener(v -> showConvertPicker(chip));

		View reset = resetButton(() -> {
			mConvertCode = CurrencyHelper.getHomeCode(mContext);
			if (mPrefs != null)
				mPrefs.edit().putString(PREF_CONVERT_CURRENCY, mConvertCode).apply();
			recalc();
		});
		updateHomeResetAlpha(reset, mConvertCode);
		row.addView(reset);
		row.addView(chip);

		mReceipt.addView(row);
	}

	private void showConvertPicker(View anchor) {
		final List<String> codes = CurrencyHelper.getCurrencyCodes(mContext);
		if (codes.isEmpty()) return;
		String[] items = new String[codes.size()];
		int selected = 0;
		for (int i = 0; i < codes.size(); i++) {
			items[i] = CurrencyHelper.labelFor(codes.get(i));
			if (codes.get(i).equals(mConvertCode)) selected = i;
		}
		ViewUtils.showDropdown(anchor, items, selected, index -> {
			mConvertCode = codes.get(index);
			if (mPrefs != null)
				mPrefs.edit().putString(PREF_CONVERT_CURRENCY, mConvertCode).apply();
			recalc();
		});
	}

	/** A tally amount, converted to the Convert-to currency. */
	private String tallyMoney(double value) {
		double converted = CurrencyHelper.convert(mContext, value, mCode, mConvertCode);
		return CurrencyHelper.formatAmount(mConvertCode, converted);
	}

	private void updateTaxLabel(double base) {
		if (mTaxLabel == null) return;
		double pct = base > 0 ? num(mTax) / base * 100 : 0;
		mTaxLabel.setText(String.format(Locale.getDefault(), "Tax (%.1f%%)", pct));
	}

	private static final int STYLE_NORMAL = 0;
	private static final int STYLE_ITALIC = 1;
	private static final int STYLE_BOLD = 2;

	private void receiptRow(String label, String value, int style) {
		LinearLayout row = new LinearLayout(mContext);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setPadding(0, dp(3), 0, dp(3));

		TextView left = new TextView(mContext);
		left.setText(label);
		left.setTextSize(15);
		left.setTextColor(Color.BLACK);

		TextView right = new TextView(mContext);
		right.setText(value);
		right.setTextSize(15);
		right.setTextColor(Color.BLACK);
		right.setGravity(Gravity.END);

		if (style == STYLE_ITALIC) {
			left.setTypeface(null, Typeface.ITALIC);
			right.setTypeface(null, Typeface.ITALIC);
		} else if (style == STYLE_BOLD) {
			left.setTypeface(null, Typeface.BOLD);
			right.setTypeface(null, Typeface.BOLD);
		}

		row.addView(left, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
		row.addView(right);
		mReceipt.addView(row);
	}

	private void shareSummary() {
		String date = new java.text.SimpleDateFormat("MMMM d, yyyy",
				Locale.getDefault()).format(new java.util.Date());
		String title = "Bill Split for " + date;
		Intent send = new Intent(Intent.ACTION_SEND);
		send.setType("text/plain");
		send.putExtra(Intent.EXTRA_SUBJECT, title);
		send.putExtra(Intent.EXTRA_TEXT, title + "\n\n" + mSummary);
		Intent chooser = Intent.createChooser(send, "Share");
		chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
		mContext.startActivity(chooser);
	}

	private void receiptDivider() {
		View divider = new View(mContext);
		divider.setBackgroundColor(0x44000000);
		LinearLayout.LayoutParams params =
				new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
		params.topMargin = dp(4);
		params.bottomMargin = dp(4);
		mReceipt.addView(divider, params);
	}

	private String money(double value) {
		return CurrencyHelper.formatAmount(mCode, value);
	}

	private String percent(double fraction) {
		return String.format(Locale.getDefault(), "%.2f%%", fraction * 100);
	}

	// ---------------------------------------------------------------- inputs

	private String text(EditText field) {
		return field == null ? "" : field.getText().toString();
	}

	private double num(EditText field) {
		if (field == null) return 0;
		return CurrencyHelper.parseAmount(mCode, field.getText().toString());
	}

	private double pct(EditText field) {
		return num(field) / 100.0;
	}

	private EditText searchField(String hint) {
		EditText field = new EditText(mContext);
		field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
		field.setHint(hint);
		ViewUtils.styleSearchField(field, mContext);
		field.setTextColor(Color.BLACK);
		field.addTextChangedListener(new TextWatcher() {
			@Override
			public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

			@Override
			public void onTextChanged(CharSequence s, int start, int before, int count) {}

			@Override
			public void afterTextChanged(Editable s) {
				recalc();
			}
		});
		return field;
	}

	private LinearLayout moneyRow(String labelText, View field) {
		LinearLayout row = new LinearLayout(mContext);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setPadding(0, dp(2), 0, dp(2));

		TextView label = new TextView(mContext);
		label.setText(labelText);
		label.setTextColor(Color.BLACK);
		label.setTextSize(16);
		row.addView(label, new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

		TextView symbol = new TextView(mContext);
		symbol.setText(mSymbol);
		symbol.setTextColor(Color.BLACK);
		symbol.setTextSize(16);
		symbol.setPadding(0, 0, dp(4), 0);
		mMoneySymbols.add(symbol);
		row.addView(symbol);

		LinearLayout.LayoutParams fieldParams = new LinearLayout.LayoutParams(
				dp(MONEY_FIELD_WIDTH_DP), ViewGroup.LayoutParams.WRAP_CONTENT);
		// Line the subtotal underline's right edge up with the tax underline.
		fieldParams.rightMargin = dp(14);
		row.addView(field, fieldParams);
		return row;
	}

	private TextView chip(String text) {
		TextView chip = new TextView(mContext);
		chip.setText(text);
		chip.setTextSize(15);
		chip.setTextColor(Color.BLACK);
		chip.setGravity(Gravity.CENTER);
		chip.setPadding(dp(10), dp(6), dp(10), dp(6));
		chip.setBackground(null);
		return chip;
	}

	private GradientDrawable pill(int color) {
		GradientDrawable bg = new GradientDrawable();
		bg.setColor(color);
		bg.setCornerRadius(dp(16));
		return bg;
	}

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
}
