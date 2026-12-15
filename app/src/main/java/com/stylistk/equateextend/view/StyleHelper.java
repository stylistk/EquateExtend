package com.stylistk.equateextend.view;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.preference.PreferenceManager;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.RadioButton;
import android.widget.TextView;

import androidx.annotation.RequiresApi;

import com.stylistk.equateextend.R;

/**
 * The "Edge" visual style: every rounded pill becomes a rectangle with a
 * chamfered bottom-right corner, keypad presses highlight the text instead of
 * the key background, and checkboxes/radios become hard-edged.
 *
 * This sits next to the light/dark theme: it is a separate preference and,
 * like the theme, takes effect by recreating the activity.
 */
public final class StyleHelper {

	public static final String PREF_KEY = "app_style";
	public static final String MATERIAL = "material";
	public static final String EDGE = "edge";

	/** Marker for views whose background was already styled on purpose. */
	private static final Object TAG_KEEP = new Object();

	/** The one brand amber, shared by every Java-drawn surface. */
	public static final int AMBER = 0xFFFFBB00;
	private static final int PRESS_RED = 0xFFFF6666;

	private StyleHelper() {
	}

	public static String getStyle(Context context) {
		return PreferenceManager.getDefaultSharedPreferences(context)
				  .getString(PREF_KEY, MATERIAL);
	}

	public static void setStyle(Context context, String style) {
		PreferenceManager.getDefaultSharedPreferences(context)
				  .edit().putString(PREF_KEY, style).apply();
	}

	public static boolean isEdge(Context context) {
		return EDGE.equals(getStyle(context));
	}

	// ------------------------------------------------------------------
	// Drawables
	// ------------------------------------------------------------------

	public static int dp(Context c, int dp) {
		return Math.round(dp * c.getResources().getDisplayMetrics().density);
	}

	/** Chamfer that scales with the view and is capped at 36dp. */
	public static ChamferDrawable chamfer(Context c, int color) {
		return new ChamferDrawable(color, -1, dp(c, 36));
	}

	/** Chamfer with an exact size, for dialogs and the drawer header. */
	public static ChamferDrawable chamfer(Context c, int color, int dp) {
		return new ChamferDrawable(color, dp(c, dp), dp(c, 36));
	}

	public static StateListDrawable chamferStates(Context c,
			  int normal, int pressed) {
		StateListDrawable s = new StateListDrawable();
		s.addState(new int[]{android.R.attr.state_pressed}, chamfer(c, pressed));
		s.addState(new int[]{}, chamfer(c, normal));
		return s;
	}

	private static ColorStateList pressedText(int normal) {
		return new ColorStateList(
				  new int[][]{ new int[]{android.R.attr.state_pressed}, new int[]{} },
				  new int[]{ AMBER, normal });
	}

	// ------------------------------------------------------------------
	// Activity
	// ------------------------------------------------------------------

	public static void applyActivity(Activity activity) {
		if (isEdge(activity)) {
			styleKeypad(activity);
			View content = activity.findViewById(android.R.id.content);
			if (content != null) applyTree(content);
		}
		styleDrawer(activity);
	}

	private static final int[] KEYPAD_IDS = {
		R.id.clear_button, R.id.percent_button, R.id.divide_button,
		R.id.multiply_button, R.id.minus_button, R.id.plus_button,
		R.id.seven_button, R.id.eight_button, R.id.nine_button,
		R.id.four_button, R.id.five_button, R.id.six_button,
		R.id.one_button, R.id.two_button, R.id.three_button,
		R.id.zero_button, R.id.decimal_button,
		R.id.open_para_button, R.id.close_para_button
	};

	private static void styleKeypad(Activity a) {
		for (int id : KEYPAD_IDS) {
			View v = a.findViewById(id);
			if (v instanceof TextView) styleTextKey((TextView) v);
		}
		View equals = a.findViewById(R.id.equals_button);
		if (equals instanceof TextView) styleEquals((TextView) equals);
		View back = a.findViewById(R.id.backspace_button);
		if (back instanceof ImageButton) styleBackspace((ImageButton) back);
	}

	/** A keypad key keeps no shape: only its text turns amber when pressed. */
	private static void styleTextKey(TextView key) {
		key.setBackground(null);
		key.setTextColor(pressedText(key.getCurrentTextColor()));
		key.setTag(TAG_KEEP);
	}

	private static void styleEquals(TextView equals) {
		Context c = equals.getContext();
		boolean light = ThemeHelper.isLight(c);
		int normalBg = light ? Color.WHITE : Color.BLACK;
		int pressedBg = androidx.core.content.ContextCompat.getColor(c,
				  R.color.equal_button_highlight);
		equals.setBackground(chamferStates(c, normalBg, pressedBg));
		equals.setTextColor(new ColorStateList(
				  new int[][]{ new int[]{android.R.attr.state_pressed}, new int[]{} },
				  new int[]{ Color.BLACK, AMBER }));
		equals.setTag(TAG_KEEP);
	}

	private static void styleBackspace(ImageButton back) {
		back.setBackground(null);
		back.setImageTintList(new ColorStateList(
				  new int[][]{ new int[]{android.R.attr.state_pressed}, new int[]{} },
				  new int[]{ PRESS_RED, 0xFF909090 }));
		back.setTag(TAG_KEEP);
	}

	// ------------------------------------------------------------------
	// Generic tree walk
	// ------------------------------------------------------------------

	public static void applyTree(View root) {
		if (root == null || !isEdge(root.getContext())) return;
		walk(root);
	}

	private static void walk(View v) {
		if (v instanceof CheckBox) {
			((CheckBox) v).setButtonDrawable(R.drawable.checkbox_button_edge);
			((CheckBox) v).setButtonTintList(null);
		} else if (v instanceof RadioButton) {
			((RadioButton) v).setButtonDrawable(R.drawable.radio_button_edge);
			((RadioButton) v).setButtonTintList(null);
		} else if (v instanceof TextView && v.getTag() != TAG_KEEP) {
			Drawable bg = v.getBackground();
			Drawable edge = chamferize(v.getContext(), bg);
			if (edge != null && edge != bg) {
				// Unit keys keep a hair of space inside their cell so the
				// chamfered square does not touch the neighbouring key.
				if (v instanceof ConvertButton)
					edge = new InsetDrawable(edge, dp(v.getContext(), 1));
				v.setBackground(edge);
			}
		}
		if (v instanceof ViewGroup) {
			ViewGroup g = (ViewGroup) v;
			for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i));
		}
	}

	/**
	 * Turn a rounded background into its chamfered equivalent, keeping the
	 * colour of every state.  Flat colours and ripples are left alone.
	 */
	private static Drawable chamferize(Context c, Drawable d) {
		if (d == null) return null;
		// Older Android versions cannot enumerate a selector's states.
		if (d instanceof StateListDrawable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
			StateListDrawable s = (StateListDrawable) d;
			StateListDrawable out = new StateListDrawable();
			boolean changed = false;
			for (int i = 0; i < s.getStateCount(); i++) {
				Drawable child = s.getStateDrawable(i);
				Drawable edge = chamferize(c, child);
				if (edge != child) changed = true;
				out.addState(s.getStateSet(i), edge != null ? edge : child);
			}
			return changed ? out : d;
		}
		if (d instanceof GradientDrawable && Build.VERSION.SDK_INT >= 24) {
			GradientDrawable g = (GradientDrawable) d;
			// Ovals (the unit keys) become chamfered squares too.
			if (!hasCorners(g) && g.getShape() != GradientDrawable.OVAL) return d;
			int color = solidColor(g);
			if (color == 0) return d;
			return chamfer(c, color);
		}
		if (d instanceof RippleDrawable) {
			// Keep the ripple: its shape is the touch feedback on menu rows.
			return d;
		}
		return d;
	}

	@RequiresApi(Build.VERSION_CODES.N)
	private static boolean hasCorners(GradientDrawable g) {
		if (g.getCornerRadius() > 0) return true;
		float[] radii = g.getCornerRadii();
		if (radii != null) for (float r : radii) if (r > 0) return true;
		return false;
	}

	@RequiresApi(Build.VERSION_CODES.N)
	private static int solidColor(GradientDrawable g) {
		ColorStateList cs = g.getColor();
		if (cs == null) return 0;
		return cs.getDefaultColor();
	}

	// ------------------------------------------------------------------
	// Dialogs and popups
	// ------------------------------------------------------------------

	/**
	 * Give the dialog a drop shadow in every theme and style.  A real window
	 * elevation lets the system draw the shadow outside the window bounds, so
	 * it fades out smoothly instead of being cut off at the shape's edge.
	 * In Edge the window itself is also chamfered (32dp).
	 */
	public static void applyDialog(Dialog dialog) {
		if (dialog == null) return;
		Window w = dialog.getWindow();
		if (w == null) return;
		ViewUtils.fitDialogToScreen(dialog);
		boolean edge = isEdge(dialog.getContext());
		if (edge) {
			w.setBackgroundDrawable(chamfer(dialog.getContext(), AMBER, 32));
			applyTree(w.getDecorView());
		}
		// Both styles share the same press highlight per theme.
		styleDialogButtons(w.getDecorView());
		// Light themes keep the shadow but at a softer colour.  The window
		// already reserves surface inset for it, so adding padding here would
		// only make the visible frame taller than the content.
		if (ThemeHelper.isLight(dialog.getContext()) && Build.VERSION.SDK_INT >= 28) {
			// Keep the platform shadow but make the clipped last step faint.
			w.getDecorView().setOutlineSpotShadowColor(0x50000000);
			w.getDecorView().setOutlineAmbientShadowColor(0x50000000);
		}
		registerDialog(dialog);
		installLightScrim(dialog);
	}

	// ------------------------------------------------------------------
	// Light-theme dialog scrim
	// ------------------------------------------------------------------

	/** Same white veil the drawer lays over the screen in light themes. */
	private static final int LIGHT_DIALOG_SCRIM = 0x8CFFFFFF;

	private static final java.util.WeakHashMap<Activity, Integer> sScrimCount =
			  new java.util.WeakHashMap<>();
	private static final java.util.WeakHashMap<Activity, View> sScrimViews =
			  new java.util.WeakHashMap<>();
	private static final java.util.WeakHashMap<View, Boolean> sScrimmedDecors =
			  new java.util.WeakHashMap<>();

	/**
	 * In light themes the drawer lightens the screen with a white veil
	 * instead of darkening it.  Dialogs get the same veil: the platform dim
	 * is switched off and a white overlay is drawn in the activity behind
	 * the dialog, so the main screen stays light instead of turning grey.
	 */
	private static void installLightScrim(final Dialog dialog) {
		if (!ThemeHelper.isLight(dialog.getContext())) return;
		Window w = dialog.getWindow();
		if (w == null) return;
		w.setDimAmount(0f);
		final Activity activity = activityOf(dialog.getContext());
		if (activity == null) return;
		final View decor = w.getDecorView();
		decor.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
			@Override
			public void onViewAttachedToWindow(View v) {
				if (sScrimmedDecors.put(decor, Boolean.TRUE) == null) addScrim(activity);
			}

			@Override
			public void onViewDetachedFromWindow(View v) {
				if (sScrimmedDecors.remove(decor) != null) removeScrim(activity);
			}
		});
		if (decor.isAttachedToWindow() && sScrimmedDecors.put(decor, Boolean.TRUE) == null)
			addScrim(activity);
	}

	private static void addScrim(Activity activity) {
		Integer n = sScrimCount.get(activity);
		int count = n == null ? 0 : n;
		sScrimCount.put(activity, count + 1);
		if (count > 0) return;
		View content = activity.findViewById(android.R.id.content);
		if (!(content instanceof ViewGroup)) return;
		View scrim = new View(activity);
		scrim.setBackgroundColor(LIGHT_DIALOG_SCRIM);
		((ViewGroup) content).addView(scrim, new android.widget.FrameLayout.LayoutParams(
				  ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		sScrimViews.put(activity, scrim);
	}

	private static void removeScrim(Activity activity) {
		Integer n = sScrimCount.get(activity);
		int count = n == null ? 0 : n;
		if (count > 1) {
			sScrimCount.put(activity, count - 1);
			return;
		}
		sScrimCount.remove(activity);
		View scrim = sScrimViews.remove(activity);
		if (scrim != null && scrim.getParent() instanceof ViewGroup)
			((ViewGroup) scrim.getParent()).removeView(scrim);
	}

	/** Unwrap the Activity from a dialog's themed context. */
	private static Activity activityOf(Context c) {
		while (c instanceof android.content.ContextWrapper) {
			if (c instanceof Activity) return (Activity) c;
			Context base = ((android.content.ContextWrapper) c).getBaseContext();
			if (base == null || base == c) break;
			c = base;
		}
		return c instanceof Activity ? (Activity) c : null;
	}

	/**
	 * Dialogs currently on screen, newest last.  The overlay toast uses it so
	 * it can attach to the top dialog's window and draw above it instead of
	 * behind it.  Weak, so a dismissed dialog can be collected.
	 */
	private static final java.util.List<java.lang.ref.WeakReference<Dialog>>
			  sOpenDialogs = new java.util.ArrayList<>();

	private static void registerDialog(Dialog dialog) {
		for (int i = sOpenDialogs.size() - 1; i >= 0; i--) {
			Dialog d = sOpenDialogs.get(i).get();
			if (d == null || d == dialog || !d.isShowing()) sOpenDialogs.remove(i);
		}
		sOpenDialogs.add(new java.lang.ref.WeakReference<>(dialog));
	}

	/** Content view of the topmost showing dialog, or null when none is. */
	public static ViewGroup topDialogContent() {
		for (int i = sOpenDialogs.size() - 1; i >= 0; i--) {
			Dialog d = sOpenDialogs.get(i).get();
			if (d == null || !d.isShowing()) {
				sOpenDialogs.remove(i);
				continue;
			}
			View decor = d.getWindow() != null ? d.getWindow().getDecorView() : null;
			View content = decor != null ? decor.findViewById(android.R.id.content) : null;
			if (content instanceof ViewGroup) return (ViewGroup) content;
		}
		return null;
	}

	/** Decor view of the topmost showing dialog, or null when none is. */
	public static ViewGroup topDialogRoot() {
		for (int i = sOpenDialogs.size() - 1; i >= 0; i--) {
			Dialog d = sOpenDialogs.get(i).get();
			if (d == null || !d.isShowing()) {
				sOpenDialogs.remove(i);
				continue;
			}
			View decor = d.getWindow() != null ? d.getWindow().getDecorView() : null;
			if (decor instanceof ViewGroup) return (ViewGroup) decor;
		}
		return null;
	}

	/**
	 * In Edge the button-bar highlight (OK, Cancel, Done, Clear, Undo...) is a
	 * sharp rectangle with the bottom-right corner cut, instead of the
	 * platform's rounded ripple.
	 */
	private static void styleDialogButtons(View v) {
		if (v == null) return;
		if (v instanceof Button
				  || v.getId() == android.R.id.button1
				  || v.getId() == android.R.id.button2
				  || v.getId() == android.R.id.button3) {
			applyButtonHighlight(v);
		}
		if (v instanceof ViewGroup) {
			ViewGroup g = (ViewGroup) v;
			for (int i = 0; i < g.getChildCount(); i++) styleDialogButtons(g.getChildAt(i));
		}
	}

	/**
	 * Give a dialog button the shared press highlight: a soft tint in light
	 * themes and a deeper one in dark themes.  Edge cuts its corner, Material
	 * keeps the platform's rounded shape but gets the same colour.
	 */
	public static void applyButtonHighlight(View v) {
		if (v == null) return;
		Context c = v.getContext();
		// Light mode lifts the button with a white wash; dark mode uses the
		// deeper black tint so both styles match in each theme.
		int color = ThemeHelper.isLight(c) ? 0x33FFFFFF : 0x33000000;
		if (isEdge(c)) {
			RippleDrawable ripple = new RippleDrawable(
					  ColorStateList.valueOf(color), null, chamfer(c, Color.WHITE));
			v.setBackground(ripple);
			v.setTag(TAG_KEEP);
		} else {
			tintRipple(v.getBackground(), color);
		}
	}

	/** Recolour the ripple inside a button background, keeping its shape. */
	private static void tintRipple(Drawable d, int color) {
		if (d instanceof RippleDrawable) {
			((RippleDrawable) d).setColor(ColorStateList.valueOf(color));
		} else if (d instanceof InsetDrawable) {
			tintRipple(((InsetDrawable) d).getDrawable(), color);
		} else if (d instanceof LayerDrawable) {
			LayerDrawable l = (LayerDrawable) d;
			for (int i = 0; i < l.getNumberOfLayers(); i++) tintRipple(l.getDrawable(i), color);
		}
	}

	// ------------------------------------------------------------------
	// Drawer
	// ------------------------------------------------------------------

	private static void styleDrawer(Activity a) {
		boolean edge = isEdge(a);
		boolean light = ThemeHelper.isLight(a);
		int panel = light ? Color.WHITE : Color.BLACK;

		View header = a.findViewById(R.id.nav_header);
		if (header != null && edge)
			header.setBackground(chamfer(a, AMBER, 36));

		View container = a.findViewById(R.id.nav_container);
		// In Edge the body stops at the header's chamfer, so the strip to its
		// right must stay transparent instead of painting the panel colour
		// all the way to the drawer's edge.
		if (container != null)
			container.setBackgroundColor(edge ? Color.TRANSPARENT : panel);
		// Edge keeps the container transparent, so it has no outline and casts
		// no shadow.  Give it one so the drawer edge matches Material.
		if (edge && light && container != null) {
			if (container.getElevation() <= 0) container.setElevation(dp(a, 8));
			final int panelInset = dp(a, 36);
			container.setOutlineProvider(new ViewOutlineProvider() {
				@Override
				public void getOutline(View view, Outline outline) {
					// The visible Edge panel stops 36dp before the drawer's
					// edge.  Casting from there keeps one shadow attached to
					// the white panel instead of a second band in the strip.
					outline.setRect(0, 0, Math.max(0, view.getWidth() - panelInset),
							  view.getHeight());
					outline.setAlpha(1f);
				}
			});
		}

		View body = a.findViewById(R.id.nav_body);
		if (body != null) {
			if (edge) {
				ViewGroup.LayoutParams lp = body.getLayoutParams();
				if (lp instanceof ViewGroup.MarginLayoutParams) {
					((ViewGroup.MarginLayoutParams) lp).rightMargin = dp(a, 36);
					body.setLayoutParams(lp);
				}
			}
			body.setBackgroundColor(panel);
		}

		shrinkHeaderForLandscape(a, header);
	}

	/**
	 * In landscape the drawer is short, and the brand block alone can eat most
	 * of it.  Scale the mark and name down so they stay visible but leave room
	 * for the utilities and settings lists.
	 */
	private static void shrinkHeaderForLandscape(Activity a, View header) {
		if (a.getResources().getConfiguration().orientation
				  != Configuration.ORIENTATION_LANDSCAPE) return;
		if (header != null)
			header.setPadding(header.getPaddingLeft(), dp(a, 2),
					  header.getPaddingRight(), dp(a, 6));
		TextView symbol = a.findViewById(R.id.nav_header_symbol);
		if (symbol != null) {
			// A bit larger, but still below the status bar inset.
			symbol.setTextSize(48);
			ViewGroup.LayoutParams lp = symbol.getLayoutParams();
			if (lp instanceof ViewGroup.MarginLayoutParams)
				((ViewGroup.MarginLayoutParams) lp).topMargin = 0;
		}
		TextView name = a.findViewById(R.id.nav_header_name);
		if (name != null) {
			name.setTextSize(18);
			ViewGroup.LayoutParams lp = name.getLayoutParams();
			if (lp instanceof ViewGroup.MarginLayoutParams)
				((ViewGroup.MarginLayoutParams) lp).topMargin = -dp(a, 16);
		}
	}
}
