package com.stylistk.equateextend.view;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/**
 * A rectangle with the bottom-right corner cut off at 45 degrees.
 *
 * The Edge visual style replaces every rounded pill and circle with this
 * shape.  A fixed chamfer can be given in pixels (dialogs and the drawer
 * header use 32dp); otherwise the cut scales with the drawable's smaller
 * side and is capped, so a keypad key gets a small cut and a dialog a large
 * one from the same code.
 */
public class ChamferDrawable extends Drawable {

	private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path mPath = new Path();

	private int mColor;
	private int mFixedChamfer = -1;
	private int mMaxChamfer;
	private float mFraction = 0.28f;
	private int mAlpha = 255;
	/** Soft edge drawn around the shape, in pixels (0 = no shadow). */
	private int mShadowPx = 0;
	private int mShadowColor = 0x66000000;
	private final Paint mShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path mShadowPath = new Path();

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
		mShadowPaint.setColor(color);
		invalidateSelf();
	}

	/**
	 * Draw a soft shadow around the shape, inside its bounds.  The shadow needs
	 * a software layer on the view, so the caller turns that on.
	 */
	public void setShadow(int shadowPx, int color) {
		mShadowPx = shadowPx;
		mShadowColor = color;
		mShadowPaint.setColor(mColor);
		mShadowPaint.setShadowLayer(shadowPx, 0, shadowPx / 2f, color);
		mPath.reset();
		if (!getBounds().isEmpty()) rebuildPath(getBounds());
		invalidateSelf();
	}

	public int getColor() {
		return mColor;
	}

	@Override
	protected void onBoundsChange(Rect bounds) {
		rebuildPath(bounds);
	}

	private void rebuildPath(Rect bounds) {
		// Leave room for the shadow inside the drawable bounds.
		Rect b = mShadowPx > 0
				  ? new Rect(bounds.left + mShadowPx, bounds.top + mShadowPx,
							 bounds.right - mShadowPx, bounds.bottom - mShadowPx)
				  : bounds;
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
		int save = canvas.save();
		canvas.clipRect(b);
		canvas.drawPath(mPath, mShadowPx > 0 ? mShadowPaint : mPaint);
		canvas.restoreToCount(save);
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
