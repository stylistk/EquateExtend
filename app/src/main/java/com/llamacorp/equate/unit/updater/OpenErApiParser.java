package com.stylistk.equateextend.unit.updater;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;

/**
 * Parses the free, no-key feed from https://open.er-api.com/v6/latest/USD
 * (ExchangeRate-API).  Rates are quoted per 1 USD, like the other fiat
 * sources, and the response includes a Unix timestamp for the update.
 */
public class OpenErApiParser extends CurrencyURLParser {
	private static final String OPEN_ER_API_URL =
			  "https://open.er-api.com/v6/latest/USD";

	public OpenErApiParser() {
		super(OPEN_ER_API_URL);
	}

	@Override
	HashMap<String, Entry> parse(InputStream stream) throws CurrencyParseException {
		try {
			JSONObject json = streamToJSON(stream);
			if (!"success".equals(json.optString("result", "success"))) {
				throw new CurrencyParseException("ExchangeRate-API returned an error");
			}
			return jsonToHashMap(json);
		} catch (IOException | JSONException e) {
			throw new CurrencyParseException(e.getMessage());
		}
	}

	private JSONObject streamToJSON(InputStream stream) throws IOException, JSONException {
		BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
		StringBuilder text = new StringBuilder();
		String line;
		while ((line = reader.readLine()) != null) {
			text.append(line);
		}
		return new JSONObject(text.toString());
	}

	private HashMap<String, Entry> jsonToHashMap(JSONObject rawJson) throws JSONException {
		HashMap<String, Entry> entries = new HashMap<>();
		JSONObject rates = rawJson.getJSONObject("rates");
		Date date = new Date();
		long updated = rawJson.optLong("time_last_update_unix", 0L);
		if (updated > 0L) {
			date = new Date(updated * 1000L);
		}
		for (Iterator<String> it = rates.keys(); it.hasNext(); ) {
			String code = it.next();
			double rate = rates.getDouble(code);
			entries.put(code, new Entry(rate, code, date));
		}
		return entries;
	}
}
