package com.stylistk.equateextend.unit.updater;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.Date;
import java.util.HashMap;

/**
 * This class parses JSON stream from CoinGecko of cryptocurrency prices
 * and outputs a HashMap of symbols with their current exchange rate.
 * CoinGecko free tier: no API key required, 10-50 calls/minute.
 */
public class CoinmarketcapParser extends CurrencyURLParser {
	private static final String COINGECKO_API_URL =
			  "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd&include_24hr_change=true";

	public CoinmarketcapParser() {
		super(COINGECKO_API_URL);
	}

	/**
	 * Parse a stream of JSON data and extract crypto currency rates and times.
	 * @param stream input JSON stream to parse
	 * @return a HashMap with filled with up to date currencies, with the symbol
	 * as the key and Entries as the values
	 */
	@Override
	HashMap<String, Entry> parse(InputStream stream) throws CurrencyParseException {
		try {
			BufferedReader reader = new BufferedReader(new InputStreamReader(
						stream, Charset.forName("UTF-8")));

			String jsonText = readAll(reader);
			JSONObject jObj = new JSONObject(jsonText);
			return extractEntries(jObj);
		} catch (JSONException | IOException e) {
			throw new CurrencyParseException(e.getMessage());
		}
	}


	private HashMap<String, Entry> extractEntries(JSONObject jObj) throws JSONException {
		HashMap<String, Entry> result = new HashMap<>();
		Date now = new Date();

		// Bitcoin
		if (jObj.has("bitcoin")) {
			JSONObject btc = jObj.getJSONObject("bitcoin");
			double priceUsd = btc.getDouble("usd");
			// invert the price, want currencies in 1/$'s
			double price = 1.0 / priceUsd;
			Entry entry = new Entry(price, "BTC", now);
			result.put("BTC", entry);
		}

		// Ethereum
		if (jObj.has("ethereum")) {
			JSONObject eth = jObj.getJSONObject("ethereum");
			double priceUsd = eth.getDouble("usd");
			// invert the price, want currencies in 1/$'s
			double price = 1.0 / priceUsd;
			Entry entry = new Entry(price, "ETH", now);
			result.put("ETH", entry);
		}

		return result;
	}


	/**
	 * Takes a BufferedReader and parses it into a String
	 * @param reader input BufferedReader to read
	 * @return One long string from the buffer, with new lines separated by "\n"
	 * @throws IOException if this reader is closed or some other I/O error occurs.
	 */
	private static String readAll(BufferedReader reader) throws IOException {
		StringBuilder stringBuilder = new StringBuilder();
		String line;
		while ((line = reader.readLine()) != null) {
			stringBuilder.append(line).append("\n");
		}
		return stringBuilder.toString();
	}
}