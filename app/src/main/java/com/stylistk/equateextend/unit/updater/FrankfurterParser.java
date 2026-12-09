package com.stylistk.equateextend.unit.updater;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;

/**
 * This class parses JSON feed from https://api.frankfurter.app/latest?base=USD
 */
public class FrankfurterParser extends CurrencyURLParser {
	private static final String FRANKFURTER_API_URL =
			"https://api.frankfurter.app/latest?base=USD";

	public FrankfurterParser() {
		super(FRANKFURTER_API_URL);
	}

	@Override
	HashMap<String, Entry> parse(InputStream stream) throws CurrencyParseException {
		JSONObject jsonObj;
		try {
			jsonObj = streamToJSON(stream);
			return jsonToHashMap(jsonObj);
		} catch (IOException | JSONException e) {
			throw new CurrencyParseException(e.getMessage());
		}
	}

	private JSONObject streamToJSON(InputStream stream) throws IOException, JSONException {
		BufferedReader streamReader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
		StringBuilder responseStrBuilder = new StringBuilder();

		String inputStr;
		while ((inputStr = streamReader.readLine()) != null)
			responseStrBuilder.append(inputStr);
		return new JSONObject(responseStrBuilder.toString());
	}

	private HashMap<String, Entry> jsonToHashMap(JSONObject rawJson) throws JSONException {
		HashMap<String, Entry> entries = new HashMap<>();

		JSONObject rates = rawJson.getJSONObject("rates");
		String dateStr = rawJson.getString("date");
		Date date = parseDate(dateStr);

		for (Iterator<String> it = rates.keys(); it.hasNext(); ) {
			String key = it.next();
			double rate = rates.getDouble(key);

			Entry entry = new Entry(rate, key, date);
			entries.put(key, entry);
		}
		return entries;
	}

	private Date parseDate(String rawDate) {
		SimpleDateFormat dateFormatter =
				  new SimpleDateFormat("yyyy-MM-dd", Locale.US);

		Date date;
		try {
			date = dateFormatter.parse(rawDate);
		} catch (ParseException e) {
			date = new Date();
		}
		return date;
	}
}
