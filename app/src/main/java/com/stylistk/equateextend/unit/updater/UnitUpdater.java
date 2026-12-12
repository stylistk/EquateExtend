package com.stylistk.equateextend.unit.updater;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.AsyncTask;
import android.preference.PreferenceManager;

import com.stylistk.equateextend.R;
import com.stylistk.equateextend.unit.Unit;
import com.stylistk.equateextend.unit.UnitCurrency;
import com.stylistk.equateextend.unit.UnitType;
import com.stylistk.equateextend.unit.updater.CurrencyURLParser.CurrencyParseException;
import com.stylistk.equateextend.view.PrefKeys;
import com.stylistk.equateextend.view.ViewUtils;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;


/**
 * Helper class is used to update dynamic unit types such as currency by
 * calling all the necessary async tasks and such
 * Created by Evan on 10/2/2015.
 */
public class UnitUpdater {
	private static int UPDATE_TIMEOUT_MIN = 90;
	// Fiat sources never feed crypto units and crypto sources never feed fiat
	// units; each currency type is updated only from its own kind of source.
	private static final String[] FIAT_SOURCES = {
			"floatrates", "frankfurter", "openerapi"};
	private static final String[] CRYPTO_SOURCES = {
			"binance", "coinpaprika", "coinbase", "cryptocom", "gemini", "kraken"};
	private Context mContext;
	private ArrayList<Integer> mUnitsToUpdate;

	public UnitUpdater(Context mContext) {
		this.mContext = mContext;
		mUnitsToUpdate = new ArrayList<>();
	}

	/**
	 * Perform an update of units inside a UnitType if the timeout period has
	 * been reached or if the refresh is forced.
	 */
	public void update(UnitType ut, boolean forced) {
		if (!ut.containsDynamicUnits()) return;
		// Two triggers can fire together (resume plus page selection); only
		// one fetch per unit type at a time, so the user gets one toast.
		if (ut.isUpdating()) return;

		// Check if any rate source is selected; if none, don't fetch
		List<String> selectedSources = getSelectedRateSources();
		if (selectedSources == null || selectedSources.isEmpty()) {
			ViewUtils.toastLong(mContext.getText(R.string.rate_source_no_selection).toString(), mContext);
			return;
		}

		//only do update if timeout period has passed
		if (isTimeoutReached(ut) || forced){
			//add "Updating" text to each visible button
			ut.setUpdating(true);
			// perform the unit update using a separate thread so UI thread
			// doesn't get bogged down
			new UpdateCurrenciesAsyncTask(ut, forced, mUnitsToUpdate, mContext, selectedSources)
					.execute();

		}
		// Nothing updated: stay quiet.  A real update still toasts when done.
	}

	/**
	 * Reads the user's selected rate sources from SharedPreferences.
	 * Each source is stored as a boolean CheckBoxPreference.
	 * Priority order is read from RATE_SOURCE_PRIORITY_PREF_KEY.
	 * @return ordered list of enabled source keys (e.g. "coingecko", "binance", "floatrates")
	 */
	private List<String> getSelectedRateSources() {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(mContext);
		String[] allSources = {
				"floatrates", "frankfurter", "openerapi",
				"binance", "coinpaprika", "coinbase", "cryptocom", "gemini", "kraken"
		};
		List<String> enabledSources = new ArrayList<>();
		for (String key : allSources) {
			if (prefs.getBoolean(key, true)) {
				enabledSources.add(key);
			}
		}
		// Apply custom priority order if saved
		String priorityStr = prefs.getString(PrefKeys.RATE_SOURCE_PRIORITY_PREF_KEY, null);
		if (priorityStr != null && !priorityStr.isEmpty()) {
			String[] priorityOrder = priorityStr.split(",");
			List<String> ordered = new ArrayList<>();
			for (String key : priorityOrder) {
				if (enabledSources.contains(key)) {
					ordered.add(key);
				}
			}
			// Append any enabled sources not in priority order
			for (String key : enabledSources) {
				if (!ordered.contains(key)) {
					ordered.add(key);
				}
			}
			return ordered;
		}
		return enabledSources;
	}

	/**
	 * Determines if the refresh timeout on the unit has been reached. Don't want
	 * to spam the API with lots of requests.
	 */
	private boolean isTimeoutReached(UnitType ut) {
		Date now = new Date();
		return !(ut.getLastUpdateTime() != null && (now.getTime()
				- ut.getLastUpdateTime().getTime())
				< (60 * 1000 * UPDATE_TIMEOUT_MIN));
	}

	/**
	 * This class is used to create a background task that handles
	 * the actual retrieval of rate data from the user's selected source(s)
	 */
	private static class UpdateCurrenciesAsyncTask extends AsyncTask<Void, Void, Boolean> {
		private enum ErrorCause {NO_INTERNET, TIMEOUT, PARSING_ERROR}
		private Context mContext;
		private UnitType mUnitType;
		private ArrayList<Integer> mUnitsToUpdate;
		private Boolean mForced;
		private ErrorCause mErrorCause;
		private List<String> mSelectedSources;
		private List<String> mFailedSources;


		/**
		 * Constructor to create a new Asynchronous task used to update currencies
		 */
		UpdateCurrenciesAsyncTask(UnitType unitType, Boolean forced,
								  ArrayList<Integer> unitsToUpdate,
								  Context context,
								  List<String> selectedSources) {
			mUnitType = unitType;
			mForced = forced;
			mUnitsToUpdate = unitsToUpdate;
			mContext = context;
			mSelectedSources = selectedSources;
			mFailedSources = new ArrayList<>();
		}

		/**
		 * The main method that runs asynchronously
		 */
		@Override
		protected Boolean doInBackground(Void... voids) {
			if (!isNetworkAvailable()){
				mErrorCause = ErrorCause.NO_INTERNET;
				return false;
			}
			return updateRates(mUnitType);
		}

		/**
		 * This method is called after doInBackground completes
		 */
		@Override
		protected void onPostExecute(Boolean successful) {
			if (successful){
				mUnitType.setLastUpdateTime(new Date());
				CharSequence text = mContext.getText(R.string.update_at);
				if (mForced) text = mContext.getText(R.string.update_forced);
				String stamp = new SimpleDateFormat("MMM d, yyyy, h:mm a", Locale.getDefault())
						.format(mUnitType.getLastUpdateTime());
				ViewUtils.toastLong(text + " " + stamp, mContext);
				// Toast individual source failures even on overall success
				for (String failed : mFailedSources) {
					ViewUtils.toastLong(mContext.getString(R.string.rate_source_fetch_fail, failed), mContext);
				}
			} else {
				// something went wrong with the update, toast the user more info
				switch (mErrorCause) {
					case NO_INTERNET:
						ViewUtils.toastLong(R.string.update_error_internet, mContext);
						break;
					case PARSING_ERROR:
						ViewUtils.toastLong(R.string.update_error_parsing, mContext);
						break;
					case TIMEOUT:
						ViewUtils.toastLong(R.string.update_error_timeout, mContext);
						break;
					default:
						ViewUtils.toastLong(R.string.update_error_unknown, mContext);
						break;
				}
				// If all sources failed, tell the user
				if (mFailedSources.size() > 0 && mFailedSources.equals(mSelectedSources)) {
					ViewUtils.toastLong(R.string.rate_source_all_fail, mContext);
				}
			}

			//remove text "Updating"
			mUnitType.setUpdating(false);

			// Persist which sources failed so the settings draglist can show
			// red alert icons next to them.
			SharedPreferences.Editor edit =
					PreferenceManager.getDefaultSharedPreferences(mContext).edit();
			StringBuilder sb = new StringBuilder();
			for (int i = 0; i < mFailedSources.size(); i++) {
				if (i > 0) sb.append(",");
				sb.append(mFailedSources.get(i));
			}
			edit.putString("rate_source_last_failures", sb.toString());
			edit.apply();
		}

		/**
		 * Method to determine if the the device is connected to the internet
		 * @return true if the device is connected to the internet, false otherwise
		 */
		private boolean isNetworkAvailable() {
			ConnectivityManager connectivityManager
					= (ConnectivityManager) mContext.getSystemService(Context.CONNECTIVITY_SERVICE);
			NetworkInfo activeNetworkInfo = connectivityManager.getActiveNetworkInfo();
			return activeNetworkInfo != null && activeNetworkInfo.isConnectedOrConnecting();
		}


		private boolean updateRates(UnitType ut) {
			// Classify units into fiat vs crypto so each type is only ever updated
			// from its own kind of source: fiat sources never feed crypto units and
			// crypto sources never feed fiat units.
			boolean[] isCryptoUnit = new boolean[ut.size()];
			boolean hasFiatUnits = false, hasCryptoUnits = false;
			for (int i = 0; i < ut.size(); i++) {
				Unit unit = ut.getUnitPosInUnitArray(i);
				if (!unit.isDynamic()) continue;
				UnitCurrency u = (UnitCurrency) unit;
				boolean crypto = u.isCrypto();
				isCryptoUnit[i] = crypto;
				if (crypto) hasCryptoUnits = true; else hasFiatUnits = true;
			}

			List<String> fiatSources = new ArrayList<>();
			List<String> cryptoSources = new ArrayList<>();
			for (String sourceKey : mSelectedSources) {
				if (isFiatSource(sourceKey)) fiatSources.add(sourceKey);
				else if (isCryptoSource(sourceKey)) cryptoSources.add(sourceKey);
			}

			boolean fiatOk = !hasFiatUnits || !fiatSources.isEmpty();
			boolean cryptoOk = !hasCryptoUnits || !cryptoSources.isEmpty();

			if (hasFiatUnits && fiatSources.isEmpty()) {
				ViewUtils.toastLong(mContext.getString(R.string.rate_source_no_fiat_sources), mContext);
			}
			if (hasCryptoUnits && cryptoSources.isEmpty()) {
				ViewUtils.toastLong(mContext.getString(R.string.rate_source_no_crypto_sources), mContext);
			}

			HashMap<String, CurrencyURLParser.Entry> fiatRates = new HashMap<>();
			HashMap<String, CurrencyURLParser.Entry> cryptoRates = new HashMap<>();
			boolean anySuccess = false;

			// Fiat sources only ever feed fiat units; crypto sources only ever feed
			// crypto units. Never cross the two.
			for (String sourceKey : mSelectedSources) {
				if (fiatOk && isFiatSource(sourceKey)) {
					if (fetchRates(sourceKey, fiatRates)) anySuccess = true;
				} else if (cryptoOk && isCryptoSource(sourceKey)) {
					if (fetchRates(sourceKey, cryptoRates)) anySuccess = true;
				}
			}

			//leave if we have not updated rates from any source
			if (!anySuccess || (fiatRates.isEmpty() && cryptoRates.isEmpty())) return false;

			//update each fiat currency with fiat rates only, each crypto currency
			//with crypto rates only
			for (int i = 0; i < ut.size(); i++) {
				if (!ut.getUnitPosInUnitArray(i).isDynamic()) continue;
				UnitCurrency u = ((UnitCurrency) ut.getUnitPosInUnitArray(i));
				HashMap<String, CurrencyURLParser.Entry> rates = isCryptoUnit[i] ? cryptoRates : fiatRates;
				CurrencyURLParser.Entry entry = rates.get(u.getAbbreviation());
				if (entry != null){
					u.setValue(entry.price);
					u.setUpdateDate(entry.date);
				} else {
					//this is for units that don't get updated by any source of their kind
					mUnitsToUpdate.add(i);
				}
			}

			//update each fractional currency with new rates (their parents are crypto)
			for (int i = 0; i < ut.size(); i++) {
				Unit unit = ut.getUnitPosInUnitArray(i);
				if (unit.isDynamic()){
					UnitCurrency uc = (UnitCurrency) unit;
					if(uc.isFractionCurrency()){
						UnitCurrency parent = (UnitCurrency) ut.getUnit(uc.getFractionParent());
						double parentValue = ut.getUnit(uc.getFractionParent()).getValue();
						uc.updateFractionalValue(parentValue);
						uc.setUpdateDate(parent.getUpdateDate());
					}
				}
			}
			return true;
		}

		private boolean isFiatSource(String key) {
			for (String k : FIAT_SOURCES) if (k.equals(key)) return true;
			return false;
		}

		private boolean isCryptoSource(String key) {
			for (String k : CRYPTO_SOURCES) if (k.equals(key)) return true;
			return false;
		}

		private CurrencyURLParser newParser(String sourceKey) {
			switch (sourceKey) {
				case "floatrates": return new FloatRateParser();
				case "frankfurter": return new FrankfurterParser();
				case "openerapi": return new OpenErApiParser();
				case "coingecko": return new CoinmarketcapParser();
				case "binance": return new BinanceParser();
				case "coinpaprika": return new CoinpaprikaParser();
				case "coinbase": return new CoinbaseParser();
				case "cryptocom": return new CryptocomParser();
				case "gemini": return new GeminiParser();
				case "kraken": return new KrakenParser();
				default: return null;
			}
		}

		private boolean fetchRates(String sourceKey, HashMap<String, CurrencyURLParser.Entry> into) {
			CurrencyURLParser parser = newParser(sourceKey);
			if (parser == null) return false;
			try {
				HashMap<String, CurrencyURLParser.Entry> sourceRates = parser.downloadAndParse();
				if (sourceRates != null) {
					into.putAll(sourceRates);
					return true;
				}
				mFailedSources.add(sourceKey);
			} catch (CurrencyParseException | IOException e) {
				// Log the error, mark source as failed, continue with other sources
				e.printStackTrace();
				mFailedSources.add(sourceKey);
			}
			return false;
		}
	}

	/**
	 * Test whether a single rate source can fetch rates successfully.
	 * Runs synchronously - call from a background thread.
	 * @return true if the source responded with valid (non-empty) rate data
	 */
	public static boolean testSource(Context context, String sourceKey) {
		CurrencyURLParser parser;
		switch (sourceKey) {
			case "floatrates": parser = new FloatRateParser(); break;
			case "frankfurter": parser = new FrankfurterParser(); break;
			case "openerapi": parser = new OpenErApiParser(); break;
			case "coingecko": parser = new CoinmarketcapParser(); break;
			case "binance": parser = new BinanceParser(); break;
			case "coinpaprika": parser = new CoinpaprikaParser(); break;
			case "coinbase": parser = new CoinbaseParser(); break;
			case "cryptocom": parser = new CryptocomParser(); break;
			case "gemini": parser = new GeminiParser(); break;
			case "kraken": parser = new KrakenParser(); break;
			default: return false;
		}
		try {
			HashMap<String, CurrencyURLParser.Entry> rates = parser.downloadAndParse();
			return rates != null && !rates.isEmpty();
		} catch (Exception e) {
			return false;
		}
	}
}
