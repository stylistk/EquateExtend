package com.stylistk.equateextend.view;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * A soft drop shadow drawn inside the dialog window, around the dialog's
 * background shape.
 *
 * The platform's window shadow ends on a finite blur radius, so on a light
 * background its last row is still a few percent grey and reads as a hard
 * line.  Drawing the shadow ourselves lets it fall off to zero, and keeps it
 * identical on every device and API level.  The window keeps a transparent
 * margin for it, and the content is inset by the same margin.
 */
public class DialogShadowDrawable extends Drawable {

	public static final int SHAPE_ROUNDED = 0;
	public static final int SHAPE_CHAMFER = 1;

	private final Paint mRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint mSpotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path mPath = new Path();
	private final RectF mRect = new RectF();

	private final int mPadLeft, mPadTop, mPadRight, mPadBottom;
	private final int mShape;
	private final int mRadius;

	/** Peak alpha of the ambient ring at the shape edge. */
	private static final int AMBIENT_ALPHA = 36;
	/** Extra alpha of the downward spot shadow at the bottom edge. */
	private static final int SPOT_ALPHA = 30;

	public DialogShadowDrawable(int padLeft, int padTop, int padRight, int padBottom,
	                            int shape, int radiusPx) {
		mPadLeft = padLeft;
		mPadTop = padTop;
		mPadRight = padRight;
		mPadBottom = padBottom;
		mShape = shape;
		mRadius = radiusPx;
		mRingPaint.setColor(Color.BLACK);
		mRingPaint.setStyle(Paint.Style.STROKE);
		mRingPaint.setStrokeWidth(2f);
	}

	@Override
	public void draw(Canvas canvas) {
		Rect b = getBounds();
		if (b.isEmpty()) return;
		final Rect shape = new Rect(b.left + mPadLeft, b.top + mPadTop,
				  b.right - mPadRight, b.bottom - mPadBottom);
		if (shape.isEmpty()) return;

		// Ambient: rings at growing distance, each with a Gaussian alpha, so
		// the outermost ring is already fully transparent.
		final int maxPad = Math.max(Math.max(mPadLeft, mPadRight),
				  Math.max(mPadTop, mPadBottom));
		final float sigma = maxPad / 2.2f;
		for (int d = 0; d <= maxPad; d += 2) {
			float a = AMBIENT_ALPHA * (float) Math.exp(-(d * d) / (sigma * sigma));
			int alpha = Math.round(a);
			if (alpha <= 0) continue;
			mRingPaint.setAlpha(alpha);
			buildPath(shape, d);
			canvas.drawPath(mPath, mRingPaint);
		}

		// Spot: the downward shadow is stronger than the ambient one, fading
		// from the bottom edge to nothing at the window edge.
		if (mPadBottom > 0) {
			mSpotPaint.setShader(new LinearGradient(0, shape.bottom, 0, b.bottom,
					  (SPOT_ALPHA << 24) | 0x000000, 0x00000000, Shader.TileMode.CLAMP));
			canvas.drawRect(shape.left, shape.bottom, shape.right, b.bottom, mSpotPaint);
			mSpotPaint.setShader(null);
		}
	}

	private void buildPath(Rect shape, int expand) {
		mRect.set(shape.left - expand, shape.top - expand,
				  shape.right + expand, shape.bottom + expand);
		mPath.reset();
		if (mShape == SHAPE_CHAMFER) {
			// Offsetting a 45 degree cut keeps its legs about the same
			// length, so the chamfer only grows a little with distance.
			float ch = Math.min(mRadius + expand, Math.min(mRect.width(), mRect.height()) / 2f);
			mPath.moveTo(mRect.left, mRect.top);
			mPath.lineTo(mRect.right, mRect.top);
			mPath.lineTo(mRect.right, mRect.bottom - ch);
			mPath.lineTo(mRect.right - ch, mRect.bottom);
			mPath.lineTo(mRect.left, mRect.bottom);
			mPath.close();
		} else {
			float r = mRadius + expand;
			mPath.addRoundRect(mRect, r, r, Path.Direction.CW);
		}
	}

	@Override
	public void setAlpha(int alpha) {
		// Scale both layers with the drawable alpha.
		int ambient = AMBIENT_ALPHA * alpha / 255;
		int spot = SPOT_ALPHA * alpha / 255;
		mRingPaint.setAlpha(ambient);
		mSpotPaint.setAlpha(spot);
		invalidateSelf();
	}

	@Override
	public int getAlpha() {
		return mRingPaint.getAlpha();
	}

	@Override
	public void setColorFilter(ColorFilter colorFilter) {
		mRingPaint.setColorFilter(colorFilter);
		mSpotPaint.setColorFilter(colorFilter);
		invalidateSelf();
	}

	@Override
	public int getOpacity() {
		return PixelFormat.TRANSLUCENT;
	}
}
