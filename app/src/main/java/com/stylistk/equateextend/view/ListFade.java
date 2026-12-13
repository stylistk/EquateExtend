package com.stylistk.equateextend.view;

import android.content.Context;
import android.view.View;
import android.widget.AbsListView;
import android.widget.ListView;

/**
 * Fades the rows at the top and bottom of a scrolling list into the dialog
 * background.
 *
 * The platform fading edge paints a translucent band of the background colour
 * on top of the rows.  On the amber dialogs that band reads as a thin yellow
 * line, because the rows underneath are lighter than the amber.  Fading the
 * rows themselves (alpha per child) gives the same visual cue with no painted
 * line, whatever colour the rows are.
 */
final class ListFade implements AbsListView.OnScrollListener {

	private final ListView mList;
	private final int mFadePx;

	private ListFade(ListView list, int fadePx) {
		mList = list;
		mFadePx = fadePx;
	}

	static void install(ListView list) {
		list.setVerticalFadingEdgeEnabled(false);
		Context c = list.getContext();
		int fade = Math.round(20 * c.getResources().getDisplayMetrics().density);
		ListFade helper = sHelpers.get(list);
		if (helper == null) {
			helper = new ListFade(list, fade);
			sHelpers.put(list, helper);
			list.setOnScrollListener(helper);
		}
		list.post(helper::update);
	}

	/** Weak so a dismissed dialog's list can be collected. */
	private static final java.util.WeakHashMap<ListView, ListFade> sHelpers =
			  new java.util.WeakHashMap<>();

	@Override
	public void onScrollStateChanged(AbsListView view, int scrollState) {
	}

	@Override
	public void onScroll(AbsListView view, int firstVisibleItem,
			  int visibleItemCount, int totalItemCount) {
		update();
	}

	private void update() {
		int count = mList.getChildCount();
		if (count == 0) return;
		int padTop = mList.getPaddingTop();
		int padBottom = mList.getPaddingBottom();
		int height = mList.getHeight();
		if (height <= 0) return;

		View first = mList.getChildAt(0);
		View last = mList.getChildAt(count - 1);
		boolean moreAbove = mList.getFirstVisiblePosition() > 0
				  || first.getTop() < padTop;
		boolean moreBelow = mList.getLastVisiblePosition() < mList.getCount() - 1
				  || last.getBottom() > height - padBottom;

		for (int i = 0; i < count; i++) {
			View child = mList.getChildAt(i);
			float alpha = 1f;
			if (moreAbove && child.getTop() < padTop + mFadePx) {
				alpha = Math.min(alpha,
						  Math.max(0f, (child.getTop() - padTop) / (float) mFadePx));
			}
			if (moreBelow && child.getBottom() > height - padBottom - mFadePx) {
				alpha = Math.min(alpha,
						  Math.max(0f,
									 (height - padBottom - child.getBottom()) / (float) mFadePx));
			}
			child.setAlpha(alpha);
		}
	}
}
