package com.stylistk.equateextend.view;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.database.DataSetObserver;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;

import com.stylistk.equateextend.R;
import com.stylistk.equateextend.unit.Unit;
import com.stylistk.equateextend.unit.UnitType;
import com.stylistk.equateextend.unit.UnitTypeList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;

/**
 * Helper class used to build a dialog list of units that is searchable
 */
public class UnitSearchDialogBuilder {
	private AlertDialog mAlertDialog;
	private final ArrayList<UnitSearchItem> mOriginalList;
	private FilterAdapter mArrayAdapter;

	/**
	 * Constructor for unit search dialog builder used to build a dialog for
	 * a list of Unit Types
	 * @param unitTypeList is the collection of Unit Types and units to search
	 *                     over.
	 */
	public UnitSearchDialogBuilder(UnitTypeList unitTypeList){
		ArrayList<UnitSearchItem> items = new ArrayList<>();

		for (Map.Entry<String, UnitType> entry :
				  unitTypeList.getUnitTypeArray().entrySet()) {
			String unitTypeKey = entry.getKey();
			UnitType unitType = entry.getValue();

			UnitListBuilder(items, unitType, unitTypeKey);
		}
		mOriginalList = items;
	}

	/**
	 * Constructor for unit search dialog builder used to build a dialog for
	 * a single unit type. Note that this will show all units, including those
	 * that are already buttons on the main screen
	 * @param unitType contains units for the search dialog
	 */
	public UnitSearchDialogBuilder(UnitType unitType) {
		ArrayList<UnitSearchItem> items = new ArrayList<>();

		// note that we're using a blank unit type key, this will be fine
		// since we only have one unit type to distinguish from
		UnitListBuilder(items, unitType, "");

		mOriginalList = items;
	}

	/**
	 * Helper function for constructors used to collect Units into a list,
	 * and sort the result.
	 * @param items ArrayList of existing units (or empty)
	 * @param unitType Unit Type to find the units from
	 * @param unitTypeKey the key of the the above unit type
	 */
	private void UnitListBuilder(ArrayList<UnitSearchItem> items,
										  UnitType unitType,
										  String unitTypeKey) {
		for (int i = 0; i < unitType.size(); i++) {
			Unit unit = unitType.getUnitPosInUnitArray(i);
			// some units are just dummies to help position other units
			if (unit.toString().equals("") || unit.getLongName().equals("")){
				continue;
			}
			items.add(new UnitSearchItem(unitTypeKey, unit.getLongName(),
					  unit.getAbbreviation(), i));
		}
		Collections.sort(items, new Comparator<UnitSearchItem>() {
			@Override
			public int compare(UnitSearchItem o1, UnitSearchItem o2) {
				return o1.getUnitName().compareTo(o2.getUnitName());
			}
		});
	}

	/**
	 * Method to create the actual search dialog.
	 * @param context of the application used to create the dialog
	 * @param hint is the text to display in the edit text search box before
	 *             the user starts typing
	 * @param listener is called back when a item in the dialog list is clicked
	 */
	public void buildDialog(Context context, CharSequence hint,
									AdapterView.OnItemClickListener listener) {
		AlertDialog.Builder builder = new AlertDialog.Builder(context, R.style.AppTheme_Dialog);

		final EditText filterEditText = new EditText(context);
		final ListView listView = new ListView(context);

		// Magnifier sits beside the field, not inside it, so the underline
		// starts with the text instead of running under the icon.  The left
		// padding lines the icon up with the currency names in the list below
		// (list row margin + the name TextView's own padding).
		ImageView searchIcon = new ImageView(context);
		searchIcon.setImageResource(R.drawable.ic_search_white);
		searchIcon.setColorFilter(0xFF444444, android.graphics.PorterDuff.Mode.SRC_IN);
		searchIcon.setPadding(ViewUtils.dpToPx(context, 5), 0,
				ViewUtils.dpToPx(context, 10), 0);

		LinearLayout searchRow = new LinearLayout(context);
		searchRow.setOrientation(LinearLayout.HORIZONTAL);
		searchRow.setGravity(Gravity.CENTER_VERTICAL);
		searchRow.addView(searchIcon);
		LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(0,
				  android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1);
		// 6dp shorter on the right so the underline stops before the toggles.
		searchParams.rightMargin = ViewUtils.dpToPx(context, 6);
		searchRow.addView(filterEditText, searchParams);

		filterEditText.setInputType(InputType.TYPE_CLASS_TEXT);
		filterEditText.setHint(android.text.TextUtils.concat(" ", hint));
		ViewUtils.styleSearchField(filterEditText, context);
		filterEditText.setOnFocusChangeListener(new View.OnFocusChangeListener() {
			@Override
			public void onFocusChange(View v, boolean hasFocus) {
				if (hasFocus) {
					filterEditText.setCursorVisible(true);
					filterEditText.setSelection(filterEditText.getText().length());
				}
			}
		});
		filterEditText.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				filterEditText.setCursorVisible(true);
				filterEditText.setSelection(filterEditText.getText().length());
			}
		});

		LinearLayout layout = new LinearLayout(context);
		layout.setOrientation(LinearLayout.VERTICAL);
		int pad = ViewUtils.dpToPx(context, 24);
		// The list spans the dialog so its scroll indicator sits at the edge;
		// the search row keeps the horizontal padding for itself.  The row
		// layout pads the name and the abbreviation equally.
		layout.setPadding(0, pad, 0, pad);
		searchRow.setPadding(pad, 0, pad, 0);
		layout.addView(searchRow);
		layout.addView(listView);
		builder.setView(layout);

		// The currency selector is a plain list: no row dividers.
		listView.setDivider(null);
		listView.setDividerHeight(0);
		ViewUtils.applyThinScrollbar(listView, context, ViewUtils.DIALOG_SCROLLBAR_COLOR, ViewUtils.DIALOG_SCROLLBAR_WIDTH_DP);
		listView.setScrollbarFadingEnabled(true);

		mArrayAdapter = new FilterAdapter(context, mOriginalList);
		mArrayAdapter.registerDataSetObserver(new DataSetObserver() {
			/**
			 * Call in UI thread once filter action has finished
			 */
			@Override
			public void onChanged() {
				super.onChanged();
				// The IdlingResource is null in production.
			}
		});
		listView.setAdapter(mArrayAdapter);
		listView.setOnItemClickListener(listener);

		filterEditText.addTextChangedListener(new TextWatcher() {
			public void afterTextChanged(Editable s) {
			}

			public void beforeTextChanged(CharSequence s,
													int start, int count, int after) {
			}

			public void onTextChanged(CharSequence s, int start, int before, int count) {
				// use Filter to filter results so filtering actions don't
				// operate on the UI thread
				mArrayAdapter.getFilter().filter(s.toString());
			}
		});

		builder.setNegativeButton("cancel", new DialogInterface.OnClickListener() {
			@Override
			public void onClick(DialogInterface dialog, int which) {
				dialog.dismiss();
			}
		});

		mAlertDialog = builder.create();

		// Keep the keyboard down when the dialog opens: forcing it up left
		// only one or two rows of the list visible on a phone.
		mAlertDialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
		mAlertDialog.show();
		StyleHelper.applyDialog(mAlertDialog);
		ViewUtils.applyDialogSideMargin(mAlertDialog, context, 24);
		// In landscape the title, search row and buttons already eat most of
		// a 65% cap, so give the dialog more of the screen there.
		android.util.DisplayMetrics dm = context.getResources().getDisplayMetrics();
		ViewUtils.capDialogHeight(mAlertDialog, context,
				  dm.widthPixels > dm.heightPixels ? 0.85f : 0.65f);
		// Let the list itself scroll inside a bounded height: a wrapping
		// ScrollView would swallow the drags and scroll the search row away.
		ViewUtils.capScrollableHeight(listView, 0.55f);
		// Focus the field right away so the white cursor is visible on tap,
		// before any text has been typed.
		filterEditText.requestFocus();
		filterEditText.setSelection(filterEditText.getText().length());
	}

	public UnitSearchItem getItem(int position) {
		return mArrayAdapter.getUnitSearchItem(position);
	}

	/**
	 * Clears the dialog if one exists.
	 */
	public void cancelDialog(){
		if (mAlertDialog != null){
			mAlertDialog.cancel();
		}
	}
}




