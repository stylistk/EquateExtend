package com.stylistk.equateextend.view;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.preference.PreferenceManager;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.WindowManager;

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
		int barColor = light ? Color.WHITE : Color.BLACK;

		// Let the content run behind the system bars.  Otherwise the decor
		// reserves a strip for the status bar and paints it with the theme's
		// bar colour, which stays black on newer Androids where the colour
		// setters are ignored.
		androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false);

		// The app theme is dark (Theme.AppCompat), so the window background
		// behind edge-to-edge bars is dark.  Paint the window and its decor to
		// match the chosen theme, otherwise light mode shows black bars with
		// dark icons.  Newer Androids force edge-to-edge and ignore the bar
		// color setters, so the decor background is what actually shows.
		window.setBackgroundDrawable(new ColorDrawable(barColor));
		window.getDecorView().setBackgroundColor(barColor);
		View content = activity.findViewById(android.R.id.content);
		if (content != null) content.setBackgroundColor(barColor);
		window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
		window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
				| WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);

		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
			window.setStatusBarColor(barColor);
			window.setNavigationBarColor(barColor);
			window.setNavigationBarDividerColor(barColor);
		}

		// Android 10+ adds a scrim behind the bars when it thinks it needs
		// contrast.  Turn it off so the bar keeps our own background.
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
			window.setStatusBarContrastEnforced(false);
			window.setNavigationBarContrastEnforced(false);
		}

		View decorView = window.getDecorView();
		applyBarAppearance(window, light);
		// Layout can reset the appearance flags, so apply them once more after
		// the first layout pass.
		decorView.post(() -> applyBarAppearance(window, light));
	}

	@SuppressWarnings("deprecation")
	private static void applyBarAppearance(Window window, boolean light) {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
			// Android 11+ (and enforced edge-to-edge on newer versions):
			// the legacy visibility flags no longer control bar icons.
			WindowInsetsController controller = window.getInsetsController();
			if (controller != null) {
				int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
						| WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
				controller.setSystemBarsAppearance(light ? mask : 0, mask);
			}
		} else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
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
