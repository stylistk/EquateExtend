package com.stylistk.equateextend.unit.updater;

import com.stylistk.equateextend.unit.Unit;
import com.stylistk.equateextend.unit.UnitCurrency;
import com.stylistk.equateextend.unit.UnitType;
import com.stylistk.equateextend.unit.updater.CurrencyURLParser.CurrencyParseException;
import com.stylistk.equateextend.unit.updater.CurrencyURLParser.Entry;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Collect quotes in priority order without changing the live calculator during I/O. */
final class RateUpdate {
	interface Loader {
		Map<String, Entry> load(String source) throws IOException, CurrencyParseException;
	}

	private final Set<String> fiat = new HashSet<>();
	private final Set<String> crypto = new HashSet<>();
	private final Map<String, Entry> rates = new HashMap<>();
	final List<String> failures = new ArrayList<>();

	RateUpdate(UnitType currencies) {
		for (int i = 0; i < currencies.size(); i++) {
			Unit unit = currencies.getUnitPosInUnitArray(i);
			if (!(unit instanceof UnitCurrency)) continue;
			UnitCurrency currency = (UnitCurrency) unit;
			if (currency.isFractionCurrency()) continue;
			(currency.isCrypto() ? crypto : fiat).add(currency.getAbbreviation());
		}
	}

	void fetch(List<String> sources, Loader loader) {
		for (String source : sources) {
			boolean isFiat = RateSources.isFiat(source);
			Set<String> codes = isFiat ? fiat : crypto;
			if (codes.isEmpty()) continue;
			// All current crypto parsers quote BTC only. The others are fallbacks.
			if (!isFiat && rates.containsKey("BTC")) continue;
			try {
				if (merge(codes, loader.load(source))) continue;
			} catch (IOException | CurrencyParseException ignored) {
				// Report this source and continue down the priority list.
			}
			failures.add(source);
		}
	}

	private boolean merge(Set<String> codes, Map<String, Entry> quotes) {
		if (quotes == null) return false;
		boolean usable = false;
		for (String code : codes) {
			Entry entry = quotes.get(code);
			if (!valid(entry)) continue;
			usable = true;
			// Lower priority providers may fill gaps but never replace a quote.
			if (!rates.containsKey(code)) rates.put(code, entry);
		}
		return usable;
	}

	static boolean valid(Entry entry) {
		// USD is the fixed base, not evidence that any exchange rate was fetched.
		return entry != null && !UnitCurrency.DEFAULT_CURRENCY.equals(entry.symbol)
				&& entry.price > 0 && !Double.isInfinite(entry.price) && entry.date != null;
	}

	/** Publish a complete batch on the main thread, including derived units. */
	boolean applyTo(UnitType currencies) {
		if (rates.isEmpty()) return false;
		for (int i = 0; i < currencies.size(); i++) {
			Unit unit = currencies.getUnitPosInUnitArray(i);
			if (!(unit instanceof UnitCurrency)) continue;
			UnitCurrency currency = (UnitCurrency) unit;
			boolean fraction = currency.isFractionCurrency();
			Entry quote = rates.get(fraction ? currency.getFractionParent() : currency.getAbbreviation());
			if (quote == null) continue;
			if (fraction) currency.updateFractionalValue(quote.price);
			else currency.setValue(quote.price);
			currency.setUpdateDate(quote.date);
		}
		return true;
	}
}
