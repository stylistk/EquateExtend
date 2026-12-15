package com.stylistk.equateextend.unit.updater;

import android.content.SharedPreferences;

import com.stylistk.equateextend.view.PrefKeys;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Editable snapshot shared by the currency dialog and the rate updater. */
public final class RateSources {
	private static final List<String> FIAT = Arrays.asList(
			"floatrates", "frankfurter", "openerapi");
	private static final List<String> CRYPTO = Arrays.asList(
			"binance", "coinpaprika", "coinbase", "cryptocom", "gemini", "kraken");

	public final List<String> fiatOrder;
	public final List<String> cryptoOrder;
	private final Set<String> disabled = new HashSet<>();

	public RateSources(SharedPreferences prefs) {
		// Before the two lists were split, both categories shared one order.
		String legacy = prefs.getString(PrefKeys.RATE_SOURCE_PRIORITY_PREF_KEY, "");
		fiatOrder = loadOrder(prefs.getString(PrefKeys.RATE_SOURCE_FIAT_PRIORITY_KEY, legacy), FIAT);
		cryptoOrder = loadOrder(prefs.getString(PrefKeys.RATE_SOURCE_CRYPTO_PRIORITY_KEY, legacy), CRYPTO);
		for (String key : allSources()) {
			if (!prefs.getBoolean(key, true)) disabled.add(key);
		}
	}

	private static List<String> loadOrder(String saved, List<String> defaults) {
		List<String> order = new ArrayList<>();
		for (String key : saved.split(",")) {
			if (defaults.contains(key) && !order.contains(key)) order.add(key);
		}
		for (String key : defaults) {
			if (!order.contains(key)) order.add(key);
		}
		return order;
	}

	static boolean isFiat(String key) {
		return FIAT.contains(key);
	}

	static boolean hasFiat(List<String> selected) {
		return !Collections.disjoint(FIAT, selected);
	}

	static boolean hasCrypto(List<String> selected) {
		return !Collections.disjoint(CRYPTO, selected);
	}

	public boolean isEnabled(String key) {
		return !disabled.contains(key);
	}

	public void setEnabled(String key, boolean enabled) {
		if (enabled) disabled.remove(key);
		else disabled.add(key);
	}

	private List<String> allSources() {
		List<String> all = new ArrayList<>(fiatOrder);
		all.addAll(cryptoOrder);
		return all;
	}

	/** A detached list so an in-flight check never observes subsequent edits. */
	public List<String> enabledSources() {
		List<String> enabled = allSources();
		enabled.removeAll(disabled);
		return enabled;
	}

	/** Stage only changed preferences. Return whether a refresh is needed. */
	public boolean writeChanges(SharedPreferences prefs, SharedPreferences.Editor editor) {
		RateSources saved = new RateSources(prefs);
		if (!fiatOrder.equals(saved.fiatOrder))
			editor.putString(PrefKeys.RATE_SOURCE_FIAT_PRIORITY_KEY, join(fiatOrder));
		if (!cryptoOrder.equals(saved.cryptoOrder))
			editor.putString(PrefKeys.RATE_SOURCE_CRYPTO_PRIORITY_KEY, join(cryptoOrder));
		for (String key : allSources()) {
			if (isEnabled(key) != saved.isEnabled(key)) editor.putBoolean(key, isEnabled(key));
		}
		return !enabledSources().equals(saved.enabledSources());
	}

	private static String join(List<String> order) {
		StringBuilder result = new StringBuilder();
		for (String key : order) {
			if (result.length() > 0) result.append(',');
			result.append(key);
		}
		return result.toString();
	}
}
