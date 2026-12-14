package com.stylistk.equateextend.math;

import java.util.ArrayList;
import java.util.List;

/**
 * Catalog of functions offered on the fx page.  Each entry knows the short
 * label shown on a key, the token inserted into the expression, and a long
 * name for the picker.
 */
public final class MathFunctions {
	/** Sentinel page key for the fx page in the unit strip order. */
	public static final String FX_PAGE_KEY = "__fx__";
	public static final String FX_TAB_TITLE = "\u0192x";
	/** Every math page key, in the default strip order (Trig ahead of fx). */
	public static final String[] PAGE_KEYS = {
			  TrigFunctions.TRIG_PAGE_KEY, FX_PAGE_KEY
	};
	// Shared preferences used by the strip and the unit view dialog.
	public static final String PREF_PAGE_ORDER = "unit_page_order";
	public static final String PREF_FX_ENABLED = "fx_page_enabled";
	public static final String PREF_FX_ORDER = "fx_order";

	public static final class Fn {
		public final String id;
		public final String label;
		public final String token;
		public final String name;

		Fn(String id, String label, String token, String name) {
			this.id = id;
			this.label = label;
			this.token = token;
			this.name = name;
		}
	}

	private static final List<Fn> CATALOG = new ArrayList<>();

	static {
		add("sqrt", "\u221Ax", "sqrt(", "Square root");
		add("square", "x\u00B2", "^2", "Square");
		add("power", "x\u02B8", "^", "Power");
		add("inv", "1/x", "i", "Reciprocal");
		add("cbrt", "\u221Bx", "cbrt(", "Cube root");
		add("pi", "\u03C0", "pi", "Pi");
		add("e", "e", "eu", "Euler's number");
		add("ln", "ln", "ln(", "Natural log");
		add("log", "log", "log(", "Log base 10");
		add("exp", "e\u02E3", "exp(", "e to the power x");
	}

	private MathFunctions() {}

	/** Whether a page key belongs to a math page rather than a unit type. */
	public static boolean isMathPageKey(String key) {
		for (String pageKey : PAGE_KEYS)
			if (pageKey.equals(key)) return true;
		return false;
	}

	/** The short tab title for a math page key, used on the unit strip. */
	public static String getPageTitle(String key) {
		return TrigFunctions.TRIG_PAGE_KEY.equals(key)
				  ? TrigFunctions.TRIG_TAB_TITLE : FX_TAB_TITLE;
	}

	/** The full title for a math page key, used in the Unit View list. */
	public static String getPageLongTitle(String key) {
		return TrigFunctions.TRIG_PAGE_KEY.equals(key)
				  ? TrigFunctions.TRIG_VIEW_TITLE : FX_TAB_TITLE;
	}

	private static void add(String id, String label, String token, String name) {
		CATALOG.add(new Fn(id, label, token, name));
	}

	public static List<Fn> getCatalog() {
		return new ArrayList<>(CATALOG);
	}

	public static Fn getById(String id) {
		for (Fn fn : CATALOG)
			if (fn.id.equals(id)) return fn;
		return null;
	}

	public static List<String> defaultOrder() {
		List<String> ids = new ArrayList<>();
		for (Fn fn : CATALOG) ids.add(fn.id);
		return ids;
	}
}
