package com.stylistk.equateextend.unit.updater;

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
 * This class parses JSON from Binance API for BTC/USD price.
 * Endpoint: https://data-api.binance.vision/api/v3/ticker/price?symbol=BTCUSDT
 */
public class BinanceParser extends CurrencyURLParser {
	private static final String BINANCE_API_URL =
			  "https://data-api.binance.vision/api/v3/ticker/price?symbol=BTCUSDT";

	public BinanceParser() {
		super(BINANCE_API_URL);
	}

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

		String priceStr = jObj.getString("price");
		double priceUsd = Double.parseDouble(priceStr);
		// invert: we want BTC per USD (1/$'s)
		double price = 1.0 / priceUsd;
		Entry entry = new Entry(price, "BTC", now);
		result.put("BTC", entry);

		return result;
	}

	private static String readAll(BufferedReader reader) throws IOException {
		StringBuilder stringBuilder = new StringBuilder();
		String line;
		while ((line = reader.readLine()) != null) {
			stringBuilder.append(line).append("\n");
		}
		return stringBuilder.toString();
	}
}
