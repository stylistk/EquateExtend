package com.stylistk.equateextend.unit.updater;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.preference.PreferenceManager;
import android.text.TextUtils;

import com.stylistk.equateextend.R;
import com.stylistk.equateextend.unit.UnitType;
import com.stylistk.equateextend.unit.updater.CurrencyURLParser.CurrencyParseException;
import com.stylistk.equateextend.unit.updater.CurrencyURLParser.Entry;
import com.stylistk.equateextend.view.ViewUtils;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Update dynamic units from the user's selected rate sources.
 * Created by Evan on 10/2/2015.
 */
public class UnitUpdater {
	private static final int UPDATE_TIMEOUT_MIN = 90;
	// Two triggers can fire together (resume plus page selection); suppress the
	// same no-sources warning while the previous toast is still on screen.
	private static final long NO_SOURCE_TOAST_GAP_MS = 4000L;
	private static long sLastNoSourceToastAt = 0L;
	private final Context mContext;
	private final SharedPreferences mPrefs;

	public UnitUpdater(Context context) {
		mContext = context.getApplicationContext();
		mPrefs = PreferenceManager.getDefaultSharedPreferences(mContext);
	}

	public void update(UnitType ut, boolean forced) {
		// Resume and page selection can fire together. Keep one fetch in flight.
		if (!ut.containsDynamicUnits() || ut.isUpdating()) return;
		Date last = ut.getLastUpdateTime();
		if (!forced && last != null && System.currentTimeMillis() - last.getTime()
				< 60_000L * UPDATE_TIMEOUT_MIN) return;

		List<String> selected = new RateSources(mPrefs).enabledSources();
		if (selected.isEmpty()) {
			// Fiat and crypto are reported together, since neither kind can
			// update anything while every source is off.
			long now = SystemClock.uptimeMillis();
			if (now - sLastNoSourceToastAt >= NO_SOURCE_TOAST_GAP_MS) {
				sLastNoSourceToastAt = now;
				ViewUtils.toastLong(R.string.rate_source_no_currency_sources, mContext);
			}
			return;
		}

		ut.setUpdating(true);
		RateUpdate batch = new RateUpdate(ut);
		Handler main = new Handler(Looper.getMainLooper());
		new Thread(() -> {
			boolean online = isNetworkAvailable();
			if (online) {
				// A provider can be disabled while an earlier request is in flight.
				batch.fetch(selected, key -> mPrefs.getBoolean(key, true) ? download(key) : null);
			}
			main.post(() -> finishUpdate(ut, forced, selected, batch, online));
		}, "Currency refresh").start();
	}

	private boolean isNetworkAvailable() {
		ConnectivityManager manager =
				(ConnectivityManager) mContext.getSystemService(Context.CONNECTIVITY_SERVICE);
		NetworkInfo network = manager == null ? null : manager.getActiveNetworkInfo();
		return network != null && network.isConnectedOrConnecting();
	}

	private void finishUpdate(UnitType ut, boolean forced, List<String> selected,
							  RateUpdate batch, boolean online) {
		// A settings change during a fetch cannot start a second task. Discard
		// the old batch and pick up the new priorities now instead.
		if (!selected.equals(new RateSources(mPrefs).enabledSources())) {
			ut.setUpdating(false);
			update(ut, true);
			return;
		}

		boolean updated = online && batch.applyTo(ut);
		if (updated) ut.setLastUpdateTime(new Date());
		ut.setUpdating(false);

		if (!online) {
			ViewUtils.toastLong(R.string.update_error_internet, mContext);
			return;
		}
		mPrefs.edit().putString("rate_source_last_failures", TextUtils.join(",", batch.failures))
				.apply();
		if (!updated) {
			ViewUtils.toastLong(R.string.rate_source_all_fail, mContext);
			return;
		}

		if (!RateSources.hasFiat(selected))
			ViewUtils.toastLong(R.string.rate_source_no_fiat_sources, mContext);
		if (!RateSources.hasCrypto(selected))
			ViewUtils.toastLong(R.string.rate_source_no_crypto_sources, mContext);

		CharSequence text;
		if (!forced) {
			text = mContext.getText(R.string.update_at);
		} else if (RateSources.hasFiat(selected) && !RateSources.hasCrypto(selected)) {
			// Name only the kind of rates that could actually update.
			text = mContext.getText(R.string.update_fiat);
		} else if (RateSources.hasCrypto(selected) && !RateSources.hasFiat(selected)) {
			text = mContext.getText(R.string.update_crypto);
		} else {
			text = mContext.getText(R.string.update_forced);
		}
		String stamp = new SimpleDateFormat("MMM d, yyyy, h:mm a", Locale.getDefault())
				.format(ut.getLastUpdateTime());
		ViewUtils.toastLong(text + " " + stamp, mContext);
		for (String failed : batch.failures) {
			ViewUtils.toastLong(mContext.getString(R.string.rate_source_fetch_fail, failed), mContext);
		}
	}

	private static Map<String, Entry> download(String sourceKey) throws IOException, CurrencyParseException {
		CurrencyURLParser parser;
		switch (sourceKey) {
			case "floatrates": parser = new FloatRateParser(); break;
			case "frankfurter": parser = new FrankfurterParser(); break;
			case "openerapi": parser = new OpenErApiParser(); break;
			case "binance": parser = new BinanceParser(); break;
			case "coinpaprika": parser = new CoinpaprikaParser(); break;
			case "coinbase": parser = new CoinbaseParser(); break;
			case "cryptocom": parser = new CryptocomParser(); break;
			case "gemini": parser = new GeminiParser(); break;
			case "kraken": parser = new KrakenParser(); break;
			default: return null;
		}
		return parser.downloadAndParse();
	}

	/** Check a single provider without changing any rates. Run on a background thread. */
	public static boolean testSource(String sourceKey) {
		try {
			Map<String, Entry> rates = download(sourceKey);
			if (rates == null) return false;
			for (Entry entry : rates.values()) {
				if (RateUpdate.valid(entry)) return true;
			}
		} catch (IOException | CurrencyParseException ignored) {
			// The dialog displays the failure next to this provider.
		}
		return false;
	}
}
