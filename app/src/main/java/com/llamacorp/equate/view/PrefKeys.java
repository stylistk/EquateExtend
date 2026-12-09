package com.stylistk.equateextend.view;

/**
 * Shared preference keys used by the calculator and its dialogs.
 *
 * These used to live on SettingsActivity; they are kept here so the settings
 * screen can be removed without breaking the unit selector or rate updater.
 */
public final class PrefKeys {
	public static final String UNIT_TYPE_PREF_KEY = "unit_type_prefs";
	public static final String RATE_SOURCE_PRIORITY_PREF_KEY = "rate_source_priority";
	public static final String RATE_SOURCE_FIAT_PRIORITY_KEY = "rate_source_fiat_priority";
	public static final String RATE_SOURCE_CRYPTO_PRIORITY_KEY = "rate_source_crypto_priority";

	private PrefKeys() {
	}
}
