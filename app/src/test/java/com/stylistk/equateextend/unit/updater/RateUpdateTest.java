package com.stylistk.equateextend.unit.updater;

import com.stylistk.equateextend.unit.UnitCurrency;
import com.stylistk.equateextend.unit.UnitType;
import com.stylistk.equateextend.unit.updater.CurrencyURLParser.CurrencyParseException;
import com.stylistk.equateextend.unit.updater.CurrencyURLParser.Entry;

import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class RateUpdateTest {
	private final UnitType currencies = new UnitType("Currency");
	private final UnitCurrency eur = new UnitCurrency("EUR", "Euros", 0.8);
	private final UnitCurrency btc = new UnitCurrency("BTC", "Bitcoin", 0.00002);
	private final UnitCurrency sat = new UnitCurrency("SAT", "Satoshi", 2000,
			new GregorianCalendar(), "BTC", 1E8);
	private final Date date = new Date(123456789L);
	private RateUpdate update;

	@Before public void setUp() {
		currencies.addUnit(new UnitCurrency("USD", "Dollars", 1));
		currencies.addUnit(eur);
		currencies.addUnit(new UnitCurrency("JPY", "Yen", 100));
		currencies.addUnit(sat);
		currencies.addUnit(btc);
		update = new RateUpdate(currencies);
	}

	private Map<String, Entry> quote(String code, double value) {
		Map<String, Entry> quotes = new HashMap<>();
		quotes.put(code, new Entry(value, code, date));
		return quotes;
	}

	@Test public void firstValidQuoteWinsAndLaterSourcesFillGaps() {
		update.fetch(Arrays.asList("frankfurter", "floatrates"), source -> {
			if ("frankfurter".equals(source)) return quote("EUR", 0.9);
			Map<String, Entry> fallback = quote("EUR", 0.95);
			fallback.put("JPY", new Entry(125, "JPY", date));
			return fallback;
		});
		// A stale batch can be discarded without touching rates or their dates.
		assertEquals(0.8, eur.getValue(), 0);
		assertTrue(update.applyTo(currencies));
		assertEquals(0.9, eur.getValue(), 0);
		assertEquals(125, currencies.getUnit("JPY").getValue(), 0);
		assertTrue(update.failures.isEmpty());
	}

	@Test public void cryptoStopsAfterFirstSuccessAndUpdatesFractionsRegardlessOfUnitOrder() {
		List<String> calls = new ArrayList<>();
		update.fetch(Arrays.asList("kraken", "coinbase", "gemini"), source -> {
			calls.add(source);
			if ("kraken".equals(source)) throw new IOException();
			return quote("BTC", 0.00001);
		});
		assertEquals(Arrays.asList("kraken", "coinbase"), calls);
		assertEquals(Collections.singletonList("kraken"), update.failures);
		assertTrue(update.applyTo(currencies));
		assertEquals(0.00001, btc.getValue(), 0);
		assertEquals(1000, sat.getValue(), 1e-9);
		assertEquals(date, sat.getUpdateDate());
	}

	@Test public void fiatOnlyRefreshReconcilesStaleFractionsWithoutRedatingBitcoin() {
		Date bitcoinDate = btc.getUpdateDate();
		sat.setValue(12.0);
		sat.setUpdateDate(new Date(1));
		update.fetch(Arrays.asList("frankfurter", "kraken"),
				key -> "frankfurter".equals(key) ? quote("EUR", 0.91) : null);
		assertTrue(update.applyTo(currencies));
		assertEquals(1e8, sat.getValue() / btc.getValue(), 1e-6);
		assertEquals(bitcoinDate, sat.getUpdateDate());
		assertEquals(bitcoinDate, btc.getUpdateDate());
		assertEquals(date, eur.getUpdateDate());
	}

	@Test public void allFailuresLeaveRatesAndTimestampsAlone() {
		Date previous = eur.getUpdateDate();
		List<String> sources = Arrays.asList("floatrates", "frankfurter", "openerapi", "binance");
		update.fetch(sources, source -> {
			switch (source) {
				case "floatrates": throw new IOException();
				case "frankfurter": throw new CurrencyParseException("Invalid response");
				case "openerapi": return Collections.emptyMap();
				default: return null;
			}
		});
		assertFalse(update.applyTo(currencies));
		assertEquals(sources, update.failures);
		assertEquals(0.8, eur.getValue(), 0);
		assertEquals(previous, eur.getUpdateDate());
	}

	@Test public void invalidQuotesDoNotBlockAFallback() {
		update.fetch(Arrays.asList("floatrates", "openerapi", "binance", "coinbase"), source -> {
			switch (source) {
				case "floatrates": return quote("EUR", Double.NaN);
				case "openerapi": return quote("EUR", 0.85);
				case "binance": return quote("BTC", Double.POSITIVE_INFINITY);
				default: return quote("BTC", 0.00003);
			}
		});
		assertTrue(update.applyTo(currencies));
		assertEquals(Arrays.asList("floatrates", "binance"), update.failures);
		assertEquals(0.85, eur.getValue(), 0);
		assertEquals(0.00003, btc.getValue(), 0);
	}

	@Test public void wrongCategoryBaseAndNonPositiveRatesCannotCountAsSuccess() {
		update.fetch(Arrays.asList("floatrates", "frankfurter", "openerapi", "binance", "gemini"),
				source -> {
					switch (source) {
						case "floatrates": return quote("BTC", 1);
						case "frankfurter": return quote("USD", 42);
						case "openerapi": return quote("EUR", -1);
						case "binance": return quote("EUR", 1);
						default: return quote("BTC", 0);
					}
				});
		assertFalse(update.applyTo(currencies));
		assertEquals(5, update.failures.size());
		assertEquals(1, currencies.getUnit("USD").getValue(), 0);
	}
}
