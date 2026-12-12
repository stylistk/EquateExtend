package com.stylistk.equateextend.math;

import java.util.ArrayList;
import java.util.List;

/**
 * Catalog of functions offered on the Trig page, plus the page and
 * angle-mode preferences shared with the calculator.
 */
public final class TrigFunctions {
	/** Sentinel page key for the Trig page in the unit strip order. */
	public static final String TRIG_PAGE_KEY = "__trig__";
	public static final String TRIG_TAB_TITLE = "Trig";
	/** Full name shown in the Unit View list, where there is room for it. */
	public static final String TRIG_VIEW_TITLE = "Trigonometry";
	// Shared preferences for the page and its angle mode.
	public static final String PREF_TRIG_ENABLED = "trig_page_enabled";
	public static final String PREF_ANGLE_DEGREES = "trig_angle_degrees";

	private static final List<MathFunctions.Fn> CATALOG = new ArrayList<>();

	static {
		// Direct functions fill the first row; inverses and tanh share the
		// second, with the angle-mode key last.
		add("sin", "sin", "sin(", "Sine");
		add("cos", "cos", "cos(", "Cosine");
		add("tan", "tan", "tan(", "Tangent");
		add("sinh", "sinh", "sinh(", "Hyperbolic sine");
		add("cosh", "cosh", "cosh(", "Hyperbolic cosine");
		add("asin", "sin\u207B\u00B9", "asin(", "Inverse sine");
		add("acos", "cos\u207B\u00B9", "acos(", "Inverse cosine");
		add("atan", "tan\u207B\u00B9", "atan(", "Inverse tangent");
		add("tanh", "tanh", "tanh(", "Hyperbolic tangent");
	}

	private TrigFunctions() {}

	private static void add(String id, String label, String token, String name) {
		CATALOG.add(new MathFunctions.Fn(id, label, token, name));
	}

	public static List<MathFunctions.Fn> getCatalog() {
		return new ArrayList<>(CATALOG);
	}

	public static MathFunctions.Fn getById(String id) {
		for (MathFunctions.Fn fn : CATALOG)
			if (fn.id.equals(id)) return fn;
		return null;
	}

	public static List<String> defaultOrder() {
		List<String> ids = new ArrayList<>();
		for (MathFunctions.Fn fn : CATALOG) ids.add(fn.id);
		return ids;
	}
}
