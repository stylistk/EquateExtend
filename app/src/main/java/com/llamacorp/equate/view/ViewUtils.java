package com.stylistk.equateextend.view;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Color;
import android.text.Html;
import android.text.Spanned;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.stylistk.equateextend.R;

import java.util.concurrent.atomic.AtomicBoolean;

@SuppressWarnings("unused")
public class ViewUtils {
	public static float pixelsToSp(Context context, float px) {
		if (context != null){
			float scaledDensity = context.getResources().getDisplayMetrics().scaledDensity;
			return px / scaledDensity;
		} else return 0;
	}


	public static float spToPixels(Context context, float sp) {
		if (context != null){
			float scaledDensity = context.getResources().getDisplayMetrics().scaledDensity;
			return sp * scaledDensity;
		} else return 0;
	}

	public static float pixelsToDp(Context context, float px) {
		if (context != null){
			float density = context.getResources().getDisplayMetrics().density;
			return px / density;
		} else return 0;
	}

	/** Convert dp to pixels (density independent). */
	public static int dpToPx(Context context, float dp) {
		if (context == null) return (int) dp;
		return (int) (dp * context.getResources().getDisplayMetrics().density + 0.5f);
	}

	/** Charcoal used for search underlines and scroll indicators, at 25% opacity. */
	public static final int SEARCH_LINE_COLOR = 0x40333333;

	/**
	 * Style an EditText as the search field used by the Unit View and Change
	 * Currency dialogs.  Both dialogs call this so the hint, cursor, text and
	 * 1dp underline are positioned and sized identically.
	 */
	public static void styleSearchField(android.widget.EditText field, Context c) {
		if (field == null || c == null) return;
		field.setSingleLine(true);
		field.setTextSize(16);
		field.setTextColor(Color.BLACK);
		field.setHintTextColor(0xFF444444);
		field.setHighlightColor(Color.WHITE);
		field.setCursorVisible(true);
		// One padding value for both dialogs keeps the hint text, the cursor
		// and the underline at the same distance from each other.
		field.setPadding(0, dpToPx(c, 6), 0, dpToPx(c, 6));
		field.setMinHeight(0);

		// Tint the platform underline instead of replacing the background:
		// a custom drawable left the field without its text metrics, which
		// hid the hint.  A single-colour state list keeps it from turning
		// cyan when the field gets focus.
		if (android.os.Build.VERSION.SDK_INT >= 21) {
			field.setBackgroundTintList(
					android.content.res.ColorStateList.valueOf(SEARCH_LINE_COLOR));
		}

		// Make the cursor the same charcoal on every API level.  From Android 10
		// there is a public setter; older versions read the drawable resource
		// through hidden fields, so set those reflectively.
		if (android.os.Build.VERSION.SDK_INT >= 29) {
			field.setTextCursorDrawable(
					androidx.core.content.ContextCompat.getDrawable(c, R.drawable.cursor_333333_50));
		} else {
			try {
				java.lang.reflect.Field cursorRes =
						android.widget.TextView.class.getDeclaredField("mCursorDrawableRes");
				cursorRes.setAccessible(true);
				cursorRes.set(field, R.drawable.cursor_333333_50);
			} catch (Exception ignored) {
			}
		}
	}

	/**
	 * Fade out the top and bottom edges of a scrolling list while there is
	 * more content above or below, instead of cutting the rows off hard.
	 */
	public static void applyFadeEdges(View view, Context c) {
		if (view == null || c == null) return;
		view.setVerticalFadingEdgeEnabled(true);
		view.setFadingEdgeLength(dpToPx(c, 28));
	}

	/**
	 * Make a dialog's background sit {@code marginDp} from each side of the
	 * screen.  The dialog's own content keeps its internal padding, so text
	 * keeps the same relative distance from the background as before.
	 * Call this after the dialog has been shown.
	 */
	public static void applyDialogSideMargin(Dialog dialog, Context c, int marginDp) {
		if (dialog == null || c == null) return;
		Window w = dialog.getWindow();
		if (w == null) return;
		DisplayMetrics dm = c.getResources().getDisplayMetrics();
		int margin = (int) (marginDp * dm.density + 0.5f);
		int width = dm.widthPixels - 2 * margin;
		w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
	}

	/**
	 * Cap a dialog's height at a fraction of the screen, so a long list does
	 * not stretch it edge to edge.  Shorter content keeps its natural height.
	 * Call after showing, after applyDialogSideMargin.
	 */
	public static void capDialogHeight(final Dialog dialog, final Context c,
	                                   final float screenFraction) {
		if (dialog == null || c == null) return;
		final Window w = dialog.getWindow();
		if (w == null) return;
		final DisplayMetrics dm = c.getResources().getDisplayMetrics();
		final View decor = w.getDecorView();
		decor.post(() -> {
			int maxH = (int) (dm.heightPixels * screenFraction);
			int width = w.getAttributes().width > 0
					? w.getAttributes().width : dm.widthPixels;
			decor.measure(
					View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
					View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST));
			int measured = decor.getMeasuredHeight();
			int height = measured > 0 ? Math.min(measured, maxH) : maxH;
			android.view.WindowManager.LayoutParams lp = w.getAttributes();
			lp.height = height;
			w.setAttributes(lp);
		});
	}

	/**
	 * Make a scrollbar a given colour and thickness.  The thumb drawable can
	 * only be replaced from Android 10; older versions keep the default colour
	 * but still get the thinner bar.
	 */
	public static void applyThinScrollbar(View view, Context c, int color, float widthDp) {
		if (view == null || c == null) return;
		view.setScrollBarSize(dpToPx(c, widthDp));
		view.setScrollbarFadingEnabled(false);
		if (android.os.Build.VERSION.SDK_INT >= 29) {
			android.graphics.drawable.GradientDrawable thumb =
					new android.graphics.drawable.GradientDrawable();
			thumb.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
			thumb.setCornerRadius(dpToPx(c, 2));
			thumb.setColor(color);
			view.setVerticalScrollbarThumbDrawable(thumb);
		}
	}

	/**
	 * Build the standard dialog header: 24sp bold black text, 24dp side
	 * padding, 6dp extra top padding and 8dp below.  Used by About, What's
	 * New, Currency Sources and the More... unit overflow dialog so all of
	 * their headers line up the same way.
	 */
	public static TextView createDialogHeader(Context c, CharSequence text) {
		TextView header = new TextView(c);
		header.setText(text);
		header.setTextSize(24);
		header.setTypeface(null, android.graphics.Typeface.BOLD);
		header.setTextColor(Color.BLACK);
		int side = dpToPx(c, 24);
		header.setPadding(side, dpToPx(c, 14), side, dpToPx(c, 8));
		return header;
	}

	public static int floatToInt(float fl) {
		return (int) Math.ceil(fl);
	}

	public static void toastLongCentered(String text, Context c) {
		showToast(c, text, true);
	}

	static void toastCentered(String text, Context c) {
		showToast(c, text, false);
	}

	public static void toastLong(String text, Context c) {
		showToast(c, text, true);
	}


	public static void toastLong(int id, Context c) {
		showToast(c, c.getText(id), true);
	}

	public static void toast(String text, Context c) {
		showToast(c, text, false);
	}

	/**
	 * Show a toast.  Android 11+ ignores custom toast views for apps targeting
	 * API 30+, so the amber styling can only be shown by drawing our own
	 * overlay inside the running activity.  Falls back to a system toast when
	 * no activity is available.
	 */
	// The activity currently on screen, so background updates that only hold
	// the application context can still draw the amber overlay.
	private static java.lang.ref.WeakReference<Activity> sCurrentActivity;

	// When a dialog is open its decor view is the top-most surface; a toast
	// added there appears above the dialog's dimmed background.
	private static java.lang.ref.WeakReference<ViewGroup> sOverlayRoot;

	// Toasts currently on screen, so new ones stack above them instead of
	// covering them.
	private static final java.util.List<View> sActiveToasts = new java.util.ArrayList<>();
	private static final int TOAST_STAGGER_MS = 300;
	private static final int TOAST_GAP_DP = 6;
	private static final int TOAST_FADE_MS = 600;
	private static long sNextToastSlot = 0L;

	/** Remember the visible activity so toasts from background work use it. */
	public static void setCurrentActivity(Activity activity) {
		sCurrentActivity = activity == null ? null : new java.lang.ref.WeakReference<>(activity);
	}

	/** Route toasts into this view group (a dialog's decor) until popped. */
	public static void pushOverlayRoot(ViewGroup root) {
		sOverlayRoot = root == null ? null : new java.lang.ref.WeakReference<>(root);
	}

	public static void popOverlayRoot() {
		sOverlayRoot = null;
	}

	private static void showToast(Context c, CharSequence text, boolean isLong) {
		Activity activity = findActivity(c);
		if (activity == null || activity.isFinishing()) {
			Activity current = sCurrentActivity == null ? null : sCurrentActivity.get();
			if (current != null && !current.isFinishing()) activity = current;
		}
		if (activity != null && !activity.isFinishing()) {
			final Activity target = activity;
			final int duration = isLong ? 3500 : 2000;
			target.runOnUiThread(() -> showOverlayToast(target, text, duration));
			return;
		}
		final Toast toast = Toast.makeText(c, text, isLong ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT);
		toast.show();
	}

	private static Activity findActivity(Context c) {
		Context ctx = c;
		while (ctx instanceof ContextWrapper) {
			if (ctx instanceof Activity) return (Activity) ctx;
			ctx = ((ContextWrapper) ctx).getBaseContext();
		}
		return null;
	}

	private static void showOverlayToast(Activity activity, CharSequence text, int durationMs) {
		ViewGroup root = sOverlayRoot == null ? null : sOverlayRoot.get();
		if (root == null) {
			View content = activity.findViewById(android.R.id.content);
			if (content instanceof ViewGroup) root = (ViewGroup) content;
		}
		if (root == null) return;

		final TextView tv = new TextView(activity);
		tv.setText(text);
		tv.setTextColor(Color.BLACK);
		tv.setTextSize(14);
		android.graphics.drawable.GradientDrawable toastBg =
				new android.graphics.drawable.GradientDrawable();
		toastBg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
		toastBg.setColor(Color.parseColor("#FFBB00"));
		toastBg.setCornerRadius(dpToPx(activity, 100));
		tv.setBackground(toastBg);
		int padH = dpToPx(activity, 16);
		int padV = dpToPx(activity, 10);
		tv.setPadding(padH, padV, padH, padV);

		// Stack toasts above the ones already on screen, 6dp apart, and let
		// simultaneous ones appear 300ms after each other.
		tv.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
				View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
		final int toastHeight = Math.max(tv.getMeasuredHeight(), dpToPx(activity, 1));
		long now = android.os.SystemClock.uptimeMillis();
		long slot = Math.max(now, sNextToastSlot);
		long staggerDelay = slot - now;
		sNextToastSlot = slot + TOAST_STAGGER_MS;

		final ViewGroup toastParent = root;
		toastParent.postDelayed(() -> {
			int stackOffset = 0;
			for (View shown : sActiveToasts) {
				if (shown.getParent() != toastParent) continue;
				int h = shown.getHeight() > 0 ? shown.getHeight() : shown.getMeasuredHeight();
				stackOffset += h + dpToPx(activity, TOAST_GAP_DP);
			}
			FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
					ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
			lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
			lp.bottomMargin = dpToPx(activity, 96) + stackOffset;
			toastParent.addView(tv, lp);
			tv.setTag(toastHeight);
			sActiveToasts.add(tv);
			// Fade in, stay twice as long, then fade out twice as slowly.
			tv.setAlpha(0f);
			tv.animate().alpha(1f).setDuration(TOAST_FADE_MS).withEndAction(() ->
					tv.animate().alpha(0f).setStartDelay(durationMs * 2L)
							.setDuration(TOAST_FADE_MS).withEndAction(() -> {
								toastParent.removeView(tv);
								sActiveToasts.remove(tv);
							}).start()).start();
		}, staggerDelay);
	}

	@SuppressWarnings("deprecation")
	public static Spanned fromHtml(String html) {
		Spanned result;
		if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N){
			result = Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY);
		} else {
			result = Html.fromHtml(html);
		}
		return result;
	}

	/**
	 * Class used to load the default timeout for a long press on a button click.
	 * This is necessary since Espresso tests sometimes hold the button down for
	 * long enough to trigger the long click action.
	 * @param context provided to access Resources
	 * @return the timeout for a long click in milliseconds
	 */
	static int getLongClickTimeout(Context context) {
		if (isRunningEspressoTest())
			return context.getResources().getInteger(R.integer.long_click_timeout_test);
		else
			return context.getResources().getInteger(R.integer.long_click_timeout);
	}


	private static AtomicBoolean isRunningTest;

	/**
	 * Determines if the app is currently running an Espresso test
	 * @return true if currently running an Espresso test
	 */
	private static synchronized boolean isRunningEspressoTest() {
		if (null == isRunningTest){
			boolean isTest;

			try {
				Class.forName("android.support.test.espresso.Espresso");
				isTest = true;
			} catch (ClassNotFoundException e) {
				isTest = false;
			}

			isRunningTest = new AtomicBoolean(isTest);
		}

		return isRunningTest.get();
	}
}
