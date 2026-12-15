package com.stylistk.equateextend;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import com.stylistk.equateextend.unit.Unit;
import com.stylistk.equateextend.unit.UnitCurrency;
import com.stylistk.equateextend.unit.UnitType;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Shared home-currency preference and conversion helpers.  The calculator's
 * currency table already stores every rate relative to USD, so converting
 * between two currencies is just a ratio of their unit values.
 */
public final class CurrencyHelper {
	private static final String PREF_HOME_CURRENCY = "home_currency";
	private static final String CURRENCY_TYPE_KEY = "key_currency";

	/**
	 * Representative locale per currency, so amounts use the separators and
	 * grouping that readers of that currency expect (4.000,00 vs 4,000.00 vs
	 * 4,00,000).  Currencies not listed fall back to a matching system
	 * locale, then the device locale.
	 */
	private static final Map<String, String> CURRENCY_LOCALES = new HashMap<>();

	static {
		String[][] pairs = {
				{"USD", "en_US"}, {"EUR", "de_DE"}, {"GBP", "en_GB"},
				{"JPY", "ja_JP"}, {"CNY", "zh_CN"}, {"INR", "en_IN"},
				{"CAD", "en_CA"}, {"AUD", "en_AU"}, {"CHF", "de_CH"},
				{"BRL", "pt_BR"}, {"MXN", "es_MX"}, {"KRW", "ko_KR"},
				{"RUB", "ru_RU"}, {"TRY", "tr_TR"}, {"PLN", "pl_PL"},
				{"SEK", "sv_SE"}, {"NOK", "nb_NO"}, {"DKK", "da_DK"},
				{"CZK", "cs_CZ"}, {"HUF", "hu_HU"}, {"ILS", "he_IL"},
				{"ZAR", "en_ZA"}, {"SGD", "en_SG"}, {"HKD", "zh_HK"},
				{"NZD", "en_NZ"}, {"THB", "th_TH"}, {"IDR", "id_ID"},
				{"PHP", "en_PH"}, {"MYR", "ms_MY"}, {"VND", "vi_VN"}
		};
		for (String[] pair : pairs) CURRENCY_LOCALES.put(pair[0], pair[1]);
	}

	private CurrencyHelper() {
	}

	private static Locale toLocale(String tag) {
		String[] parts = tag.split("_");
		return parts.length > 1 ? new Locale(parts[0], parts[1]) : new Locale(parts[0]);
	}

	/** The locale that decides separators and grouping for a currency. */
	public static Locale localeFor(String code) {
		if (code != null) {
			String tag = CURRENCY_LOCALES.get(code);
			if (tag != null) return toLocale(tag);
			for (Locale locale : Locale.getAvailableLocales()) {
				try {
					if (code.equals(Currency.getInstance(locale).getCurrencyCode())
							&& DecimalFormatSymbols.getInstance(locale).getZeroDigit() == '0')
						return locale;
				} catch (Exception ignored) {
				}
			}
		}
		return Locale.getDefault();
	}

	private static DecimalFormat decimals(String code, String pattern) {
		return new DecimalFormat(pattern, DecimalFormatSymbols.getInstance(localeFor(code)));
	}

	/** A grouped amount, two decimals, in the currency's own notation. */
	public static String formatNumber(String code, double value) {
		return decimals(code, "#,##0.00").format(value);
	}

	/** A grouped amount with a third decimal only when it is not zero. */
	public static String formatNumberUpTo3(String code, double value) {
		return decimals(code, "#,##0.00#").format(value);
	}

	/** A plain editable amount, no grouping, in the currency's notation. */
	public static String plainNumber(String code, double value) {
		return decimals(code, "0.00").format(value);
	}

	/**
	 * Read an amount typed in a currency's notation.  The last separator
	 * counts as the decimal point when it has one or two digits after it;
	 * everything else (dots, commas, spaces, apostrophes) is grouping.
	 */
	public static double parseAmount(String code, String text) {
		if (text == null) return 0;
		String trimmed = text.trim();
		if (trimmed.isEmpty()) return 0;
		int lastDot = trimmed.lastIndexOf('.');
		int lastComma = trimmed.lastIndexOf(',');
		int decimal = Math.max(lastDot, lastComma);
		if (decimal >= 0 && trimmed.length() - decimal - 1 > 2) decimal = -1;
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < trimmed.length(); i++) {
			char ch = trimmed.charAt(i);
			if (Character.isDigit(ch)) sb.append(ch);
			else if (i == decimal) sb.append('.');
		}
		try {
			return Double.parseDouble(sb.toString());
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	/** An ungrouped measurement can have more than two decimal places. */
	public static double parseQuantity(String text) {
		if (text == null) return 0;
		String input = text.trim();
		StringBuilder number = new StringBuilder();
		boolean decimal = false;
		for (int i = 0; i < input.length(); i++) {
			char ch = input.charAt(i);
			int digit = Character.digit(ch, 10);
			if (digit >= 0) number.append(digit);
			else if (!decimal && (ch == '.' || ch == ',' || ch == '\u066B')) {
				number.append('.');
				decimal = true;
			} else return 0;
		}
		try {
			double value = Double.parseDouble(number.toString());
			return Double.isInfinite(value) ? 0 : value;
		} catch (NumberFormatException ignored) {
			return 0;
		}
	}

	/** The currency type that holds every fiat and crypto rate. */
	public static UnitType currencyType(Context context) {
		if (context == null) return null;
		Calculator calc = Calculator.getCalculator(context.getApplicationContext());
		if (calc == null) return null;
		return calc.getUnitTypeList().get(CURRENCY_TYPE_KEY);
	}

	/**
	 * Fiat currency codes the calculator knows, sorted alphabetically.
	 * Fraction currencies (cents, satoshi) and crypto are left out: they are
	 * not something a bill or a price tag is written in.
	 */
	public static List<String> getCurrencyCodes(Context context) {
		List<String> codes = new ArrayList<>();
		UnitType type = currencyType(context);
		if (type == null) return codes;
		for (int i = 0; i < type.size(); i++) {
			Unit unit = type.getUnit(i);
			if (!(unit instanceof UnitCurrency)) continue;
			UnitCurrency currency = (UnitCurrency) unit;
			if (currency.isCrypto() || currency.isFractionCurrency()) continue;
			String code = currency.getAbbreviation();
			if (code != null && !code.isEmpty() && !codes.contains(code)) codes.add(code);
		}
		Collections.sort(codes);
		return codes;
	}

	/** The user's home currency code, defaulting to the device locale's. */
	public static String getHomeCode(Context context) {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
		String saved = prefs.getString(PREF_HOME_CURRENCY, null);
		List<String> codes = getCurrencyCodes(context);
		if (saved != null && (codes.isEmpty() || codes.contains(saved))) return saved;
		if (codes.isEmpty()) return UnitCurrency.DEFAULT_CURRENCY;
		try {
			String localeCode = Currency.getInstance(Locale.getDefault()).getCurrencyCode();
			if (codes.contains(localeCode)) return localeCode;
		} catch (Exception ignored) {
		}
		if (codes.contains(UnitCurrency.DEFAULT_CURRENCY)) return UnitCurrency.DEFAULT_CURRENCY;
		return codes.get(0);
	}

	public static void putHomeCode(SharedPreferences.Editor editor, String code) {
		editor.putString(PREF_HOME_CURRENCY, code);
	}

	/** Display symbol for a currency code, falling back to the code itself. */
	public static String symbolFor(String code) {
		if (code == null || code.isEmpty()) return "$";
		try {
			String symbol = Currency.getInstance(code).getSymbol(Locale.getDefault());
			return symbol == null || symbol.isEmpty() ? code : symbol;
		} catch (Exception e) {
			return code;
		}
	}

	/** The "symbol / CODE" label used on currency buttons. */
	public static String labelFor(String code) {
		String symbol = symbolFor(code);
		return symbol.equals(code) ? code : symbol + " / " + code;
	}

	/**
	 * A symbol-led amount: "$12.34" for glyph symbols, but "AED 12.34" for
	 * letter-ending ones, which would otherwise run into the digits.
	 */
	public static String formatAmount(String code, double amount) {
		return withSymbol(code, formatNumber(code, amount));
	}

	/** Like {@link #formatAmount} but keeps a meaningful third decimal. */
	public static String formatPerUnit(String code, double amount) {
		return withSymbol(code, amount >= 1
				? formatNumber(code, amount) : formatNumberUpTo3(code, amount));
	}

	private static String withSymbol(String code, String number) {
		String symbol = symbolFor(code);
		boolean needsSpace = !symbol.isEmpty()
				&& Character.isLetter(symbol.charAt(symbol.length() - 1));
		return symbol + (needsSpace ? " " : "") + number;
	}

	/**
	 * Convert an amount from one currency to another using the calculator's
	 * rates.  Unknown currencies leave the amount unchanged.
	 */
	public static double convert(Context context, double amount,
	                             String fromCode, String toCode) {
		if (fromCode == null || toCode == null || fromCode.equals(toCode))
			return amount;
		UnitType type = currencyType(context);
		if (type == null) return amount;
		Unit from = type.getUnit(fromCode);
		Unit to = type.getUnit(toCode);
		if (from == null || to == null || from.getValue() == 0) return amount;
		return amount * to.getValue() / from.getValue();
	}

	/**
	 * Whether {@link #convert} would really convert between these codes.
	 * It silently returns the amount unchanged when a rate is missing, so
	 * callers that must not treat a missing rate as 1:1 check this first.
	 */
	public static boolean canConvert(Context context, String fromCode, String toCode) {
		if (fromCode == null || toCode == null) return false;
		if (fromCode.equals(toCode)) return true;
		UnitType type = currencyType(context);
		if (type == null) return false;
		Unit from = type.getUnit(fromCode);
		Unit to = type.getUnit(toCode);
		return from != null && to != null && from.getValue() != 0 && to.getValue() != 0;
	}
}
