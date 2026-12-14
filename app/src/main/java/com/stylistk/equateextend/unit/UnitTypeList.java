package com.stylistk.equateextend.unit;

import android.content.Context;
import android.content.res.Resources;

import com.stylistk.equateextend.ResourceArrayParser;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Class to store and manage the array of Unit Types available to the calculator
 */

public class UnitTypeList {
	private static final String JSON_UNIT_TYPE_MAP = "unit_type_map";
	private static final String JSON_UNIT_TYPE_ORDER = "unit_type_order";
	private static final String JSON_UNIT_TYPE_FULL_ORDER = "unit_type_full_order";
	private static final String JSON_UNIT_TYPE = "unit_type";
	// Fresh-install page order: the conversions people reach for most.
	// Anything not named here keeps its order from the unit type array.
	private static final String[] DEFAULT_KEY_PRIORITY = {
		"key_currency", "key_len", "key_temp", "key_weight", "key_vol"
	};
	// Land on Length: the first real conversion after Currency.
	private static final String DEFAULT_KEY = "key_len";
	private final ArrayList<String> XML_KEYS;
	private final ArrayList<String> TAB_NAMES;

	//actually stores all of the Unit Type Objects
	private HashMap<String, UnitType> mUnitTypes;
	// Visible types in user order (what the main screen cycles through).
	private ArrayList<String> mOrderedUnitKeys;
	// Every type, visible or not, in user order. Keeps a hidden type's
	// position when it is re-enabled instead of resetting it to the default.
	private ArrayList<String> mFullOrder;

	//stores the current location in mUnitTypeArray
	private String mCurrentKey;

	public UnitTypeList(Resources resources) {
		XML_KEYS = ResourceArrayParser.getUnitTypeKeyArrayList(resources);

		TAB_NAMES = ResourceArrayParser.getUnitTypeTabNameArrayList(resources);

		//initialize storage members
		mUnitTypes = new HashMap<>();
		mOrderedUnitKeys = new ArrayList<>();

		//clear existing values and load in defaults
		initialize();
	}

	/**
	 * Constructor used to build a new UnitTypeList with a JSON object. This is
	 * used to recall saved Unit Type Arrays that might have different visibility,
	 * order, or unit customizations from the user.
	 *
	 * @param json Object to load JSON from
	 * @throws JSONException
	 */
	public UnitTypeList(Resources resources, JSONObject json) throws JSONException {
		this(resources); // initialize unit array

		JSONArray jUnitTypeArray = json.getJSONArray(JSON_UNIT_TYPE_MAP);

		//if we added another UnitType and total count is different than previous
		// just use default
		if (jUnitTypeArray.length() == mUnitTypes.size()){
			//Load in user settings to already assembled UnitType array
			int i = 0;
			for (String key : mUnitTypes.keySet()) {
				mUnitTypes.get(key).loadJSON(jUnitTypeArray.getJSONObject(i));
				i++;
			}

			//load out the array or keys that define the desired order
			JSONArray jUnitOrderArray = json.getJSONArray(JSON_UNIT_TYPE_ORDER);
			ArrayList<String> temp = new ArrayList<>();
			for (int k = 0; k < jUnitOrderArray.length(); k++) {
				temp.add(jUnitOrderArray.getString(k));
			}
			mOrderedUnitKeys = temp;

			// Restore the full order, including hidden types.  Older saves
			// only stored the visible order, so fall back to that followed by
			// whatever is missing.
			ArrayList<String> full = new ArrayList<>();
			if (json.has(JSON_UNIT_TYPE_FULL_ORDER)) {
				JSONArray jFull = json.getJSONArray(JSON_UNIT_TYPE_FULL_ORDER);
				for (int k = 0; k < jFull.length(); k++) {
					String key = jFull.getString(k);
					if (XML_KEYS.contains(key) && !full.contains(key)) full.add(key);
				}
			}
			for (String key : mOrderedUnitKeys)
				if (!full.contains(key)) full.add(key);
			for (String key : XML_KEYS)
				if (!full.contains(key)) full.add(key);
			mFullOrder = full;

			//grab the current key
			mCurrentKey = json.getString(JSON_UNIT_TYPE);
		}
	}

	/**
	 * Loads the Unit Type Array into a JSON array for use in parent class for
	 * saving customizations.
	 *
	 * @return JSON array of Unit Types
	 * @throws JSONException
	 */
	public JSONObject toJSON()  {
		JSONObject jsonReturnObj = new JSONObject();
		try {
			jsonReturnObj.put(JSON_UNIT_TYPE, getCurrentKey());
		} catch (JSONException e) {
			e.printStackTrace();
		}

		JSONArray jUnitTypeArray = new JSONArray();
		for (UnitType u : mUnitTypes.values())
			try {
				jUnitTypeArray.put(u.toJSON());
			} catch (JSONException e) {
				e.printStackTrace();
			}

		try {
			jsonReturnObj.put(JSON_UNIT_TYPE_MAP, jUnitTypeArray);
		} catch (JSONException e) {
			e.printStackTrace();
		}

		JSONArray jOrderedKeyArray = new JSONArray();
		for (String s : mOrderedUnitKeys)
			jOrderedKeyArray.put(s);

		try {
			jsonReturnObj.put(JSON_UNIT_TYPE_ORDER, jOrderedKeyArray);
		} catch (JSONException e) {
			e.printStackTrace();
		}

		JSONArray jFullOrderArray = new JSONArray();
		for (String s : mFullOrder)
			jFullOrderArray.put(s);
		try {
			jsonReturnObj.put(JSON_UNIT_TYPE_FULL_ORDER, jFullOrderArray);
		} catch (JSONException e) {
			e.printStackTrace();
		}

		return jsonReturnObj;
	}


	/**
	 * Helper method used to initiate the array of various types of units
	 */
	public void initialize() {
		mUnitTypes.clear();
		mUnitTypes = UnitInitializer.getUnitTypeMap(XML_KEYS, TAB_NAMES);

		ArrayList<String> defaults = defaultOrder();
		mCurrentKey = defaults.contains(DEFAULT_KEY) ? DEFAULT_KEY : defaults.get(0);

		mOrderedUnitKeys.clear();
		mOrderedUnitKeys = new ArrayList<>(defaults);
		mFullOrder = new ArrayList<>(defaults);
	}

	/** Unit type keys reordered so the most-used conversions come first. */
	private ArrayList<String> defaultOrder() {
		ArrayList<String> order = new ArrayList<>();
		for (String key : DEFAULT_KEY_PRIORITY)
			if (XML_KEYS.contains(key) && !order.contains(key)) order.add(key);
		for (String key : XML_KEYS)
			if (!order.contains(key)) order.add(key);
		return order;
	}

	/**
	 * Gets the key of the currency selected Unit Type
	 */
	public String getCurrentKey() {
		return mCurrentKey;
	}

	/**
	 * Get the Unit Type at the given key.
	 * @param key of Unit Type to get
	 */
	public UnitType get(String key){
		return mUnitTypes.get(key);
	}

	/**
	 * Get the Unit Type at the given index of the currently visible Unit Types
	 * @param index of the visible Unit Type to get
	 */
	public UnitType get(int index){
		return mUnitTypes.get(mOrderedUnitKeys.get(index));
	}

	public HashMap<String, UnitType> getUnitTypeArray() {
		return mUnitTypes;
	}

	/**
	 * Get the currently selected Unit Type
	 */
	public UnitType getCurrent() {
		return get(getCurrentKey());
	}

	/**
	 * Set the currently selected Unit Type
	 */
	public void setCurrent(String key) {
		mCurrentKey = key;
	}

	/**
	 * Set the currently selected Unit Type by index of currently visible Unit
	 * Types
	 */
	public void setCurrent(int index) {
		mCurrentKey = mOrderedUnitKeys.get(index);
	}

	public int numberVisible() {
		return mOrderedUnitKeys.size();
	}

	/** Every unit type key, in the user's order, whether visible or not. */
	public ArrayList<String> getAllKeys() {
		return new ArrayList<>(mFullOrder);
	}

	public int getIndex(String key) {
		return mOrderedUnitKeys.indexOf(key);
	}

	/**
	 * Get the key of the Unit Type at the given index of the currently visible Unit Types
	 * @param index of the visible Unit Type
	 */
	public String getOrderedKey(int index) {
		return mOrderedUnitKeys.get(index);
	}

	/**
	 * Gets the index of the currently selected unit within the visible and
	 * ordered Unit Types
	 */
	public int getCurrentIndex() {
		int index = getIndex(getCurrentKey());
//		// we have some error with the current key, default to 0
//		if (index == -1) {
//			setCurrent(0);
//			index = 0;
//		}
		return index;
	}

	/**
	 * Update values of units that are not static (currency) via
	 * each unit's own HTTP/JSON API call. Note that this refresh
	 * is asynchronous and will only happen sometime in the future
	 * Internet connection permitting.
	 *
	 * @param forced should update be forced without waiting for time-out
	 */
	public void refreshDynamicUnits(Context context, boolean forced) {
		for (UnitType ut : mUnitTypes.values())
			ut.updateDynamicUnits(context, forced);
	}

	public void setOrdered(Set<String> ordered) {
		// Always start from the full list: disabling a unit type must not
		// remove it from the catalog, otherwise it disappears from the unit
		// selector and can never be enabled again.
		mOrderedUnitKeys = new ArrayList<>();
		for (String key : mFullOrder)
			if (ordered == null || ordered.contains(key)) mOrderedUnitKeys.add(key);
	}

	/**
	 * Reorder every unit type, visible or hidden, without changing which
	 * ones are visible.  Unknown keys are ignored and any missing type is
	 * appended, so a partial or stale list cannot drop a category.
	 */
	public void setFullOrder(List<String> order) {
		ArrayList<String> clean = new ArrayList<>();
		if (order != null) {
			for (String key : order) {
				if (XML_KEYS.contains(key) && !clean.contains(key)) clean.add(key);
			}
		}
		for (String key : XML_KEYS)
			if (!clean.contains(key)) clean.add(key);
		mFullOrder = clean;

		Set<String> visible = new HashSet<>(mOrderedUnitKeys);
		mOrderedUnitKeys = new ArrayList<>();
		for (String key : mFullOrder)
			if (visible.contains(key)) mOrderedUnitKeys.add(key);
	}
}


