package com.stylistk.equateextend.view;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.text.Layout;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * TEMPORARY diagnostic logging for the key-text drift and the residual amber
 * line at list edges.  Every line is tagged so it can be filtered from a
 * logcat:
 *
 *   KEYGEOM      one line per visible key/text view after layout
 *   THINVIEW     one line per 1-2dp view the divider sweep finds
 *   YELLOWPROBE  pixels of the amber line found by rendering a dialog
 *
 * Remove this class and its call sites once both issues are pinned down.
 */
final class Diagnostics {

	private static final String TAG_KEY = "KEYGEOM";
	private static final String TAG_THIN = "THINVIEW";
	private static final String TAG_PROBE = "YELLOWPROBE";

	/** The measured colour of the line in the user's screenshots. */
	private static final int TARGET_R = 0xF6, TARGET_G = 0xC5, TARGET_B = 0x4A;
	private static final int TARGET_TOL = 10;

	private static long sLastKeyLog = 0L;

	private Diagnostics() {
	}

	// ------------------------------------------------------------------
	// Key geometry
	// ------------------------------------------------------------------

	/** Log the full key geometry once the tree has settled. */
	static void scheduleKeyGeometry(final View root) {
		if (root == null) return;
		root.getViewTreeObserver().addOnGlobalLayoutListener(
				  new ViewTreeObserver.OnGlobalLayoutListener() {
			@Override
			public void onGlobalLayout() {
				logKeyGeometry(root);
			}
		});
		// Layout listeners can miss a redraw after a recycled key gets a new
		// label, so also log at draw time (throttled) to catch the drift
		// exactly when the key is on screen.
		root.getViewTreeObserver().addOnDrawListener(() -> {
			long now = SystemClock.uptimeMillis();
			if (now - sLastKeyLog < 1000) return;
			sLastKeyLog = now;
			logKeyGeometryNow(root);
		});
	}

	private static void logKeyGeometry(View root) {
		long now = SystemClock.uptimeMillis();
		// Rotation and tab switches produce a burst of layout passes;
		// one log per burst is enough and keeps logcat readable.
		if (now - sLastKeyLog < 750) return;
		sLastKeyLog = now;
		logKeyGeometryNow(root);
	}

	private static void logKeyGeometryNow(View root) {
		Log.i(TAG_KEY, "---- layout " + root.getWidth() + "x" + root.getHeight()
				  + " rotation=" + rotation(root.getContext()) + " ----");
		walkKeys(root, 0, 0, 0);
	}

	private static String rotation(Context c) {
		if (c == null || c.getResources() == null) return "?";
		return c.getResources().getConfiguration().orientation ==
				  android.content.res.Configuration.ORIENTATION_LANDSCAPE ? "land" : "port";
	}

	private static void walkKeys(View v, int depth, int offX, int offY) {
		if (v == null || v.getVisibility() != View.VISIBLE) return;
		int x = offX + v.getLeft();
		int y = offY + v.getTop();
		if (v instanceof TextView) {
			TextView tv = (TextView) v;
			CharSequence cs = tv.getText();
			if (cs != null && cs.length() > 0 && tv.getWidth() > 0) {
				String text = cs.toString();
				if (text.trim().length() > 0) {
					StringBuilder sb = new StringBuilder();
					sb.append(idName(v)).append(' ').append(v.getClass().getSimpleName())
							  .append(" text=\"").append(visible(text)).append('"')
							  .append(" xy=").append(x).append(',').append(y)
							  .append(" wh=").append(v.getWidth()).append('x').append(v.getHeight())
							  .append(" padLRTB=").append(v.getPaddingLeft()).append(',')
							  .append(v.getPaddingRight()).append(',')
							  .append(v.getPaddingTop()).append(',')
							  .append(v.getPaddingBottom())
							  .append(" gravity=").append(Integer.toHexString(tv.getGravity()))
							  .append(" textSize=").append(fmt(tv.getTextSize()))
							  .append(" measure=").append(fmt(tv.getPaint().measureText(text)));
					Drawable bg = tv.getBackground();
					if (bg != null) {
						android.graphics.Rect bgPad = new android.graphics.Rect();
						boolean hasPad = bg.getPadding(bgPad);
						sb.append(" bg=").append(bg.getClass().getSimpleName())
								  .append(" bgBounds=").append(bg.getBounds().toShortString())
								  .append(" bgPad=").append(hasPad ? bgPad.toShortString() : "none");
					}
					if (v.getTranslationX() != 0f || v.getTranslationY() != 0f)
						sb.append(" translation=").append(fmt(v.getTranslationX())).append(',')
								  .append(fmt(v.getTranslationY()));
					Layout layout = tv.getLayout();
					if (layout != null && layout.getLineCount() > 0) {
						float drawnLeft = tv.getCompoundPaddingLeft() + layout.getLineLeft(0);
						float lineWidth = layout.getLineWidth(0);
						float expected = (v.getWidth() - lineWidth) / 2f;
						sb.append(" drawnLeft=").append(fmt(drawnLeft))
								  .append(" lineWidth=").append(fmt(lineWidth))
								  .append(" expectedLeft=").append(fmt(expected))
								  .append(" off=").append(fmt(drawnLeft - expected));
					}
					if (v instanceof SecondaryTextButton) {
						SecondaryTextButton b = (SecondaryTextButton) v;
						sb.append(" branch=").append(b.geometryBranch())
								  .append(" mTextX=").append(fmt(b.mTextX))
								  .append(" mTextSize=").append(fmt(b.mTextSize))
								  .append(" secText=\"").append(visible(
											b.mSecondaryText == null ? "" : b.mSecondaryText)).append('"');
					}
					Log.i(TAG_KEY, sb.toString());
				}
			}
		}
		if (v instanceof ViewGroup) {
			ViewGroup g = (ViewGroup) v;
			for (int i = 0; i < g.getChildCount(); i++)
				walkKeys(g.getChildAt(i), depth + 1, x, y);
		}
	}

	// ------------------------------------------------------------------
	// Thin views (divider candidates)
	// ------------------------------------------------------------------

	static void logThinCandidate(View v, ViewGroup parent) {
		if (v == null) return;
		int h = v.getHeight();
		if (h <= 0 || h > 4) return;
		Log.i(TAG_THIN, "thin h=" + h + " " + idName(v) + ' '
				  + v.getClass().getSimpleName()
				  + " bounds=" + v.getLeft() + ',' + v.getTop() + '-'
				  + v.getRight() + ',' + v.getBottom()
				  + " parent=" + (parent == null ? "?" : parent.getClass().getSimpleName())
				  + " bg=" + describeDrawable(v.getBackground())
				  + " vis=" + v.getVisibility());
	}

	private static String describeDrawable(Drawable d) {
		if (d == null) return "null";
		String s = d.getClass().getSimpleName();
		if (d instanceof ColorDrawable)
			s += "#" + Integer.toHexString(((ColorDrawable) d).getColor());
		return s;
	}

	// ------------------------------------------------------------------
	// Amber-line pixel probe
	// ------------------------------------------------------------------

	/**
	 * Render the dialog once after layout and report every amber-line band,
	 * with the deepest view whose bounds contain it.  This is what tells a
	 * platform divider from the fading edge or an overscroll glow: the band's
	 * owner is logged by class and id.
	 */
	static void probeDialog(final Dialog dialog) {
		if (dialog == null || dialog.getWindow() == null) return;
		final View decor = dialog.getWindow().getDecorView();
		Runnable run = () -> {
			try {
				probe(decor);
			} catch (Throwable t) {
				Log.i(TAG_PROBE, "probe failed: " + t);
			}
		};
		decor.post(run);
		decor.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> run.run());
		// The amber line only shows once a list can scroll, and scrolling
		// does not relayout the window, so probe on scroll changes too.
		installScrollProbes(decor, run);
	}

	private static void installScrollProbes(View v, Runnable run) {
		if (v instanceof android.widget.AbsListView
				  || v instanceof android.widget.ScrollView) {
			v.setOnScrollChangeListener((view, sx, sy, osx, osy) -> run.run());
		}
		if (v instanceof ViewGroup) {
			ViewGroup g = (ViewGroup) v;
			for (int i = 0; i < g.getChildCount(); i++)
				installScrollProbes(g.getChildAt(i), run);
		}
	}

	private static long sLastProbe = 0L;

	private static void probe(View decor) {
		int w = decor.getWidth();
		int h = decor.getHeight();
		if (w <= 0 || h <= 0) return;
		long now = SystemClock.uptimeMillis();
		if (now - sLastProbe < 250) return;
		sLastProbe = now;
		logScrollableSettings(decor, 0);
		logKeyGeometryNow(decor);
		// Cap the bitmap so a giant dialog cannot exhaust memory.
		int bw = Math.min(w, 1400);
		int bh = Math.min(h, 2800);
		Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
		Canvas canvas = new Canvas(bmp);
		canvas.scale(bw / (float) w, bh / (float) h);
		decor.draw(canvas);

		int[] minX = new int[bh];
		int[] maxX = new int[bh];
		for (int i = 0; i < bh; i++) { minX[i] = -1; maxX[i] = -1; }
		for (int y = 0; y < bh; y++) {
			for (int x = 0; x < bw; x++) {
				int p = bmp.getPixel(x, y);
				if (matchesTarget(p)) {
					if (minX[y] < 0) minX[y] = x;
					maxX[y] = x;
				}
			}
		}
		logEdgeColors(decor, bmp, bw, bh, w, h, 0, 0);
		bmp.recycle();

		int y = 0;
		int bands = 0;
		while (y < bh) {
			if (minX[y] < 0) { y++; continue; }
			int y0 = y;
			int x0 = Integer.MAX_VALUE, x1 = -1;
			while (y < bh && minX[y] >= 0) {
				x0 = Math.min(x0, minX[y]);
				x1 = Math.max(x1, maxX[y]);
				y++;
			}
			int y1 = y - 1;
			bands++;
			int cx = (x0 + x1) / 2;
			int cy = (y0 + y1) / 2;
			int px = Math.round(cx * w / (float) bw);
			int py = Math.round(cy * h / (float) bh);
			List<View> path = new ArrayList<>();
			hitTest(decor, px, py, 0, 0, path);
			StringBuilder owner = new StringBuilder();
			for (int i = path.size() - 1; i >= 0; i--) {
				View v = path.get(i);
				if (i < path.size() - 1) owner.append(" < ");
				owner.append(v.getClass().getSimpleName());
				String id = idName(v);
				if (!id.equals("-")) owner.append('#').append(id);
			}
			Log.i(TAG_PROBE, "band y=" + y0 + ".." + y1 + " (real " + py
					  + ") x=" + x0 + ".." + x1 + " (real " + px + ")"
					  + " owner=" + owner);
		}
		if (bands == 0) Log.i(TAG_PROBE, "no amber-line pixels in dialog "
				  + w + "x" + h);
	}

	private static boolean matchesTarget(int p) {
		int r = Color.red(p), g = Color.green(p), b = Color.blue(p);
		return Math.abs(r - TARGET_R) <= TARGET_TOL
				  && Math.abs(g - TARGET_G) <= TARGET_TOL
				  && Math.abs(b - TARGET_B) <= TARGET_TOL;
	}

	/**
	 * Log the dominant colours in the first and last rows of every scroll
	 * container.  This finds the amber line even when its shade differs from
	 * the one measured earlier: the plain dialog amber is #FFBB00, so any
	 * other dominant edge colour is the line (or a gradient of it).
	 */
	private static void logEdgeColors(View v, Bitmap bmp, int bw, int bh,
			  int w, int h, int offX, int offY) {
		if (v == null || v.getVisibility() != View.VISIBLE) return;
		int x0 = offX + v.getLeft();
		int y0 = offY + v.getTop();
		int x1 = x0 + v.getWidth();
		int y1 = y0 + v.getHeight();
		if ((v instanceof ListView || v instanceof ScrollView)
				  && v.getWidth() > 0 && v.getHeight() > 0) {
			logBand(v, bmp, bw, bh, w, h, x0, y0, x1, y1, true);
			logBand(v, bmp, bw, bh, w, h, x0, y0, x1, y1, false);
		}
		if (v instanceof ViewGroup) {
			ViewGroup g = (ViewGroup) v;
			for (int i = 0; i < g.getChildCount(); i++)
				logEdgeColors(g.getChildAt(i), bmp, bw, bh, w, h, x0, y0);
		}
	}

	private static void logBand(View owner, Bitmap bmp, int bw, int bh,
			  int w, int h, int x0, int y0, int x1, int y1, boolean top) {
		int bx0 = Math.max(0, Math.round(x0 * bw / (float) w));
		int bx1 = Math.min(bw - 1, Math.round(x1 * bw / (float) w));
		int by0 = Math.max(0, Math.round(y0 * bh / (float) h));
		int by1 = Math.min(bh - 1, Math.round(y1 * bh / (float) h));
		if (bx1 <= bx0 || by1 <= by0) return;
		// First/last four rows inside the container.
		int rowStart = top ? by0 : Math.max(by0, by1 - 3);
		int rowEnd = top ? Math.min(by1, by0 + 3) : by1;
		java.util.HashMap<Integer, Integer> counts = new java.util.HashMap<>();
		for (int y = rowStart; y <= rowEnd; y++) {
			for (int x = bx0; x <= bx1; x++) {
				int p = bmp.getPixel(x, y);
				Integer n = counts.get(p);
				counts.put(p, n == null ? 1 : n + 1);
			}
		}
		List<java.util.Map.Entry<Integer, Integer>> entries =
				  new ArrayList<>(counts.entrySet());
		entries.sort((a, b) -> b.getValue() - a.getValue());
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < Math.min(3, entries.size()); i++) {
			if (i > 0) sb.append(", ");
			sb.append(String.format(java.util.Locale.US, "#%06X x%d",
					  entries.get(i).getKey() & 0xFFFFFF, entries.get(i).getValue()));
		}
		Log.i(TAG_PROBE, "edge " + (top ? "top" : "bottom") + ' '
				  + owner.getClass().getSimpleName() + '#' + idName(owner)
				  + " y=" + (top ? by0 : by1) + " colours: " + sb);
	}

	/** Log every scroll container in the dialog and how it is configured. */
	private static void logScrollableSettings(View v, int depth) {
		if (v == null) return;
		if (v instanceof ListView) {
			ListView l = (ListView) v;
			Log.i(TAG_PROBE, "ListView " + idName(v) + " bounds=" + v.getLeft() + ','
					  + v.getTop() + '-' + v.getRight() + ',' + v.getBottom()
					  + " pad=" + v.getPaddingLeft() + ',' + v.getPaddingTop() + ','
					  + v.getPaddingRight() + ',' + v.getPaddingBottom()
					  + " divider=" + describeDrawable(l.getDivider())
					  + " divH=" + l.getDividerHeight()
					  + " fade=" + l.isVerticalFadingEdgeEnabled() + "/" + l.getVerticalFadingEdgeLength()
					  + " over=" + l.getOverScrollMode()
					  + " bg=" + describeDrawable(l.getBackground())
					  + " childCount=" + l.getChildCount()
					  + " first=" + l.getFirstVisiblePosition()
					  + " last=" + l.getLastVisiblePosition());
		} else if (v instanceof ScrollView) {
			Log.i(TAG_PROBE, "ScrollView " + idName(v) + " bounds=" + v.getLeft() + ','
					  + v.getTop() + '-' + v.getRight() + ',' + v.getBottom()
					  + " fade=" + v.isVerticalFadingEdgeEnabled() + "/" + v.getVerticalFadingEdgeLength()
					  + " over=" + v.getOverScrollMode()
					  + " bg=" + describeDrawable(v.getBackground()));
		}
		if (v instanceof ViewGroup) {
			ViewGroup g = (ViewGroup) v;
			for (int i = 0; i < g.getChildCount(); i++)
				logScrollableSettings(g.getChildAt(i), depth + 1);
		}
	}

	private static void hitTest(View v, int x, int y, int offX, int offY, List<View> out) {
		int vx = offX + v.getLeft();
		int vy = offY + v.getTop();
		if (x < vx || y < vy || x >= vx + v.getWidth() || y >= vy + v.getHeight()) return;
		out.add(v);
		if (v instanceof ViewGroup) {
			ViewGroup g = (ViewGroup) v;
			for (int i = 0; i < g.getChildCount(); i++)
				hitTest(g.getChildAt(i), x, y, vx, vy, out);
		}
	}

	// ------------------------------------------------------------------
	// Helpers
	// ------------------------------------------------------------------

	private static String idName(View v) {
		try {
			if (v.getId() == View.NO_ID) return "-";
			return v.getResources().getResourceEntryName(v.getId());
		} catch (Throwable t) {
			return "0x" + Integer.toHexString(v.getId());
		}
	}

	private static String visible(String s) {
		if (s == null) return "";
		StringBuilder out = new StringBuilder(s.length());
		for (int i = 0; i < s.length(); i++) {
			char ch = s.charAt(i);
			if (ch == '\n') out.append("\\n");
			else if (ch < 0x20) out.append('?');
			else out.append(ch);
		}
		return out.toString();
	}

	private static String fmt(float f) {
		return String.format(java.util.Locale.US, "%.1f", f);
	}
}
