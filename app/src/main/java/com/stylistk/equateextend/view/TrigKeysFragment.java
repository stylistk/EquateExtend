package com.stylistk.equateextend.view;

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
import com.stylistk.equateextend.math.TrigFunctions;

import java.util.List;

/**
 * The Trig page of the unit strip.  It reuses the ten circular convert keys:
 * nine trig functions plus a DEG/RAD key that switches the solver's angle
 * mode.  The catalog fits the page exactly, so there is no overflow key.
 */
public class TrigKeysFragment extends Fragment {
	private static final int SLOTS = 10;
	private static final int[] BUTTON_IDS = {
		R.id.convert_button1, R.id.convert_button2, R.id.convert_button3,
		R.id.convert_button4, R.id.convert_button5,
		R.id.convert_button6, R.id.convert_button7, R.id.convert_button8,
		R.id.convert_button9, R.id.convert_button10
	};

	private Calculator mCalc;
	private SharedPreferences mPrefs;
	private Button mModeButton;

	public static TrigKeysFragment newInstance() {
		return new TrigKeysFragment();
	}

	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle savedInstanceState) {
		View v = inflater.inflate(R.layout.fragment_convert_keys, parent, false);
		mCalc = Calculator.getCalculator(getActivity());
		mPrefs = PreferenceManager.getDefaultSharedPreferences(getActivity());

		Button[] buttons = new Button[SLOTS];
		for (int i = 0; i < SLOTS; i++)
			buttons[i] = v.findViewById(BUTTON_IDS[i]);

		// The last key is always the angle-mode switch.
		List<MathFunctions.Fn> catalog = TrigFunctions.getCatalog();
		int fnKeys = Math.min(catalog.size(), SLOTS - 1);
		for (int i = 0; i < fnKeys; i++) {
			final MathFunctions.Fn fn = catalog.get(i);
			Button b = buttons[i];
			b.setVisibility(View.VISIBLE);
			b.setText(fn.label);
			b.setOnClickListener(view -> useFunction(fn));
		}
		for (int i = fnKeys; i < SLOTS - 1; i++)
			buttons[i].setVisibility(View.INVISIBLE);

		mModeButton = buttons[SLOTS - 1];
		mModeButton.setVisibility(View.VISIBLE);
		mModeButton.setOnClickListener(view -> toggleAngleMode());
		updateModeLabel();
		StyleHelper.applyTree(v);
		return v;
	}

	private void useFunction(MathFunctions.Fn fn) {
		mCalc.parseKeyPressed(fn.token);
		if (getActivity() instanceof CalcActivity)
			((CalcActivity) getActivity()).updateScreen(false);
	}

	private boolean isDegrees() {
		return mPrefs.getBoolean(TrigFunctions.PREF_ANGLE_DEGREES, true);
	}

	private void toggleAngleMode() {
		boolean degrees = !isDegrees();
		mPrefs.edit().putBoolean(TrigFunctions.PREF_ANGLE_DEGREES, degrees).apply();
		mCalc.setAngleDegrees(degrees);
		updateModeLabel();
		if (getActivity() instanceof CalcActivity)
			((CalcActivity) getActivity()).updateScreen(false);
	}

	private void updateModeLabel() {
		boolean degrees = isDegrees();
		mModeButton.setText(degrees ? "DEG" : "RAD");
		mModeButton.setContentDescription(
				  degrees ? "Degrees, tap for radians" : "Radians, tap for degrees");
	}
}
