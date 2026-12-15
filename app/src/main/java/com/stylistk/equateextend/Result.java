package com.stylistk.equateextend;

import com.stylistk.equateextend.unit.Unit;
import com.stylistk.equateextend.unit.UnitCurrency;
import com.stylistk.equateextend.unit.UnitHistCurrency;
import com.stylistk.equateextend.unit.UnitType;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

public class Result {
	private static final String JSON_QUERY = "query";
	private static final String JSON_ANSWER = "answer";
	private static final String JSON_QUERY_UNIT = "query_unit";
	private static final String JSON_ANSWER_UNIT = "answer_unit";
	private static final String JSON_QUERY_UNIT_TEXT = "query_unit_text";
	private static final String JSON_ANSWER_UNIT_TEXT = "answer_unit_text";
	private static final String JSON_QUERY_UNIT_TEXT_LONG = "query_unit_text_long";
	private static final String JSON_ANSWER_UNIT_TEXT_LONG = "answer_unit_text_long";
	private static final String JSON_UNIT_TYPE_KEY = "unit_type_key";
	private static final String JSON_CONTAINS_UNITS = "contains_units";
	private static final String JSON_TIMESTAMP = "timestamp";
	private static final String JSON_HAS_DYNAMIC_UNIT = "has_dynamic_unit";


	private String mQuery;
	private String mAnswer;
	private String mQueryUnitText;
	private String mAnswerUnitText;
	private String mQueryUnitTextLong;
	private String mAnswerUnitTextLong;
	private int mQueryUnitPosInUnitArray;
	private int mAnswerUnitPosInUnitArray;
	private String mUnitTypeKey;
	boolean mContainsUnits;
	private long mTimestamp;
	// Only a conversion that touches a live currency has a meaningful
	// timestamp; the other unit types have no update time.
	private boolean mHasDynamicUnit;

	public Result(String query, String answer) {
		setQueryWithSep(query);
		setAnswerWithSep(answer);
		mQueryUnitPosInUnitArray = -1;
		mAnswerUnitPosInUnitArray = -1;
		mContainsUnits = false;
		mTimestamp = 0;
		mHasDynamicUnit = false;
		mQueryUnitText = "";
		mAnswerUnitText = "";
		mQueryUnitTextLong = "";
		mAnswerUnitTextLong = "";
		mUnitTypeKey = "";
	}

	public Result(JSONObject json) throws JSONException {
		setQuery(json.getString(JSON_QUERY));
		setAnswer(json.getString(JSON_ANSWER));
		mQueryUnitPosInUnitArray = json.getInt(JSON_QUERY_UNIT);
		mAnswerUnitPosInUnitArray = json.getInt(JSON_ANSWER_UNIT);
		mAnswerUnitText = json.getString(JSON_ANSWER_UNIT_TEXT);
		mAnswerUnitTextLong = json.getString(JSON_ANSWER_UNIT_TEXT_LONG);
		mQueryUnitText = json.getString(JSON_QUERY_UNIT_TEXT);
		mQueryUnitTextLong = json.getString(JSON_QUERY_UNIT_TEXT_LONG);
		mUnitTypeKey = json.getString(JSON_UNIT_TYPE_KEY);
		mContainsUnits = json.getBoolean(JSON_CONTAINS_UNITS);
		// Older history has no flag: a currency conversion is the only kind
		// that ever had a timestamp worth showing.
		mHasDynamicUnit = json.optBoolean(JSON_HAS_DYNAMIC_UNIT,
				  mUnitTypeKey != null && mUnitTypeKey.toLowerCase(Locale.US).contains("currency"));
		mTimestamp = mHasDynamicUnit ? json.getLong(JSON_TIMESTAMP) : 0;
	}

	public JSONObject toJSON() throws JSONException {
		JSONObject json = new JSONObject();

		json.put(JSON_QUERY, getQuery());
		json.put(JSON_ANSWER, getAnswer());
		json.put(JSON_QUERY_UNIT, mQueryUnitPosInUnitArray);
		json.put(JSON_ANSWER_UNIT, mAnswerUnitPosInUnitArray);
		json.put(JSON_QUERY_UNIT_TEXT, mQueryUnitText);
		json.put(JSON_ANSWER_UNIT_TEXT, mAnswerUnitText);
		json.put(JSON_QUERY_UNIT_TEXT_LONG, mQueryUnitTextLong);
		json.put(JSON_ANSWER_UNIT_TEXT_LONG, mAnswerUnitTextLong);
		json.put(JSON_UNIT_TYPE_KEY, getUnitTypeKey());
		json.put(JSON_CONTAINS_UNITS, containsUnits());
		json.put(JSON_TIMESTAMP, mTimestamp);
		json.put(JSON_HAS_DYNAMIC_UNIT, mHasDynamicUnit);

		return json;
	}

	public String getQueryWithoutSep() {
		return ExpSeparatorHandler.removeSep(getQuery());
	}

	/**
	 * Returns query with separators
	 */
	private String getQuery() {
		return mQuery;
	}

	public void setQueryWithSep(String query) {
		setQuery(ExpSeparatorHandler.addSep(query));
	}

	private void setQuery(String query) {
		mQuery = query;
	}

	public String getAnswerWithoutSep() {
		return ExpSeparatorHandler.removeSep(getAnswer());
	}

	/**
	 * Returns answer with separators
	 */
	private String getAnswer() {
		return mAnswer;
	}

	public void setAnswerWithSep(String answer) {
		setAnswer(ExpSeparatorHandler.addSep(answer));
	}

	private void setAnswer(String answer) {
		mAnswer = answer;
	}


	/**
	 * Set the query and answer units, and the overarching UnitType array
	 * position
	 *
	 * @param queryUnit   is the Unit to set for this query
	 * @param answerUnit  is the Unit to set for this answer
	 * @param unitTypeKey is the position in the UnitType array
	 */
	public void setResultUnit(Unit queryUnit, int queryUnitPos, Unit answerUnit,
									  int answerUnitPos, String unitTypeKey) {


		mAnswerUnitPosInUnitArray = answerUnitPos;
		mAnswerUnitText = answerUnit.toString();
		mAnswerUnitTextLong = answerUnit.getDisplayLongName();

		mQueryUnitPosInUnitArray = queryUnitPos;
		//if we're dealing with the same historical currency, then the
		//years are most likely different
		if (queryUnit == answerUnit && queryUnit.isHistorical()){
			UnitHistCurrency uc = (UnitHistCurrency) queryUnit;
			mQueryUnitText = uc.getPreviousShortName();
			mQueryUnitTextLong = uc.getPreviousDisplayLongName();
		} else {
			mQueryUnitText = queryUnit.toString();
			mQueryUnitTextLong = queryUnit.getDisplayLongName();
		}

		mUnitTypeKey = unitTypeKey;
		mContainsUnits = true;
		mHasDynamicUnit = queryUnit.isDynamic() || answerUnit.isDynamic();
		// A cross rate is only as fresh as its older quote. USD is the
		// fixed base and has no provider timestamp of its own.
		long from = quoteTime(queryUnit);
		long to = quoteTime(answerUnit);
		mTimestamp = from > 0 && to > 0 ? Math.min(from, to) : Math.max(from, to);
	}

	private static long quoteTime(Unit unit) {
		if (!(unit instanceof UnitCurrency)
				|| UnitCurrency.DEFAULT_CURRENCY.equals(unit.getAbbreviation())) return 0;
		return ((UnitCurrency) unit).getTimeOfUpdate();
	}

	/** Older single-unit calculations saved the button position instead of the unit index. */
	void restoreUnitPositions(UnitType type) {
		if (type == null) return;
		mQueryUnitPosInUnitArray = resolvePosition(type, mQueryUnitPosInUnitArray, mQueryUnitText);
		mAnswerUnitPosInUnitArray = resolvePosition(type, mAnswerUnitPosInUnitArray, mAnswerUnitText);
	}

	private static int resolvePosition(UnitType type, int saved, String abbreviation) {
		Unit current = type.getUnitPosInUnitArray(saved);
		if (current != null && current.getAbbreviation().equals(abbreviation)) return saved;
		Unit match = type.getUnit(abbreviation);
		return match == null ? saved : type.findUnitPosInUnitArray(match);
	}

	public String getAnswerText() {
		return mAnswer;
	}

	public String getAnswerUnitText() {
		return mAnswerUnitText;
	}



	public String getUnitTypeKey() {
		return mUnitTypeKey;
	}

	public int getAnswerUnitPos() {
		return mAnswerUnitPosInUnitArray;
	}

	public int getQueryUnitPos() {
		return mQueryUnitPosInUnitArray;
	}

	public boolean containsUnits() {
		return mContainsUnits;
	}

	/** Rate refresh time in millis, or 0 when there is nothing to show. */
	public long getTimestampMillis() {
		return mHasDynamicUnit ? mTimestamp : 0;
	}

	public String getTextQuery() {
		if (mContainsUnits)
			return mQuery + " " + mQueryUnitText;
		else
			return mQuery;
	}

	public String getTextAnswer() {
		if (mContainsUnits)
			return mAnswer + " " + mAnswerUnitText;
		else
			return mAnswer;
	}

	public String getQueryUnitTextLong() {
		return mQueryUnitTextLong;
	}

	public String getAnswerUnitTextLong() {
		return mAnswerUnitTextLong;
	}
}


