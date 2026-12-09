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
 * This class parses JSON from Crypto.com API for BTC/USDT price.
 * Endpoint: https://api.crypto.com/v2/public/get-ticker?instrument_name=BTC_USDT
 */
public class CryptocomParser extends CurrencyURLParser {
	private static final String CRYPTOCOM_API_URL =
			  "https://api.crypto.com/v2/public/get-ticker?instrument_name=BTC_USDT";

	public CryptocomParser() {
		super(CRYPTOCOM_API_URL);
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

		JSONObject resultObj = jObj.getJSONObject("result");
		JSONObject data = resultObj.getJSONArray("data").getJSONObject(0);
		double priceUsd = data.getDouble("a");
		// invert the price, want currencies in 1/$'s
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
