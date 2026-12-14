package com.stylistk.equateextend.view;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import androidx.core.content.ContextCompat;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import com.stylistk.equateextend.R;

public class AnimatedHoldButton extends SecondaryTextButton {
	private final int CLICK_HOLD_TIME;

	protected float mSecAdditionalXOffset = getContext().getResources().
			  getDimensionPixelSize(R.dimen.button_secondary_text_additional_offset_x);
	protected float mSecAdditionalYOffset = getContext().getResources().
			  getDimensionPixelSize(R.dimen.button_secondary_text_additional_offset_y);


	private OnClickListener mClickListen = null;
	private OnLongClickListener mLongClickListen = null;
	private OnExtraLongClickListener mExtraLongClickListener = null;
	private Handler mColorHoldHandler;
	private boolean mLongClickPerformed = false;
	private boolean mWaitingForExtraLongClick = false;
	private Drawable mNormalDrawable;
	private int mPressedColor;
	private final boolean mEdge;
	private Drawable mEdgeNormalBg;
	private int mEdgeNormalText;

	//used to count up holding time
	private int mHoldInc;

	private String mPrimaryText;


	public AnimatedHoldButton(Context context, AttributeSet attrs) {
		super(context, attrs);

		CLICK_HOLD_TIME = ViewUtils.getLongClickTimeout(context);

		mPrimaryText = "";

		mNormalDrawable = getBackground();
		mEdge = StyleHelper.isEdge(context);

		TypedArray ta = context.obtainStyledAttributes(attrs, R.styleable.AnimatedHoldButton, 0, 0);
		try {
			mPrimaryText = ta.getString(R.styleable.AnimatedHoldButton_primary_text);
			mPressedColor = ta.getColor(R.styleable.AnimatedHoldButton_pressed_color,
					  ContextCompat.getColor(context, R.color.op_button_pressed));
		} finally {
			ta.recycle();
		}

		//this is needed for so paint knows what to measure in layoutText
		setText(mPrimaryText);
	}

	@Override
	protected void findSecondaryTextCoordinates() {
		mSecXCord = mButtonWidth - mSecTextWidth - mSecAdditionalXOffset;
		mSecYCord = 0 + mSecTextHeight + mSecAdditionalYOffset;
	}

	/**
	 * Setup custom clicking and long clicking handlers
	 * Click will be performed if button is pressed down and released
	 * before the long click timeout.  As the long click timeout is
	 * expiring, button's color will change and finally flash at the timeout
	 * event, at which point the long click function will be called.
	 */
	@SuppressWarnings("deprecation") //for setBackgroundDrawable
	public boolean onTouchEvent(MotionEvent event) {
		switch (event.getAction()) {
			case MotionEvent.ACTION_DOWN:
				mHoldInc = 0;
				if (mEdge) {
					mEdgeNormalBg = getBackground();
					mEdgeNormalText = getCurrentTextColor();
				}

				if (mColorHoldHandler != null) return true;
				mColorHoldHandler = new Handler();
				mColorHoldHandler.postDelayed(mColorRunnable, 10);
				break;
			case MotionEvent.ACTION_UP:
				if (mColorHoldHandler == null) return true;
				if (!mLongClickPerformed)
					clickButton();

				mLongClickPerformed = false;
				mWaitingForExtraLongClick = false;

				if (mEdge) {
					if (getId() == R.id.equals_button && mEdgeNormalBg != null)
						setBackground(mEdgeNormalBg);
					else
						setTextColor(mEdgeNormalText);
				} else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN)
					setBackground(mNormalDrawable);
				else setBackgroundDrawable(mNormalDrawable);

				mColorHoldHandler.removeCallbacks(mColorRunnable);
				mColorHoldHandler = null;

				postInvalidate();
				break;
		}
		return true;
	}


	//set up the runnable for when button is held down
	Runnable mColorRunnable = new Runnable() {
		private static final int NUM_COLOR_CHANGES = 10;
		private Integer mGradStartCol, mGradEndCol, mAccentColor, mFinalColor;

		@Override
		public void run() {
			initializeColors();

			if (mWaitingForExtraLongClick){
				extraLongClickButton();
				return;
			}

			//after hold operation is performed and 100ms is up, set final color
			if (mLongClickPerformed){
				setBackgroundColorRounded(mFinalColor);

				//set up another delay to wait for a very long click
				mColorHoldHandler.postDelayed(this, 2000);
				mWaitingForExtraLongClick = true;
				return;
			}

			//color the button black for a second and perform long click operation
			if (mHoldInc == NUM_COLOR_CHANGES){
				longClickButton();
				mLongClickPerformed = true;
				setBackgroundColorRounded(mAccentColor);
				//only post again so it runs to catch the final bit of code
				mColorHoldHandler.postDelayed(this, 100);
				return;
			}

			mColorHoldHandler.postDelayed(this, CLICK_HOLD_TIME / NUM_COLOR_CHANGES);

			float deltaRed = (float) Color.red(mGradStartCol) + ((float) Color.red(mGradEndCol) - (float) Color.red(mGradStartCol)) * ((float) mHoldInc) / ((float) NUM_COLOR_CHANGES);
			float deltaGreen = (float) Color.green(mGradStartCol) + ((float) Color.green(mGradEndCol) - (float) Color.green(mGradStartCol)) * ((float) mHoldInc) / ((float) NUM_COLOR_CHANGES);
			float deltaBlue = (float) Color.blue(mGradStartCol) + ((float) Color.blue(mGradEndCol) - (float) Color.blue(mGradStartCol)) * ((float) mHoldInc) / ((float) NUM_COLOR_CHANGES);

			setBackgroundColorRounded(Color.argb(255, (int) deltaRed, (int) deltaGreen, (int) deltaBlue));
			mHoldInc++;
		}

		/**
		 * Helper method so colors only get initialed once
		 */
		private void initializeColors() {
			if (mGradStartCol == null){
				// The equals key flashes amber in every style: bright in the
				// light themes, the deeper amber in the dark ones.
				if (getId() == R.id.equals_button) {
					int equalsColor = ContextCompat.getColor(getContext(),
							  R.color.equal_button_highlight);
					mGradStartCol = equalsColor;
					mGradEndCol = equalsColor;
					mAccentColor = equalsColor;
					mFinalColor = equalsColor;
					return;
				}
				if (mEdge) {
					// Edge style: the press is an amber text highlight.
					int edgeColor = 0xFFFFBB00;
					mGradStartCol = edgeColor;
					mGradEndCol = edgeColor;
					mAccentColor = edgeColor;
					mFinalColor = edgeColor;
					return;
				}
				mGradStartCol = mPressedColor;
				mGradEndCol = ContextCompat.getColor(getContext(),
						  R.color.op_button_long_press_accent);
				mAccentColor = mPressedColor;
				mFinalColor = mPressedColor;
			}
		}
	};

	/**
	 * Calls listener's onClick, which gets setup by code controlling button
	 */
	private void clickButton() {
		if (mClickListen != null)
			mClickListen.onClick(this);
	}

	/**
	 * Calls listener's onLongClick, which gets setup by code controlling button
	 */
	private void longClickButton() {
		if (mLongClickListen != null)
			mLongClickListen.onLongClick(this);
	}

	private void extraLongClickButton() {
		if (mExtraLongClickListener != null)
			mExtraLongClickListener.onExtraLongClick(this);
	}

	public void setPrimaryText(CharSequence text) {
		super.setText(text);
		mPrimaryText = text.toString();
	}

	@Override
	protected String getPrimaryText() {
		if (mPrimaryText == null)
			return "";
		return mPrimaryText;
	}

	@Override
	public void setOnClickListener(OnClickListener l) {
		mClickListen = l;
	}

	@Override
	public void setOnLongClickListener(OnLongClickListener l) {
		mLongClickListen = l;
	}

	public void setOnExtraLongClickListener(OnExtraLongClickListener l) {
		mExtraLongClickListener = l;
	}

	public interface OnExtraLongClickListener {
		void onExtraLongClick(View var1);
	}

	/**
	 * Set the background to a solid color while keeping the rounded rectangle
	 * shape (corner radius from @dimen/button_radius).  setBackgroundColor()
	 * would replace the drawable with a squared ColorDrawable and lose the
	 * rounded corners on press.
	 */
	private void setBackgroundColorRounded(int color) {
		if (mEdge) {
			if (getId() == R.id.equals_button)
				setBackground(StyleHelper.chamfer(getContext(), color));
			else
				setTextColor(color);
			return;
		}
		GradientDrawable gd = new GradientDrawable();
		gd.setShape(GradientDrawable.RECTANGLE);
		gd.setCornerRadius(getResources()
				  .getDimensionPixelSize(R.dimen.button_radius));
		gd.setColor(color);
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN)
			setBackground(gd);
		else
			setBackgroundDrawable(gd);
	}
}




