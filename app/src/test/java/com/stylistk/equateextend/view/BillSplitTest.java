package com.stylistk.equateextend.view;

import org.junit.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;

public class BillSplitTest {
	@Test public void invalidPeopleDoNotReuseThePreviousDivisor() {
		assertEquals(2, BillSplitDialogBuilder.parsePeople("2"));
		assertEquals(0, BillSplitDialogBuilder.parsePeople("0"));
		assertEquals(0, BillSplitDialogBuilder.parsePeople(""));
		assertEquals(0, BillSplitDialogBuilder.parsePeople("2147483648"));
		assertEquals(1, BillSplitDialogBuilder.parsePeople("1"));
	}

	@Test public void sharedOnlyIncludesTaxAndTip() {
		Map<String, Double> result = BillSplitDialogBuilder.proportionalShares(
				Collections.emptyMap(), 100, 100, 115);
		assertEquals(Collections.singletonMap("(Shared)", 115.0), result);
	}

	@Test public void namedItemsKeepProportionalExtrasAndEvenSharedPortions() {
		Map<String, Double> items = new LinkedHashMap<>();
		items.put("Alex", 20.0);
		items.put("Sam", 60.0);
		Map<String, Double> result = BillSplitDialogBuilder.proportionalShares(items, 20, 100, 115);
		assertEquals(34.5, result.get("Alex"), 1e-9);
		assertEquals(80.5, result.get("Sam"), 1e-9);
	}
}
