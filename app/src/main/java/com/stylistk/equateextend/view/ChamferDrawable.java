package com.stylistk.equateextend.view;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;

/**
 * A rectangle with the bottom-right corner cut off at 45 degrees.
 *
 * The Edge visual style replaces every rounded pill and circle with this
 * shape.  A fixed chamfer can be given in pixels (dialogs and the drawer
 * header use 32dp); otherwise the cut scales with the drawable's smaller
 * side and is capped, so a keypad key gets a small cut and a dialog a large
 * one from the same code.
 *
 * The shape is convex, so it also reports a real {@link Outline}: elevation
 * shadows then follow the chamfer instead of being dropped (a custom
 * drawable with no outline casts no shadow).
 */
public class ChamferDrawable extends Drawable {

	private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path mPath = new Path();

	private int mColor;
	private int mFixedChamfer = -1;
	private int mMaxChamfer;
	private float mFraction = 0.28f;
	private int mAlpha = 255;

	public ChamferDrawable(int color) {
		mColor = color;
		mPaint.setColor(color);
	}

	/** @param chamferPx fixed cut in pixels, or -1 to scale with the bounds */
	public ChamferDrawable(int color, int chamferPx, int maxChamferPx) {
		mColor = color;
		mFixedChamfer = chamferPx;
		mMaxChamfer = maxChamferPx;
		mPaint.setColor(color);
	}

	public void setColor(int color) {
		mColor = color;
		mPaint.setColor(color);
		invalidateSelf();
	}

	public int getColor() {
		return mColor;
	}

	@Override
	protected void onBoundsChange(Rect bounds) {
		rebuildPath(bounds);
	}

	private void rebuildPath(Rect b) {
		float chamfer = mFixedChamfer >= 0
				  ? mFixedChamfer
				  : Math.min(mMaxChamfer > 0 ? mMaxChamfer : Integer.MAX_VALUE,
							 Math.min(b.width(), b.height()) * mFraction);
		chamfer = Math.max(0, Math.min(chamfer, Math.min(b.width(), b.height())));
		mPath.reset();
		mPath.moveTo(b.left, b.top);
		mPath.lineTo(b.right, b.top);
		mPath.lineTo(b.right, b.bottom - chamfer);
		mPath.lineTo(b.right - chamfer, b.bottom);
		mPath.lineTo(b.left, b.bottom);
		mPath.close();
	}

	@Override
	public void draw(Canvas canvas) {
		Rect b = getBounds();
		if (b.isEmpty()) return;
		if (mPath.isEmpty()) rebuildPath(b);
		canvas.drawPath(mPath, mPaint);
	}

	@Override
	public void getOutline(Outline outline) {
		Rect b = getBounds();
		if (b.isEmpty()) return;
		if (mPath.isEmpty()) rebuildPath(b);
		// setConvexPath is API 30+; older devices fall back to the bounding
		// rectangle, so the shadow is square there but still present.
		if (Build.VERSION.SDK_INT >= 30) {
			try {
				outline.setConvexPath(mPath);
			} catch (IllegalArgumentException notConvex) {
				outline.setRect(b);
			}
		} else {
			outline.setRect(b);
		}
		outline.setAlpha(getAlpha() / 255f);
	}

	@Override
	public void setAlpha(int alpha) {
		mAlpha = alpha;
		mPaint.setAlpha(alpha);
		invalidateSelf();
	}

	@Override
	public int getAlpha() {
		return mAlpha;
	}

	@Override
	public void setColorFilter(ColorFilter colorFilter) {
		mPaint.setColorFilter(colorFilter);
		invalidateSelf();
	}

	@Override
	public int getOpacity() {
		return PixelFormat.TRANSLUCENT;
	}
}
