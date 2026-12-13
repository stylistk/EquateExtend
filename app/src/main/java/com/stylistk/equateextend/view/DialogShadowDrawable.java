package com.stylistk.equateextend.view;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * A soft drop shadow drawn inside the dialog window, around the dialog's
 * background shape.
 *
 * The platform's window shadow ends on a finite blur radius, so on a light
 * background its last row is still a few percent grey and reads as a hard
 * line.  Drawing the shadow ourselves lets it fall off to zero, and drawing it
 * as rings that follow the dialog's own outline (rounded or chamfered) keeps
 * it from looking like a plain rectangle pasted under the dialog.  The window
 * keeps a transparent margin for it, and the content is inset by the same
 * margin.
 */
public class DialogShadowDrawable extends Drawable {

	public static final int SHAPE_ROUNDED = 0;
	public static final int SHAPE_CHAMFER = 1;

	private final Paint mRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path mPath = new Path();
	private final RectF mRect = new RectF();

	private final int mPadLeft, mPadTop, mPadRight, mPadBottom;
	private final int mShape;
	private final int mRadius;

	/** Peak alpha of the halo at the shape edge. */
	private static final int EDGE_ALPHA = 16;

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

		final int maxPad = Math.max(Math.max(mPadLeft, mPadRight),
				  Math.max(mPadTop, mPadBottom));
		final float sigma = maxPad / 2.2f;
		for (int d = 0; d <= maxPad; d += 2) {
			int alpha = Math.round(EDGE_ALPHA * (float) Math.exp(-(d * d) / (sigma * sigma)));
			if (alpha <= 0) continue;
			mRingPaint.setAlpha(alpha);
			buildPath(shape, d);
			canvas.drawPath(mPath, mRingPaint);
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
		mRingPaint.setAlpha(EDGE_ALPHA * alpha / 255);
		invalidateSelf();
	}

	@Override
	public int getAlpha() {
		return mRingPaint.getAlpha();
	}

	@Override
	public void setColorFilter(ColorFilter colorFilter) {
		mRingPaint.setColorFilter(colorFilter);
		invalidateSelf();
	}

	@Override
	public int getOpacity() {
		return PixelFormat.TRANSLUCENT;
	}
}
