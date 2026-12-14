package com.stylistk.equateextend.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.stylistk.equateextend.R;

/**
 * The grip above the keypad sheet: a thin pill in Material style and a
 * narrower-topped trapezoid in Edge style.  It turns amber while the sheet is
 * closed so the grip stays visible against the history.
 */
public class SheetHandleView extends View {

	private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path mPath = new Path();

	private final int mGrey;
	private final int mAmber;

	private boolean mEdge;
	private boolean mCollapsed;

	public SheetHandleView(Context context, AttributeSet attrs) {
		super(context, attrs);
		mGrey = ContextCompat.getColor(context, R.color.button_secondary_text);
		mAmber = ContextCompat.getColor(context, R.color.equal_button_text_normal);
	}

	public void setEdge(boolean edge) {
		if (mEdge == edge) return;
		mEdge = edge;
		invalidate();
	}

	public void setCollapsed(boolean collapsed) {
		if (mCollapsed == collapsed) return;
		mCollapsed = collapsed;
		invalidate();
	}

	@Override
	protected void onDraw(Canvas canvas) {
		super.onDraw(canvas);
		if (getWidth() <= 0 || getHeight() <= 0) return;

		mPaint.setColor(mCollapsed ? mAmber : mGrey);
		float width = Math.min(getWidth(), StyleHelper.dp(getContext(), 125));
		float height = Math.min(getHeight(), StyleHelper.dp(getContext(), 4));
		float cx = getWidth() / 2f;
		float cy = getHeight() / 2f;

		mPath.reset();
		if (mEdge) {
			// Rhombus-like wedge: a narrow top edge spreading to the full
			// width at the bottom, matching the chamfered Edge shapes.
			float top = width * 0.4f;
			mPath.moveTo(cx - top / 2f, cy - height / 2f);
			mPath.lineTo(cx + top / 2f, cy - height / 2f);
			mPath.lineTo(cx + width / 2f, cy + height / 2f);
			mPath.lineTo(cx - width / 2f, cy + height / 2f);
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
