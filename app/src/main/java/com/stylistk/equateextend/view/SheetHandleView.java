package com.stylistk.equateextend.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.stylistk.equateextend.R;

import java.util.Collections;

/**
 * The grip above the keypad sheet: a thin pill in Material style and a
 * narrower-topped trapezoid in Edge style.  It normally matches the unit key
 * background and flashes amber for a moment when tapped.
 */
public class SheetHandleView extends View {

	private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path mPath = new Path();

	private final int mBaseColor;
	private final int mAmber;

	private boolean mEdge;
	private boolean mAmberHeld;

	public SheetHandleView(Context context, AttributeSet attrs) {
		super(context, attrs);
		mBaseColor = ContextCompat.getColor(context, R.color.conv_button_normal);
		mAmber = ContextCompat.getColor(context, R.color.equal_button_text_normal);
	}

	public void setEdge(boolean edge) {
		if (mEdge == edge) return;
		mEdge = edge;
		invalidate();
	}

	/** Amber while the grip is held, in every theme. */
	public void setAmberHeld(boolean held) {
		if (mAmberHeld == held) return;
		mAmberHeld = held;
		invalidate();
	}

	@Override
	protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
		super.onLayout(changed, left, top, right, bottom);
		// At the bottom edge the system's swipe-up gesture would otherwise
		// take the drag before the app sees it.
		if (Build.VERSION.SDK_INT >= 29) {
			setSystemGestureExclusionRects(Collections.singletonList(
					  new Rect(0, 0, right - left, bottom - top)));
		}
	}

	@Override
	protected void onDraw(Canvas canvas) {
		super.onDraw(canvas);
		if (getWidth() <= 0 || getHeight() <= 0) return;

		mPaint.setColor(mAmberHeld ? mAmber : mBaseColor);
		// 50dp narrower than the original 125dp grip.
		float width = Math.min(getWidth(), StyleHelper.dp(getContext(), 75));
		float height = Math.min(getHeight(), StyleHelper.dp(getContext(), 4));
		float cx = getWidth() / 2f;
		float cy = getHeight() / 2f;
		float halfW = width / 2f;
		float halfH = height / 2f;

		mPath.reset();
		if (mEdge) {
			// Rectangle with both top corners cut at 45 degrees.
			float cut = Math.min(StyleHelper.dp(getContext(), 2), halfW);
			mPath.moveTo(cx - halfW + cut, cy - halfH);
			mPath.lineTo(cx + halfW - cut, cy - halfH);
			mPath.lineTo(cx + halfW, cy - halfH + cut);
			mPath.lineTo(cx + halfW, cy + halfH);
			mPath.lineTo(cx - halfW, cy + halfH);
			mPath.lineTo(cx - halfW, cy - halfH + cut);
			mPath.close();
		} else {
			float radius = height / 2f;
			mPath.addRoundRect(cx - width / 2f, cy - height / 2f,
					  cx + width / 2f, cy + height / 2f, radius, radius,
					  Path.Direction.CW);
		}
		canvas.drawPath(mPath, mPaint);
	}
}
