package com.stylistk.equateextend.view;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.Html;
import android.text.Spanned;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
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

	/** Shared look for every dialog scroll indicator: thin and faint. */
	public static final int DIALOG_SCROLLBAR_COLOR = 0x55333333;
	public static final float DIALOG_SCROLLBAR_WIDTH_DP = 2.5f;

	/** Background every dialog is painted with (light and dark themes). */
	public static final int DIALOG_BACKGROUND = 0xFFFFBB00;

	/**
	 * Style an EditText as the search field used by the Unit View and Change
	 * Currency dialogs.  Both dialogs call this so the hint, cursor, text and
	 * 1dp underline are positioned and sized identically.
	 */
	public static void styleSearchField(android.widget.EditText field, Context c) {
		if (field == null || c == null) return;
		field.setSingleLine(true);
		field.setTextSize(16);
		field.setTextColor(0xFF333333);
		field.setHintTextColor(0xFF666666);
		field.setHighlightColor(Color.WHITE);
		field.setCursorVisible(true);
		// One padding value for both dialogs keeps the hint text, the cursor
		// and the underline at the same distance from each other.
		field.setPadding(0, dpToPx(c, 6), 0, dpToPx(c, 6));
		field.setMinHeight(0);

		// A 2dp soft grey underline, thicker than the platform hairline and
		// the same in every dialog.  The field keeps explicit padding, so the
		// hint text still has room.
		field.setBackground(androidx.core.content.ContextCompat.getDrawable(
				c, R.drawable.search_field_underline));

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
		// Keep the dialog readable in landscape: cap its width instead of
		// stretching it across the whole screen.
		width = Math.min(width, (int) (MAX_DIALOG_WIDTH_DP * dm.density));
		w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
	}

	/** Widest a dialog may get, so landscape does not stretch it edge to edge. */
	public static final int MAX_DIALOG_WIDTH_DP = 420;

	/**
	 * Tallest a scrolling list inside a dialog should get.  Leaves room for
	 * the title, search row and buttons on a short landscape screen, where a
	 * fraction of the screen alone would still be nearly everything.
	 */
	public static int dialogListMaxHeight(Context c) {
		DisplayMetrics dm = c.getResources().getDisplayMetrics();
		// Reserve at most half the screen for the chrome: a fixed 360dp is
		// most of a landscape phone, which left the list a row tall.
		int reserve = Math.min(dpToPx(c, 360), dm.heightPixels / 2);
		return Math.min((int) (dm.heightPixels * 0.55f), dm.heightPixels - reserve);
	}

	/**
	 * Bound a scrolling view's height to its content, capped for the screen,
	 * so it scrolls itself instead of being stretched by (or stretching) a
	 * wrapping parent.  Call once the rows are in.
	 */
	public static void capScrollableHeight(final View scroller, final float maxFraction) {
		if (scroller == null) return;
		scroller.post(() -> {
			Context c = scroller.getContext();
			DisplayMetrics dm = c.getResources().getDisplayMetrics();
			int maxH = Math.min((int) (dm.heightPixels * maxFraction), dialogListMaxHeight(c));
			int h;
			if (scroller instanceof android.widget.ListView
					  && ((android.widget.ListView) scroller).getAdapter() != null) {
				// Measuring a ListView only accounts for the children it has
				// attached so far, which underestimates a long list.  Count
				// the rows instead.
				android.widget.ListView list = (android.widget.ListView) scroller;
				int count = list.getAdapter().getCount();
				int rowH = list.getChildCount() > 0 ? list.getChildAt(0).getHeight() : 0;
				if (rowH <= 0 && count > 0) {
					View sample = list.getAdapter().getView(0, null, list);
					int width = list.getWidth() > 0 ? list.getWidth() : dm.widthPixels;
					sample.measure(
							  View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
							  View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
					rowH = sample.getMeasuredHeight();
				}
				h = Math.min(count * Math.max(rowH, 1), maxH);
			} else {
				int width = scroller.getWidth();
				if (width <= 0) width = dm.widthPixels;
				scroller.measure(
						  View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
						  View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST));
				h = Math.min(scroller.getMeasuredHeight(), maxH);
			}
			ViewGroup.LayoutParams lp = scroller.getLayoutParams();
			if (lp != null && lp.height != h) {
				lp.height = h;
				scroller.setLayoutParams(lp);
			}
			// If a wrapping ScrollView around the dialog content can still
			// scroll, it would take the drag and scroll the pinned search row
			// away.  Trim the list by exactly that overflow so it cannot.
			ScrollView outer = findAncestorScroll(scroller);
			if (outer != null) trimOverflow(scroller, outer, dpToPx(c, 120), 3);
		});
	}

	/**
	 * Keep a dialog inside the screen and make its contents scroll when they
	 * do not fit.  The custom content is wrapped in a ScrollView (unless it
	 * already scrolls), and the window height is capped at the screen.  Call
	 * after showing; safe to call more than once.
	 */
	public static void fitDialogToScreen(final Dialog dialog) {
		if (dialog == null) return;
		final Window w = dialog.getWindow();
		if (w == null) return;
		final Context c = dialog.getContext();
		final DisplayMetrics dm = c.getResources().getDisplayMetrics();

		android.view.WindowManager.LayoutParams lp = w.getAttributes();
		int maxW = Math.min((int) (MAX_DIALOG_WIDTH_DP * dm.density),
				  dm.widthPixels - dpToPx(c, 48));
		if (lp.width <= 0 || lp.width > maxW) {
			lp.width = maxW;
			w.setAttributes(lp);
		}

		View custom = dialog.findViewById(android.R.id.custom);
		if (custom instanceof ViewGroup) {
			ViewGroup panel = (ViewGroup) custom;
			if (panel.getChildCount() == 1) {
				View child = panel.getChildAt(0);
				if (!isScrollable(child)) {
					ScrollView scroll = new ScrollView(c);
					scroll.setFillViewport(false);
					// No fading edge: on a light dialog it reads as a thin
					// white line at the bottom of the content.
					scroll.setVerticalFadingEdgeEnabled(false);
					scroll.setHorizontalFadingEdgeEnabled(false);
					panel.removeView(child);
					scroll.addView(child, new FrameLayout.LayoutParams(
							  ViewGroup.LayoutParams.MATCH_PARENT,
							  ViewGroup.LayoutParams.WRAP_CONTENT));
					panel.addView(scroll, new FrameLayout.LayoutParams(
							  ViewGroup.LayoutParams.MATCH_PARENT,
							  ViewGroup.LayoutParams.WRAP_CONTENT));
				}
			}
		}

		final View decor = w.getDecorView();
		// Style at once, not only after the first layout: otherwise the
		// platform's thick, dark indicator is drawn for a moment before the
		// thin one replaces it.
		styleScrollbars(decor, c);
		decor.post(() -> {
			// Keep a strip free above and below the window so its elevation
			// shadow has room to fade instead of being cut at the screen edge.
			int maxH = Math.min((int) (dm.heightPixels * 0.92f),
					  dm.heightPixels - dpToPx(c, 96));
			int width = w.getAttributes().width > 0
					  ? w.getAttributes().width : dm.widthPixels;
			decor.measure(
					  View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
					  View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST));
			if (decor.getMeasuredHeight() > maxH) {
				android.view.WindowManager.LayoutParams attrs = w.getAttributes();
				attrs.height = maxH;
				w.setAttributes(attrs);
			}
			styleScrollbars(decor, c);
			// Plain 1-2dp divider views (the platform ones between the
			// content and the title or button bar) read as yellow lines on
			// the amber dialog.  Hide them, as the historical USD dialog did.
			final int thin = dpToPx(c, 2);
			hideThinDividers(decor, thin, custom);
			// Chrome can be added after the first layout (button bars, list
			// footers), so keep sweeping on later passes as well.
			decor.addOnLayoutChangeListener((v, left, top, right, bottom,
					  oldLeft, oldTop, oldRight, oldBottom) -> hideThinDividers(decor, thin, custom));
		});
	}

	/**
	 * Hide plain divider views no taller than {@code maxHeightPx}, but leave
	 * the dialog's own content alone: the thin rules and tab underlines that
	 * the dialogs build themselves are intentional.  Only the platform chrome
	 * around the content is swept.
	 */
	private static void hideThinDividers(View root, int maxHeightPx, View content) {
		if (!(root instanceof ViewGroup)) return;
		ViewGroup group = (ViewGroup) root;
		for (int i = group.getChildCount() - 1; i >= 0; i--) {
			View child = group.getChildAt(i);
			if (child == content) continue;
			if (child.getVisibility() != View.VISIBLE) continue;
			if (child.getHeight() > 0 && child.getHeight() <= maxHeightPx) {
				// A divider is sometimes wrapped in a one-line FrameLayout,
				// so containers count too as long as they are this thin.
				child.setVisibility(View.GONE);
			} else if (child instanceof ViewGroup) {
				hideThinDividers(child, maxHeightPx, content);
			}
		}
	}

	/**
	 * Give every scrollable child the same thin, faint indicator.  Dialogs
	 * build their lists in many places, so a tree walk is the only way they
	 * all match.
	 */
	public static void styleScrollbars(View root, Context c) {
		if (root == null || c == null) return;
		if (isScrollable(root)) {
			// Fade rows out at both ends while there is more beyond them.
			// The fading edge is painted with the view's solid colour, so
			// give the scroller the dialog background first: otherwise it
			// fades to white and reads as a white line on the amber dialog.
			// ListViews always get it (they never reach the dialog corners),
			// which is the only way to recolour a list that already has a
			// background of its own.
			if (root instanceof android.widget.ListView || root.getBackground() == null)
				root.setBackgroundColor(DIALOG_BACKGROUND);
			// The platform fading edge paints a translucent band of the
			// background colour over the rows, which reads as a thin yellow
			// line on the amber dialogs.  Lists fade their rows instead;
			// other scrollers keep the normal fading edge.
			if (root instanceof android.widget.ListView) {
				android.widget.ListView list = (android.widget.ListView) root;
				list.setSelector(new ColorDrawable(Color.TRANSPARENT));
				ListFade.install(list);
			} else {
				root.setVerticalFadingEdgeEnabled(true);
				root.setFadingEdgeLength(dpToPx(c, 16));
			}
			root.setHorizontalFadingEdgeEnabled(false);
			root.setHorizontalScrollBarEnabled(false);
			// The platform scroll indicator is a light 1dp band drawn at the
			// top and bottom of a scrollable view.  On the amber dialogs it
			// reads as the thin yellow line, and the row fade already shows
			// that there is more content.
			if (android.os.Build.VERSION.SDK_INT >= 23) root.setScrollIndicators(0);
			// The overscroll glow is tinted amber and reads as a yellow line
			// at the top or bottom while dragging past the end.
			root.setOverScrollMode(View.OVER_SCROLL_NEVER);
			applyThinScrollbar(root, c, DIALOG_SCROLLBAR_COLOR, DIALOG_SCROLLBAR_WIDTH_DP);
			root.setScrollbarFadingEnabled(true);
			// Same recipe that removed the odd line in the historical USD
			// dialog: no divider, no divider height, transparent cache color.
			if (root instanceof android.widget.ListView) {
				android.widget.ListView list = (android.widget.ListView) root;
				list.setDivider(null);
				list.setDividerHeight(0);
				list.setFooterDividersEnabled(false);
				list.setHeaderDividersEnabled(false);
				list.setCacheColorHint(Color.TRANSPARENT);
			}
		}
		if (root instanceof ViewGroup) {
			ViewGroup group = (ViewGroup) root;
			for (int i = 0; i < group.getChildCount(); i++)
				styleScrollbars(group.getChildAt(i), c);
		}
	}

	/**
	 * Stop a parent such as a ScrollView from taking over a drag that started
	 * on a child.  The flag has to reach every ancestor, not just the direct
	 * parent, or the scrolling container still intercepts the gesture.
	 */
	public static void disallowAncestorIntercept(View v, boolean disallow) {
		if (v == null) return;
		android.view.ViewParent p = v.getParent();
		while (p != null) {
			p.requestDisallowInterceptTouchEvent(disallow);
			if (!(p instanceof View)) break;
			p = ((View) p).getParent();
		}
	}

	/**
	 * Shrink the list by exactly the amount a wrapping ScrollView can still
	 * scroll, retrying while the layout settles, so a drag always reaches the
	 * list instead of scrolling the pinned search row away.
	 */
	private static void trimOverflow(final View scroller, final ScrollView outer,
	                                 final int floor, final int attempts) {
		outer.post(() -> {
			if (attempts <= 0 || outer.getChildCount() == 0) return;
			int overflow = outer.getChildAt(0).getHeight() - outer.getHeight();
			if (overflow <= 0) return;
			ViewGroup.LayoutParams lp = scroller.getLayoutParams();
			if (lp == null) return;
			int next = Math.max(floor, lp.height - overflow);
			if (next == lp.height) return;
			lp.height = next;
			scroller.setLayoutParams(lp);
			trimOverflow(scroller, outer, floor, attempts - 1);
		});
	}

	/** Nearest ScrollView above a view, if any. */
	private static ScrollView findAncestorScroll(View v) {
		android.view.ViewParent p = v.getParent();
		while (p instanceof View) {
			if (p instanceof ScrollView) return (ScrollView) p;
			p = ((View) p).getParent();
		}
		return null;
	}

	private static boolean isScrollable(View v) {
		return v instanceof ScrollView
				  || v instanceof android.widget.AdapterView
				  || v instanceof androidx.recyclerview.widget.RecyclerView
				  || v instanceof androidx.core.widget.NestedScrollView;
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
			// Only cap, never freeze: setting an explicit height even when the
			// content is shorter stopped a list from growing later (the
			// currency dialog stayed a few rows tall).
			if (measured > maxH) {
				android.view.WindowManager.LayoutParams lp = w.getAttributes();
				lp.height = maxH;
				w.setAttributes(lp);
			}
		});
	}

	/**
	 * Open a compact dropdown list under an anchor view.  The list is a
	 * rounded rectangle: white with black text in light mode, black with
	 * white text in dark mode, and the selected row is bold.
	 */
	public interface OnDropdownPick {
		void onPick(int index);
	}

	// Row text hugs the right edge and the list's right text edge lines up
	// with the anchor's text (the default for currency and unit chips).
	public static final int DROPDOWN_END = 0;
	// Row text hugs the left edge and the list's left text edge lines up
	// with the anchor's text.
	public static final int DROPDOWN_START = 1;
	// Row text hugs the left edge (so leading icons line up) and the list is
	// horizontally centred on the anchor.
	public static final int DROPDOWN_CENTER = 2;

	public static void showDropdown(View anchor, CharSequence[] items, int selected,
	                                OnDropdownPick listener) {
		showDropdown(anchor, items, selected, DROPDOWN_END, listener);
	}

	public static void showDropdown(View anchor, CharSequence[] items, int selected,
	                                int mode, OnDropdownPick listener) {
		if (anchor == null || items == null) return;
		final Context c = anchor.getContext();
		boolean light = ThemeHelper.isLight(c);

		LinearLayout list = new LinearLayout(c);
		list.setOrientation(LinearLayout.VERTICAL);
		list.setPadding(dpToPx(c, 6), dpToPx(c, 6), dpToPx(c, 6), dpToPx(c, 6));

		java.util.List<TextView> rows = new java.util.ArrayList<>();
		for (int i = 0; i < items.length; i++) {
			TextView row = new TextView(c);
			row.setText(items[i]);
			row.setTextSize(15);
			row.setTextColor(light ? Color.BLACK : Color.WHITE);
			row.setGravity(mode == DROPDOWN_END ? Gravity.END : Gravity.START);
			row.setPadding(dpToPx(c, 12), dpToPx(c, 9), dpToPx(c, 12), dpToPx(c, 9));
			if (i == selected) row.setTypeface(null, android.graphics.Typeface.BOLD);
			list.addView(row, new LinearLayout.LayoutParams(
					ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
			rows.add(row);
		}

		ScrollView scroller = new ScrollView(c);
		scroller.addView(list);
		int popupColor = light ? Color.WHITE : Color.BLACK;
		android.graphics.drawable.Drawable bg;
		if (StyleHelper.isEdge(c)) {
			// Edge style: a chamfered card instead of the rounded one.
			bg = StyleHelper.chamfer(c, popupColor, 12);
		} else {
			android.graphics.drawable.GradientDrawable gd =
					new android.graphics.drawable.GradientDrawable();
			gd.setColor(popupColor);
			gd.setCornerRadius(dpToPx(c, 20));
			bg = gd;
		}
		// The rounded shape lives on a card that clips its children, so the
		// scroll indicator is cut to the shape instead of drawing over the
		// rounded corners.
		FrameLayout card = new FrameLayout(c);
		card.setBackground(bg);
		card.setClipToOutline(true);
		card.addView(scroller, new FrameLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		applyThinScrollbar(scroller, c,
				light ? DIALOG_SCROLLBAR_COLOR : 0x66FFFFFF,
				DIALOG_SCROLLBAR_WIDTH_DP);
		scroller.setScrollbarFadingEnabled(true);

		// As narrow as the widest entry allows, never the whole screen.
		android.text.TextPaint paint = new android.text.TextPaint();
		paint.setTextSize(spToPixels(c, 15));
		float widest = 0;
		for (CharSequence item : items)
			// Layout-aware width counts ImageSpans by the drawable's size,
			// where measureText would only count the space they replace.
			widest = Math.max(widest, android.text.Layout.getDesiredWidth(item, paint));
		// 36dp is exactly the list + row horizontal padding (6 + 12 each
		// side), so the widest label still fits with no wasted margin.
		int popupWidth = (int) Math.ceil(widest) + dpToPx(c, 36);

		DisplayMetrics dm = c.getResources().getDisplayMetrics();
		int maxHeight = (int) (dm.heightPixels * 0.6f);
		// The text-paint estimate can be a hair short for some labels, which
		// wraps a row.  Measure the real rows once unconstrained and keep the
		// wider result: still as narrow as possible, but never wrapped.
		list.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
				View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST));
		popupWidth = Math.max(popupWidth, list.getMeasuredWidth());
		// Measure the real rows instead of guessing a row height: an icon span
		// makes them taller, and a guess would force needless scrolling.
		list.measure(View.MeasureSpec.makeMeasureSpec(popupWidth, View.MeasureSpec.EXACTLY),
				View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST));
		// When everything fits, wrap instead of pinning the measured height:
		// the rows can still settle a little taller once attached.
		int height = list.getMeasuredHeight() < maxHeight
				? ViewGroup.LayoutParams.WRAP_CONTENT : maxHeight;

		// Shadow room: the card is elevated inside a padded transparent
		// wrapper, because a PopupWindow exactly as large as its content
		// clips the shadow at its own edges.  A spot shadow is offset
		// downward, so the bottom needs more clearance than the other
		// three sides or the window edge cuts it into a hard line.
		int shadowPad = dpToPx(c, 8);
		int shadowPadBottom = dpToPx(c, 16);
		FrameLayout popupRoot = new FrameLayout(c);
		popupRoot.setPadding(shadowPad, shadowPad, shadowPad, shadowPadBottom);
		popupRoot.setClipToPadding(false);
		popupRoot.setClipChildren(false);
		popupRoot.addView(card, new FrameLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		if (android.os.Build.VERSION.SDK_INT >= 21) {
			card.setElevation(dpToPx(c, 6));
			if (android.os.Build.VERSION.SDK_INT >= 28) {
				// Half the previous shadow opacity.
				card.setOutlineSpotShadowColor(0x80000000);
				card.setOutlineAmbientShadowColor(0x80000000);
			}
		}

		int windowHeight = height == ViewGroup.LayoutParams.WRAP_CONTENT
				? ViewGroup.LayoutParams.WRAP_CONTENT : height + shadowPad + shadowPadBottom;
		final PopupWindow popup = new PopupWindow(popupRoot,
				popupWidth + 2 * shadowPad, windowHeight, true);
		popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
		popup.setOutsideTouchable(true);
		popup.setFocusable(true);

		for (int i = 0; i < rows.size(); i++) {
			final int index = i;
			rows.get(i).setOnClickListener(v -> {
				popup.dismiss();
				listener.onPick(index);
			});
		}
		// Start the list under its anchor, then nudge it back inside the
		// screen so it never gets clipped at an edge.
		int[] location = new int[2];
		anchor.getLocationOnScreen(location);
		int margin = dpToPx(c, 8);
		// The list text is inset by the list padding plus the row padding.
		int textInset = dpToPx(c, 6) + dpToPx(c, 12);
		int xoff;
		if (mode == DROPDOWN_CENTER) {
			xoff = anchor.getWidth() / 2 - popupWidth / 2;
		} else if (mode == DROPDOWN_START) {
			xoff = anchor.getPaddingLeft() - textInset;
		} else {
			// Anchor the list's right text edge to the anchor's text edge.
			xoff = anchor.getWidth() - anchor.getPaddingRight()
					- popupWidth + textInset;
		}
		int windowWidth = popupWidth + 2 * shadowPad;
		int left = location[0] + xoff - shadowPad;
		if (left + windowWidth > dm.widthPixels - margin)
			xoff -= left + windowWidth - (dm.widthPixels - margin);
		left = location[0] + xoff - shadowPad;
		if (left < margin)
			xoff += margin - left;
		// xoff positions the card; the window adds the shadow padding around it.
		popup.showAsDropDown(anchor, xoff - shadowPad, dpToPx(c, 4) - shadowPad);

		// A long list (currencies) opens scrolled to the current choice, but
		// only when it actually overflows: otherwise the first row would be
		// clipped for no reason.
		if (selected >= 0 && selected < rows.size()) {
			final View selectedRow = rows.get(selected);
			scroller.post(() -> {
				if (scroller.getChildCount() == 0) return;
				int contentHeight = scroller.getChildAt(0).getHeight();
				if (contentHeight > scroller.getHeight())
					scroller.scrollTo(0, Math.max(0, selectedRow.getTop()));
			});
		}
	}

	/**
	 * Put an AlertDialog's neutral button at the far left of its button bar,
	 * leaving the negative and positive buttons together on the right.
	 */
	public static void putNeutralButtonAtLeft(android.app.AlertDialog dialog) {
		if (dialog == null) return;
		android.widget.Button neutral =
				dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL);
		if (neutral == null) return;
		View parent = (View) neutral.getParent();
		if (!(parent instanceof LinearLayout)) return;
		LinearLayout panel = (LinearLayout) parent;
		// The weighted spacer normally pushes every button right; drop it.
		for (int i = 0; i < panel.getChildCount(); i++) {
			View child = panel.getChildAt(i);
			if (child instanceof android.widget.Space) {
				LinearLayout.LayoutParams lp =
						(LinearLayout.LayoutParams) child.getLayoutParams();
				lp.width = 0;
				lp.weight = 0;
				child.setLayoutParams(lp);
			}
		}
		LinearLayout.LayoutParams lp =
				(LinearLayout.LayoutParams) neutral.getLayoutParams();
		lp.width = 0;
		lp.weight = 1;
		neutral.setLayoutParams(lp);
		neutral.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
	}

	/**
	 * Keep a dialog's button bar at the bottom edge.  The dialog layout stacks
	 * the custom view and the buttons at the top, so a window taller than the
	 * content leaves the buttons floating mid-screen.  Giving the panel that
	 * holds {@code content} the remaining weight pushes them down.
	 */
	public static void pinDialogButtonsToBottom(Dialog dialog, View content) {
		if (dialog == null || content == null) return;
		View button = dialog.findViewById(android.R.id.button1);
		if (button == null || !(button.getParent() instanceof View)) return;
		View buttonPanel = (View) button.getParent();
		if (!(buttonPanel.getParent() instanceof ViewGroup)) return;
		final ViewGroup root = (ViewGroup) buttonPanel.getParent();

		// Walk up from the content to the direct child of the dialog root.
		View child = content;
		while (child.getParent() != null && child.getParent() != root
				&& child.getParent() instanceof View) {
			child = (View) child.getParent();
		}
		if (child.getParent() != root) return;
		if (!(child.getLayoutParams() instanceof LinearLayout.LayoutParams)) return;

		LinearLayout.LayoutParams lp =
				(LinearLayout.LayoutParams) child.getLayoutParams();
		lp.height = 0;
		lp.weight = 1;
		child.setLayoutParams(lp);

		// Every view between that panel and the content fills the space.
		View v = content;
		while (v != child) {
			ViewGroup.LayoutParams vlp = v.getLayoutParams();
			vlp.height = ViewGroup.LayoutParams.MATCH_PARENT;
			v.setLayoutParams(vlp);
			if (!(v.getParent() instanceof View)) break;
			v = (View) v.getParent();
		}
	}

	/**
	 * Let the dialog wrap its content, so a short dialog is exactly as tall as
	 * its content and the button bar sits right under it.  A scrolling content
	 * view is capped at a fraction of the screen: the dialog grows as content
	 * is added and only starts scrolling once that cap is reached.
	 */
	public static void fitDialogToContent(final Dialog dialog, final View content,
	                                      final float maxFraction) {
		if (dialog == null || content == null) return;
		final Window w = dialog.getWindow();
		if (w == null) return;
		android.view.WindowManager.LayoutParams lp = w.getAttributes();
		lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
		w.setAttributes(lp);

		if (!(content instanceof ScrollView)) return;
		final ScrollView scroll = (ScrollView) content;
		// Without this the scroll view stretches its child to the viewport,
		// so a shrinking page would never report a smaller height.
		scroll.setFillViewport(false);
		final View inner = scroll.getChildAt(0);
		if (inner == null) return;
		// Cap the scrolling area itself, not the window, and recompute on
		// every content change so added or removed rows resize the dialog
		// until scrolling becomes unavoidable.
		inner.addOnLayoutChangeListener((v, left, top, right, bottom,
		                                oldLeft, oldTop, oldRight, oldBottom) ->
				refitScrollContent(scroll, maxFraction));
	}

	/**
	 * Apply the content-driven height cap once more, after the next layout.
	 * Used when content changes in a way that may not trigger a layout change
	 * on the scrolling child itself, such as switching pages.
	 */
	public static void refitScrollContent(final View content, final float maxFraction) {
		if (!(content instanceof ScrollView)) return;
		final ScrollView scroll = (ScrollView) content;
		scroll.post(() -> {
			View inner = scroll.getChildAt(0);
			if (inner == null) return;
			int maxH = (int) (scroll.getResources().getDisplayMetrics()
					.heightPixels * maxFraction);
			// Leave room for the title, the button bar and the window margins,
			// otherwise the dialog is taller than the screen in landscape and
			// its last rows are cut off.  A fixed 240dp reserve eats most of a
			// landscape screen, so never reserve more than a third of it.
			int screenH = scroll.getResources().getDisplayMetrics().heightPixels;
			maxH = Math.min(maxH, screenH
					  - Math.min(dpToPx(scroll.getContext(), 240), screenH / 3));
			int contentH = inner.getHeight()
					+ scroll.getPaddingTop() + scroll.getPaddingBottom();
			int height = Math.min(contentH, maxH);
			ViewGroup.LayoutParams slp = scroll.getLayoutParams();
			if (slp != null && slp.height != height) {
				slp.height = height;
				scroll.setLayoutParams(slp);
			}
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
		// Prefer the topmost dialog's window: the activity content is behind
		// any dialog, so a toast added there would be hidden.  The dialog's
		// decor root also sits above its content and button bar.
		ViewGroup root = sOverlayRoot != null ? sOverlayRoot.get() : null;
		if (root == null || !root.isAttachedToWindow()) root = StyleHelper.topDialogRoot();
		if (root == null) {
			View content = activity.findViewById(android.R.id.content);
			if (content instanceof ViewGroup) root = (ViewGroup) content;
		}
		if (root == null) return;

		final TextView tv = new TextView(activity);
		tv.setText(text);
		tv.setTextColor(Color.BLACK);
		tv.setTextSize(14);
		if (StyleHelper.isEdge(activity)) {
			// Edge style: same chamfered rectangle as the rest of the UI.
			tv.setBackground(StyleHelper.chamfer(activity, StyleHelper.AMBER));
		} else {
			android.graphics.drawable.GradientDrawable toastBg =
					new android.graphics.drawable.GradientDrawable();
			toastBg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
			toastBg.setColor(StyleHelper.AMBER);
			toastBg.setCornerRadius(dpToPx(activity, 100));
			tv.setBackground(toastBg);
		}
		int padH = dpToPx(activity, 16);
		int padV = dpToPx(activity, 10);
		tv.setPadding(padH, padV, padH, padV);
		// A soft shadow keeps the pill readable when it floats over a
		// saturated dialog background such as the amber drawer header.
		// Light themes use a shorter, fainter shadow so it does not read as
		// a taller toast; dark themes keep their original shadow.
		if (android.os.Build.VERSION.SDK_INT >= 21) {
			boolean light = ThemeHelper.isLight(activity);
			tv.setElevation(dpToPx(activity, light ? 6 : 12));
			if (android.os.Build.VERSION.SDK_INT >= 28) {
				// 25% lighter than the previous shadow in each theme.
				int shadow = light ? 0x3C000000 : 0xBF000000;
				tv.setOutlineSpotShadowColor(shadow);
				tv.setOutlineAmbientShadowColor(shadow);
			}
		}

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
			// The dialog that owned this root can be dismissed between the
			// call and this runnable (for example the OK click that started
			// a rate update).  A toast added to a detached window would never
			// be seen, so fall back to the activity's content view.
			ViewGroup parent = toastParent;
			if (!parent.isAttachedToWindow()) {
				View content = activity.findViewById(android.R.id.content);
				if (!(content instanceof ViewGroup)) return;
				parent = (ViewGroup) content;
			}
			int stackOffset = 0;
			for (View shown : sActiveToasts) {
				if (shown.getParent() != parent) continue;
				int h = shown.getHeight() > 0 ? shown.getHeight() : shown.getMeasuredHeight();
				stackOffset += h + dpToPx(activity, TOAST_GAP_DP);
			}
			FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
					ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
			lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
			lp.bottomMargin = dpToPx(activity, 96) + stackOffset;
			parent.addView(tv, lp);
			// Keep the toast above the dialog's own children even if one of
			// them has a higher elevation.
			tv.bringToFront();
			tv.setTag(toastHeight);
			sActiveToasts.add(tv);
			// Fade in, stay twice as long, then fade out twice as slowly.
			final ViewGroup removeFrom = parent;
			tv.setAlpha(0f);
			tv.animate().alpha(1f).setDuration(TOAST_FADE_MS).withEndAction(() ->
					tv.animate().alpha(0f).setStartDelay(durationMs * 2L)
							.setDuration(TOAST_FADE_MS).withEndAction(() -> {
								removeFrom.removeView(tv);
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
