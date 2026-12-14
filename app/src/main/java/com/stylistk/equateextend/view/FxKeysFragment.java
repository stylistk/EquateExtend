package com.stylistk.equateextend.view;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.fragment.app.Fragment;

import com.stylistk.equateextend.Calculator;
import com.stylistk.equateextend.R;
import com.stylistk.equateextend.math.MathFunctions;

import java.util.ArrayList;
import java.util.List;

/**
 * The fx page of the unit strip.  It reuses the ten circular convert keys:
 * tapping a key inserts its function, long-pressing swaps which function the
 * key holds, and when more than ten functions are available the last key
 * becomes a "more" button.
 */
public class FxKeysFragment extends Fragment {
	private static final int SLOTS = 10;
	private static final int[] BUTTON_IDS = {
		R.id.convert_button1, R.id.convert_button2, R.id.convert_button3,
		R.id.convert_button4, R.id.convert_button5,
		R.id.convert_button6, R.id.convert_button7, R.id.convert_button8,
		R.id.convert_button9, R.id.convert_button10
	};

	private Calculator mCalc;
	private SharedPreferences mPrefs;
	private final List<MathFunctions.Fn> mOrder = new ArrayList<>();
	private final Button[] mButtons = new Button[SLOTS];
	private int mNumKeys;

	public static FxKeysFragment newInstance() {
		return new FxKeysFragment();
	}

	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle savedInstanceState) {
		View v = inflater.inflate(R.layout.fragment_convert_keys, parent, false);
		mCalc = Calculator.getCalculator(getActivity());
		mPrefs = PreferenceManager.getDefaultSharedPreferences(getActivity());

		for (int i = 0; i < SLOTS; i++)
			mButtons[i] = v.findViewById(BUTTON_IDS[i]);

		loadOrder();
		bindButtons();
		StyleHelper.applyTree(v);
		return v;
	}

	/** Load the saved key order, filling in any catalog function not saved. */
	private void loadOrder() {
		mOrder.clear();
		String raw = mPrefs.getString(MathFunctions.PREF_FX_ORDER, null);
		if (raw != null) {
			for (String id : raw.split(",")) {
				MathFunctions.Fn fn = MathFunctions.getById(id);
				if (fn != null && !containsId(fn.id)) mOrder.add(fn);
			}
		}
		for (MathFunctions.Fn fn : MathFunctions.getCatalog())
			if (!containsId(fn.id)) mOrder.add(fn);
	}

	private boolean containsId(String id) {
		for (MathFunctions.Fn fn : mOrder)
			if (fn.id.equals(id)) return true;
		return false;
	}

	private void saveOrder() {
		StringBuilder sb = new StringBuilder();
		for (MathFunctions.Fn fn : mOrder) {
			if (sb.length() > 0) sb.append(',');
			sb.append(fn.id);
		}
		mPrefs.edit().putString(MathFunctions.PREF_FX_ORDER, sb.toString()).apply();
	}

	private void bindButtons() {
		final boolean overflow = mOrder.size() > SLOTS;
		mNumKeys = overflow ? SLOTS - 1 : Math.min(mOrder.size(), SLOTS);

		for (int i = 0; i < mNumKeys; i++) {
			final int pos = i;
			Button b = mButtons[i];
			b.setVisibility(View.VISIBLE);
			b.setText(mOrder.get(i).label);
			b.setOnClickListener(v -> useFunction(mOrder.get(pos)));
			// Swapping keys only makes sense when some function is off the
			// page. With no overflow, a long press should do nothing.
			if (overflow) {
				b.setOnLongClickListener(v -> {
					showSwapPicker(pos);
					return true;
				});
			} else {
				b.setOnLongClickListener(null);
			}
		}

		if (overflow) {
			Button more = mButtons[SLOTS - 1];
			more.setVisibility(View.VISIBLE);
			more.setText(getString(R.string.more_button));
			more.setOnClickListener(v -> showMorePicker());
			more.setOnLongClickListener(null);
		} else {
			for (int i = mNumKeys; i < SLOTS; i++)
				mButtons[i].setVisibility(View.INVISIBLE);
		}
	}

	private void useFunction(MathFunctions.Fn fn) {
		mCalc.parseKeyPressed(fn.token);
		if (getActivity() instanceof CalcActivity)
			((CalcActivity) getActivity()).updateScreen(false);
	}

	/** Swap the function on one key with any catalog function. */
	private void showSwapPicker(final int pos) {
		final List<MathFunctions.Fn> catalog = MathFunctions.getCatalog();
		String[] labels = new String[catalog.size()];
		for (int i = 0; i < catalog.size(); i++)
			labels[i] = catalog.get(i).label + "  " + catalog.get(i).name;

		AlertDialog swap = new AlertDialog.Builder(getActivity(), R.style.AppTheme_Dialog)
				  .setTitle(mOrder.get(pos).name)
				  .setItems(labels, (dialog, which) -> {
					  MathFunctions.Fn chosen = catalog.get(which);
					  int other = -1;
					  for (int i = 0; i < mOrder.size(); i++)
						  if (mOrder.get(i).id.equals(chosen.id)) other = i;
					  if (other >= 0 && other != pos) {
						  MathFunctions.Fn tmp = mOrder.get(pos);
						  mOrder.set(pos, mOrder.get(other));
						  mOrder.set(other, tmp);
						  saveOrder();
						  bindButtons();
					  }
				  })
				  .show();
		StyleHelper.applyDialog(swap);
	}

	/** Overflow picker: use any function that did not fit on the page. */
	private void showMorePicker() {
		final List<MathFunctions.Fn> hidden = new ArrayList<>();
		for (int i = SLOTS - 1; i < mOrder.size(); i++) hidden.add(mOrder.get(i));
		String[] labels = new String[hidden.size()];
		for (int i = 0; i < hidden.size(); i++)
			labels[i] = hidden.get(i).label + "  " + hidden.get(i).name;

		AlertDialog more = new AlertDialog.Builder(getActivity(), R.style.AppTheme_Dialog)
				  .setTitle(R.string.more_button)
				  .setItems(labels, (dialog, which) -> useFunction(hidden.get(which)))
				  .show();
		StyleHelper.applyDialog(more);
	}
}
