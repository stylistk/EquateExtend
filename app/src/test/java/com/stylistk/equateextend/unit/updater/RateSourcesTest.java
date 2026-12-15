package com.stylistk.equateextend.unit.updater;

import android.content.SharedPreferences;

import com.stylistk.equateextend.view.PrefKeys;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class RateSourcesTest {
	private final SharedPreferences prefs = mock(SharedPreferences.class);
	private final SharedPreferences.Editor editor = mock(SharedPreferences.Editor.class);

	@Before public void defaults() {
		when(prefs.getString(anyString(), anyString())).thenAnswer(call -> call.getArgument(1));
		when(prefs.getBoolean(anyString(), eq(true))).thenReturn(true);
	}

	@Test public void categoryOrderOverridesLegacyAndFiltersInvalidKeys() {
		when(prefs.getString(PrefKeys.RATE_SOURCE_PRIORITY_PREF_KEY, ""))
				.thenReturn("kraken,openerapi,frankfurter,kraken,removed");
		when(prefs.getString(eq(PrefKeys.RATE_SOURCE_FIAT_PRIORITY_KEY), anyString()))
				.thenReturn("frankfurter,binance,removed,frankfurter");
		when(prefs.getBoolean("coinbase", true)).thenReturn(false);
		RateSources sources = new RateSources(prefs);
		assertEquals(Arrays.asList("frankfurter", "floatrates", "openerapi",
				"kraken", "binance", "coinpaprika", "cryptocom", "gemini"), sources.enabledSources());
	}

	@Test public void draftAndRunningHealthCheckAreIndependentOfSavedPreferences() {
		RateSources draft = new RateSources(prefs);
		draft.setEnabled("floatrates", false);
		Collections.swap(draft.cryptoOrder, 0, 5);
		List<String> checking = draft.enabledSources();
		draft.setEnabled("floatrates", true);
		Collections.swap(draft.cryptoOrder, 0, 5);

		assertFalse(checking.contains("floatrates"));
		assertEquals("kraken", checking.get(2));
		assertTrue(new RateSources(prefs).isEnabled("floatrates"));
		verify(prefs, never()).edit();
		assertFalse(draft.writeChanges(prefs, editor));
		verifyNoInteractions(editor);
	}

	@Test public void changedSelectionAndOrderShareTheCallersEditor() {
		when(prefs.getBoolean("binance", true)).thenReturn(false);
		RateSources draft = new RateSources(prefs);
		draft.setEnabled("binance", true);
		draft.setEnabled("floatrates", false);
		Collections.swap(draft.fiatOrder, 0, 2);
		Collections.swap(draft.cryptoOrder, 0, 5);

		assertTrue(draft.writeChanges(prefs, editor));
		verify(editor).putString(PrefKeys.RATE_SOURCE_FIAT_PRIORITY_KEY, "openerapi,frankfurter,floatrates");
		verify(editor).putString(PrefKeys.RATE_SOURCE_CRYPTO_PRIORITY_KEY,
				"kraken,coinpaprika,coinbase,cryptocom,gemini,binance");
		verify(editor).putBoolean("floatrates", false);
		verify(editor).putBoolean("binance", true);
		verifyNoMoreInteractions(editor);
	}

	@Test public void movingDisabledSourceSavesItsPositionWithoutRefetching() {
		when(prefs.getBoolean("floatrates", true)).thenReturn(false);
		RateSources draft = new RateSources(prefs);
		Collections.swap(draft.fiatOrder, 0, 1);
		assertFalse(draft.writeChanges(prefs, editor));
		verify(editor).putString(PrefKeys.RATE_SOURCE_FIAT_PRIORITY_KEY, "frankfurter,floatrates,openerapi");
	}

	@Test public void disablingAllSourcesDoesNotRestoreDefaults() {
		RateSources draft = new RateSources(prefs);
		for (String key : draft.enabledSources()) draft.setEnabled(key, false);
		assertTrue(draft.enabledSources().isEmpty());
		assertTrue(draft.writeChanges(prefs, editor));
	}
}
