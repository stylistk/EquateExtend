package com.stylistk.equateextend.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.util.AttributeSet;

import androidx.core.content.ContextCompat;

import com.stylistk.equateextend.R;

public class ConvertButton extends SecondaryTextButton {

	private String mTopText;
	private String mBotText;
	private String mArrowText;

	private float mTopTextX;
	private float mBotTextX;

	private float mTopTextY;
	private float mBotTextY;

	private float mArrowTextX;
	private float mArrowTextY;

	private boolean mUnderline = true;

	// While currency rates load, the key draws a reload icon instead of its
	// label.  The icon is tinted with the same state colour as the text.
	private boolean mUpdating;
	private long mUpdateStart;

	//stable design text size, set from onSizeChanged so layoutText() always
	//measures against a known size instead of a paint size that may have been
	//left reduced by a previous layout pass
	private float mDesignTextSize = 0f;

	//actual text size used by the divided layout (after shrink-to-fit), so
	//onDraw uses exactly what layoutTextDivided measured at the current size
	private float mDividedTextSize = 0f;

	/**
	 * The "more units" key shows a row of bullets, which looks tiny at the
	 * regular key size, so it is drawn 45% larger.
	 */
	private float sizeFactor() {
		CharSequence cs = getText();
		return cs != null && cs.toString().trim().equals("\u2022\u2022\u2022") ? 1.45f : 1f;
	}

	private float designTextSize() {
		return (mDesignTextSize > 0 ? mDesignTextSize : getPaint().getTextSize())
				  * sizeFactor();
	}

	/** Show a reload icon in place of the unit label while rates load. */
	public void setUpdating(boolean updating) {
		if (mUpdating == updating) return;
		mUpdating = updating;
		if (updating) mUpdateStart = SystemClock.uptimeMillis();
		invalidate();
	}

	public boolean isUpdating() {
		return mUpdating;
	}

	public ConvertButton(Context context, AttributeSet attrs) {
		super(context, attrs);
		mArrowText = getResources().getString(R.string.convert_arrow);
		// The ellipsis on a unit key matches the operator keys' main text,
		// which is a different grey from the operator long-press symbols.
		mSecondaryTextColor =
				  androidx.core.content.ContextCompat.getColor(context, R.color.button_text_operator);
	}

	/**
	 * Force the button to be square (width == height) so unit keys render as
	 * perfect circles. Takes the smaller of the two measured dimensions so
	 * the button never expands its parent cell — this avoids measure/layout
	 * loops and vertical drift. Runs during the measure phase only, no
	 * setLayoutParams() calls, so it cannot trigger re-layouts.
	 */
	@Override
	protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
		// Measure at the final square size in the first place.  Forcing the
		// measured dimension after super.onMeasure() left the TextView's
		// internal Layout as wide as the whole cell, so a centred label was
		// laid out for a wider box than the key and drifted sideways on the
		// device whenever the cell was much wider than it was tall.
		int w = MeasureSpec.getSize(widthMeasureSpec);
		int h = MeasureSpec.getSize(heightMeasureSpec);
		int size = Math.min(w, h);
		if (size > 0) {
			super.onMeasure(
					  MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY),
					  MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY));
		} else {
			super.onMeasure(widthMeasureSpec, heightMeasureSpec);
		}
	}

	/**
	 * Scale text size relative to button size so the longest unit string fits
	 * inside the circle on any screen resolution. Runs only when the button's
	 * measured size actually changes (orientation change, category switch),
	 * and does not trigger re-layouts since onMeasure forces fixed dimensions.
	 */
	@Override
	protected void onSizeChanged(int w, int h, int oldw, int oldh) {
		super.onSizeChanged(w, h, oldw, oldh);
		if (w > 0 && h > 0 && (oldw != w || oldh != h)) {
			float textSize = Math.min(w, h) * 0.22f;
			mDesignTextSize = textSize;
			setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, textSize);
			layoutText();
		}
	}


	/**
	 * Helper method to size text
	 */
	protected void layoutText() {
		CharSequence cs = getText();
		String text = cs == null ? "" : cs.toString();
		if (text == null) text = "";

		//TODO crude, fix
		//historical currency (USD [1953]) is too long, put on two lines
		if (text.contains(" [")){
			text = text.replace(" [", "/[");
			setText(text);
			mUnderline = false;
			return;
		}

		if (text.contains("/")){
			layoutTextDivided();
			return;
		}

		boolean hasArrow = mArrowText != null && text.indexOf(mArrowText) >= 0;
		String unitText = hasArrow ? text.replace(mArrowText, "").trim() : text;

		float boxWidth = getWidth() - getPaddingLeft() - getPaddingRight();

		//guard against being called before the button has been laid out;
		//onLayout/onSizeChanged will re-center once it has real dimensions
		if (getWidth() <= 0 || getHeight() <= 0) return;

		Paint paint = getPaint();
		float baseSize = designTextSize();
		paint.setTextSize(baseSize);
		float unitWidth = paint.measureText(unitText);
		float arrowWidth = hasArrow ? paint.measureText(mArrowText) : 0f;
		float gap = getContext().getResources().getDisplayMetrics().density * 4f;
		float totalWidth = unitWidth + arrowWidth + gap;

		//Shrink to fit if the full composition (arrow + gap + unit text) is too wide
		if (totalWidth > boxWidth) {
			float scale = boxWidth / totalWidth;
			paint.setTextSize(baseSize * scale);
			unitWidth = paint.measureText(unitText);
			arrowWidth = hasArrow ? paint.measureText(mArrowText) : 0f;
		}

		//Center the entire composition (arrow + gap + unit text) in the button.
		//mTextX is the unit-text position (starts after arrow + gap); the arrow
		//is placed just before it.  Centering the composition instead of the unit
		//text alone keeps the glyphs at the same X whether the arrow is shown or
		//hidden, eliminating the horizontal drift.
		mTextX = (getWidth() - unitWidth + (hasArrow ? arrowWidth + gap : 0f)) / 2;
		mTextY = (getHeight() - paint.ascent() - paint.descent()) / 2;

		if (hasArrow){
			mArrowTextX = mTextX - arrowWidth - gap;
			mArrowTextY = mTextY;
		}

		if (mSecondaryPaint != null)
			mSecondaryPaint.setTextSize(mSecondaryTextSize);
	}



	private void layoutTextDivided() {
		Paint paint = getPaint();
		//Always start from the size for the button's current dimensions.
		//Reusing mTextSize kept a shrink from an earlier, smaller layout and
		//stopped the text growing again on a larger screen.
		float textSize = mDesignTextSize > 0 ? mDesignTextSize : getTextSize();
		paint.setTextSize(textSize);

		String text = getText() == null ? "" : getText().toString();

		float arrowWidth = 0;
		String dividedText = text;
		if (text.contains(mArrowText)){
			//get the larger half of the divided text
			dividedText = text.replace(mArrowText, "");

			arrowWidth = paint.measureText(mArrowText);
		}

		//get the larger half of the divided text
		String[] halves = dividedText.split("/");
		mTopText = halves[0];
		mBotText = halves[1];
		float topTextWidth = paint.measureText(mTopText);
		float botTextWidth = paint.measureText(mBotText);
		float maxWidth = Math.max(botTextWidth, topTextWidth);

		float boxWidth = getWidth() - getPaddingLeft() - getPaddingRight();
		if ((arrowWidth + maxWidth) > boxWidth){
			textSize = textSize * boxWidth / (arrowWidth + maxWidth);
			paint.setTextSize(textSize);
			//Re-measure after shrinking so the two halves stay centered.
			topTextWidth = paint.measureText(mTopText);
			botTextWidth = paint.measureText(mBotText);
			maxWidth = Math.max(botTextWidth, topTextWidth);
			if (text.contains(mArrowText))
				arrowWidth = paint.measureText(mArrowText);
		}
		mDividedTextSize = textSize;

		// Centre the whole composition (arrow plus the widest half), then
		// centre each half over itself inside that block.  Sharing one block
		// left-aligned the narrower half, which showed as a fraction drifting
		// left whenever the arrow was present.
		float compositionWidth = arrowWidth + maxWidth;
		float compositionStart = (getWidth() - compositionWidth) / 2;
		float blockStart = compositionStart + arrowWidth;
		mTopTextX = blockStart + (maxWidth - topTextWidth) / 2;
		mBotTextX = blockStart + (maxWidth - botTextWidth) / 2;

		mTopTextY = (getHeight()) / 2 - paint.descent();
		mBotTextY = (getHeight()) / 2 - paint.ascent() * 4 / 5;

		if (text.contains(mArrowText)){
			mArrowTextX = compositionStart;
			mArrowTextY = (getHeight() - paint.ascent() - paint.descent()) / 2;
		}


		if (mSecondaryPaint != null)
			mSecondaryPaint.setTextSize(mSecondaryTextSize);
	}


	/** Centre the reload glyph and tint it like the key's current text. */
	private void drawUpdatingIcon(Canvas canvas) {
		// Same drawable and intrinsic size as the pull-to-refresh icon, so the
		// key version stays visually quiet instead of filling the key.
		Drawable icon = ContextCompat.getDrawable(getContext(), android.R.drawable.ic_popup_sync);
		if (icon == null || getWidth() <= 0 || getHeight() <= 0) return;
		icon = icon.mutate();
		int size = Math.max(icon.getIntrinsicWidth(), icon.getIntrinsicHeight());
		if (size <= 0) size = ViewUtils.dpToPx(getContext(), 24);
		int cx = getWidth() / 2;
		int cy = getHeight() / 2;
		icon.setBounds(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2);
		androidx.core.graphics.drawable.DrawableCompat.setTint(icon, getCurrentTextColor());
		// One slow turn every three seconds while the update runs.
		float angle = (SystemClock.uptimeMillis() - mUpdateStart) % 3000L
				  * 360f / 3000f;
		int saved = canvas.save();
		canvas.rotate(angle, cx, cy);
		icon.draw(canvas);
		canvas.restoreToCount(saved);
		postInvalidateOnAnimation();
	}

	/**
	 * Overloaded method, will be called by onDraw in SecondaryTextButton
	 */
	@Override
	protected void drawMainText(Canvas canvas) {
		if (mUpdating) {
			drawUpdatingIcon(canvas);
			return;
		}
		CharSequence cs = getText();
		String text = cs == null ? "" : cs.toString();
		// Recompute before every draw.  The divided ("USD/[1953]") layout
		// keeps its own X/Y fields, and a recycled key could otherwise draw
		// with the previous label's offsets - which showed as a randomly
		// left-aligned label in landscape.
		layoutText();
		if (text.contains("/")){

			getPaint().setColor(getCurrentTextColor());
			getPaint().setTextSize(mDividedTextSize > 0 ? mDividedTextSize : getTextSize());

			if (mUnderline)
				getPaint().setUnderlineText(true);
			canvas.drawText(mTopText, 0, mTopText.length(), mTopTextX, mTopTextY, getPaint());

			getPaint().setUnderlineText(false);
			canvas.drawText(mBotText, 0, mBotText.length(), mBotTextX, mBotTextY, getPaint());

			if (text.contains(mArrowText)){
				canvas.drawText(mArrowText, 0, mArrowText.length(), mArrowTextX,
						  mArrowTextY, getPaint());
			}
		} else if (mArrowText != null && text.indexOf(mArrowText) >= 0 && getWidth() > 0){
			//arrow prefix (shown on unselected units while a conversion target
			//is set): compute positions fresh so toggling the arrow never shifts
			//the unit glyphs left or right
			Paint paint = getPaint();
			paint.setColor(getCurrentTextColor());
			paint.setTextSize(designTextSize());
			String unitText = text.substring(text.indexOf(mArrowText) + mArrowText.length());
			float unitWidth = paint.measureText(unitText);
			float arrowWidth = paint.measureText(mArrowText);
			float gap = getContext().getResources().getDisplayMetrics().density * 4f;
			float totalWidth = unitWidth + arrowWidth + gap;
			float compositionStart = (getWidth() - totalWidth) / 2;
			float arrowX = compositionStart;
			float textX = compositionStart + arrowWidth + gap;
			float textY = (getHeight() - paint.ascent() - paint.descent()) / 2;
			canvas.drawText(mArrowText, 0, mArrowText.length(), arrowX, textY, paint);
			canvas.drawText(unitText, 0, unitText.length(), textX, textY, paint);
		} else if (getWidth() > 0){
			//no arrow: center the unit text directly
			Paint paint = getPaint();
			paint.setColor(getCurrentTextColor());
			paint.setTextSize(designTextSize());
			float textWidth = paint.measureText(text);
			float textX = (getWidth() - textWidth) / 2;
			float textY = (getHeight() - paint.ascent() - paint.descent()) / 2;
			canvas.drawText(text, 0, text.length(), textX, textY, paint);
		} else
			super.drawMainText(canvas);

	}

}


