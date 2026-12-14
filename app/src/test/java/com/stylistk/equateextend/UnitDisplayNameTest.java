package com.stylistk.equateextend;

import static org.junit.Assert.assertEquals;

import com.stylistk.equateextend.unit.Unit;

import org.junit.Test;

/** Only country names and qualifiers keep a capital in history unit text. */
public class UnitDisplayNameTest {

	@Test
	public void unitWordsStayLowercase() {
		assertEquals("bitcoins", Unit.displayLongName("Bitcoins"));
		assertEquals("dollars", Unit.displayLongName("Dollars"));
	}

	@Test
	public void countryNamesAreCapitalized() {
		assertEquals("Hong Kong dollars", Unit.displayLongName("Hong Kong Dollars"));
		assertEquals("Japanese yen", Unit.displayLongName("Japanese Yen"));
		assertEquals("United Arab Emirates dirham",
				  Unit.displayLongName("United Arab Emirates Dirham"));
	}

	@Test
	public void parentheticalQualifiersAreCapitalized() {
		assertEquals("teaspoons (metric/UK)",
				  Unit.displayLongName("Teaspoons (metric/UK)"));
		assertEquals("gallons (US)", Unit.displayLongName("Gallons (US)"));
	}

	@Test
	public void nonCountryWordsStayLowercase() {
		assertEquals("Bosnia-Herzegovina convertible mark",
				  Unit.displayLongName("Bosnia-Herzegovina Convertible Mark"));
		assertEquals("El Salvador colon (obsolete)",
				  Unit.displayLongName("El Salvador Colon (obsolete)"));
	}

	@Test
	public void connectingWordsStayLowercase() {
		assertEquals("speed of sound", Unit.displayLongName("Speed of Sound"));
		assertEquals("inches of mercury", Unit.displayLongName("Inches of Mercury"));
		assertEquals("British thermal unit",
				  Unit.displayLongName("British Thermal Unit"));
	}
}
