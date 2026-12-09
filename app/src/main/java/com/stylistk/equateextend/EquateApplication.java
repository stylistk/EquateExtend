package com.stylistk.equateextend;

import android.app.Application;

import com.stylistk.equateextend.view.ThemeHelper;

public class EquateApplication extends Application {
	@Override
	public void onCreate() {
		super.onCreate();
		// Apply the saved theme before any activity inflates its layout,
		// so the first frame already uses the right color set.
		ThemeHelper.applyNightMode(this);
	}
}
