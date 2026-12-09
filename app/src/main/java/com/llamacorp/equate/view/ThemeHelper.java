package com.stylistk.equateextend.view;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.preference.PreferenceManager;
import android.view.View;
import android.view.Window;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Reads the app theme preference and applies it as an AppCompat night mode.
 *
 * The default (light) color resources live in values/, and the dark ones in
 * values-night/.  Choosing "Dark" therefore forces MODE_NIGHT_YES, "Light"
 * forces MODE_NIGHT_NO, and "Follow system" hands control to the system.
 */
public final class ThemeHelper {
	public static final String PREF_KEY = "app_theme";
	public static final String DARK = "dark";
	public static final String LIGHT = "light";
	public static final String SYSTEM = "system";

	private ThemeHelper() {
	}

	public static String getTheme(Context context) {
		return PreferenceManager.getDefaultSharedPreferences(context)
				  .getString(PREF_KEY, SYSTEM);
	}

	public static void setTheme(Context context, String theme) {
		PreferenceManager.getDefaultSharedPreferences(context)
				  .edit().putString(PREF_KEY, theme).apply();
	}

	/** True when the light color set is in effect. */
	public static boolean isLight(Context context) {
		String theme = getTheme(context);
		if (LIGHT.equals(theme)) return true;
		if (SYSTEM.equals(theme)) {
			int uiMode = context.getResources().getConfiguration().uiMode
					  & Configuration.UI_MODE_NIGHT_MASK;
			return uiMode != Configuration.UI_MODE_NIGHT_YES;
		}
		return false;
	}

	public static int getNightMode(Context context) {
		String theme = getTheme(context);
		if (LIGHT.equals(theme)) return AppCompatDelegate.MODE_NIGHT_NO;
		if (SYSTEM.equals(theme)) return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
		return AppCompatDelegate.MODE_NIGHT_YES;
	}

	/**
	 * Set the global night mode from the preference.
	 *
	 * @return true when the mode changed (AppCompat then recreates the
	 * started activities so the new resources are loaded).
	 */
	public static boolean applyNightMode(Context context) {
		int mode = getNightMode(context);
		if (AppCompatDelegate.getDefaultNightMode() != mode) {
			AppCompatDelegate.setDefaultNightMode(mode);
			return true;
		}
		return false;
	}

	/**
	 * Color the system status and navigation bars to match the theme:
	 * white with black icons in light, black with light icons in dark.
	 */
	@SuppressWarnings("deprecation")
	public static void applySystemBars(Activity activity) {
		Window window = activity.getWindow();
		if (window == null) return;
		boolean light = isLight(activity);

		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
			window.setStatusBarColor(light ? Color.WHITE : Color.BLACK);
			window.setNavigationBarColor(light ? Color.WHITE : Color.BLACK);
		}

		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
			int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
				flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
			}
			int current = window.getDecorView().getSystemUiVisibility();
			window.getDecorView().setSystemUiVisibility(
					  light ? (current | flags) : (current & ~flags));
		}
	}
}
