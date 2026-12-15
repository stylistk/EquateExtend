package com.stylistk.equateextend;

import junit.framework.TestCase;

/**
 * Accuracy checks for the currency-aware number formatting and parsing.
 * These are pure Java, no Android context involved.
 */
public class CurrencyFormatTest extends TestCase {

	public void testGroupingAndDecimalPerCurrency() {
		assertEquals("1,234.56", CurrencyHelper.formatNumber("USD", 1234.56));
		assertEquals("1.234,56", CurrencyHelper.formatNumber("EUR", 1234.56));
		// Swiss grouping uses a typographic apostrophe, not the ASCII one.
		assertEquals("1\u2019234.56", CurrencyHelper.formatNumber("CHF", 1234.56));
	}

	public void testThirdDecimalOnlyWhenMeaningful() {
		assertEquals("0.25", CurrencyHelper.formatNumberUpTo3("USD", 0.25));
		assertEquals("0.083", CurrencyHelper.formatNumberUpTo3("USD", 1 / 12.0));
	}

	public void testParseAcceptsEitherSeparatorSystem() {
		assertEquals(1234.56, CurrencyHelper.parseAmount("USD", "1,234.56"), 1e-9);
		assertEquals(1234.56, CurrencyHelper.parseAmount("EUR", "1.234,56"), 1e-9);
		assertEquals(4.5, CurrencyHelper.parseAmount("EUR", "4,5"), 1e-9);
		assertEquals(4.5, CurrencyHelper.parseAmount("USD", "4.5"), 1e-9);
	}

	public void testThousandsSeparatorIsNotADecimal() {
		// Three digits after the last separator means grouping.
		assertEquals(1000.0, CurrencyHelper.parseAmount("USD", "1.000"), 1e-9);
		assertEquals(1000.0, CurrencyHelper.parseAmount("EUR", "1,000"), 1e-9);
	}

	public void testQuantityRetainsPrecisionIndependentOfMoneyGrouping() {
		assertEquals(0.125, CurrencyHelper.parseQuantity("0.125"), 0);
		assertEquals(0.125, CurrencyHelper.parseQuantity("0,125"), 0);
		assertEquals(1.0, CurrencyHelper.parseQuantity("1.000"), 0);
		assertEquals(0.00025, CurrencyHelper.parseQuantity(".00025"), 0);
		assertEquals(0.0, CurrencyHelper.parseQuantity("1.2.3"), 0);
		assertEquals(0.0, CurrencyHelper.parseQuantity(""), 0);
		assertEquals(0.125, CurrencyHelper.parseQuantity("٠٫١٢٥"), 0);
	}

	public void testIdenticalWeightsRankByPrice() {
		double a = CurrencyHelper.parseAmount("USD", "5") / CurrencyHelper.parseQuantity("0.125");
		double b = CurrencyHelper.parseAmount("USD", "4") / (CurrencyHelper.parseQuantity("125") * .001);
		assertEquals(40.0, a, 0);
		assertEquals(32.0, b, 0);
		assertTrue(b < a);
	}

	public void testEmptyAndJunkParseToZero() {
		assertEquals(0.0, CurrencyHelper.parseAmount("USD", ""), 1e-9);
		assertEquals(0.0, CurrencyHelper.parseAmount("USD", "abc"), 1e-9);
	}

	public void testPlainNumberHasNoGrouping() {
		assertEquals("1234.50", CurrencyHelper.plainNumber("USD", 1234.5));
		assertEquals("1234,50", CurrencyHelper.plainNumber("EUR", 1234.5));
	}
}
