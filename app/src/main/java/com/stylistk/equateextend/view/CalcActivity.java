package com.stylistk.equateextend.view;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.preference.PreferenceManager;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.android.material.navigation.NavigationView;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentStatePagerAdapter;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.viewpager.widget.ViewPager;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import com.stylistk.equateextend.Calculator;
import com.stylistk.equateextend.CurrencyHelper;
import com.stylistk.equateextend.R;
import com.stylistk.equateextend.math.MathFunctions;
import com.stylistk.equateextend.math.TrigFunctions;
import com.stylistk.equateextend.view.ConvKeysFragment.OnConvertKeySelectedListener;
import com.stylistk.equateextend.view.UnitSelectorDialogBuilder;
import com.viewpagerindicator.TabPageIndicator;

import java.util.ArrayList;
import java.util.List;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CalcActivity extends AppCompatActivity
		  implements ResultListFragment.UnitSelectListener, OnConvertKeySelectedListener,
		  NavigationView.OnNavigationItemSelectedListener {
	// Fixes Resources$NotFoundException on API < 19 when using vector drawables
	static {	AppCompatDelegate.setCompatVectorFromResourcesEnabled(true); }
	private static final String PRIVATE_PREF = "equate_app";
	private static final String VERSION_KEY = "version_number";

	// Set while a theme choice reloads the activity, so the theme dialog is
	// shown again afterwards instead of appearing to close on the user.
	private static boolean sReopenThemeDialog = false;

	private static final int[] BUTTON_IDS = {
			  R.id.zero_button, R.id.one_button, R.id.two_button, R.id.three_button,
			  R.id.four_button, R.id.five_button, R.id.six_button, R.id.seven_button,
			  R.id.eight_button, R.id.nine_button,

			  R.id.plus_button,
			  R.id.minus_button,
			  R.id.multiply_button,
			  R.id.divide_button,
			  R.id.percent_button,

			  R.id.decimal_button,
			  R.id.equals_button,
			  //		R.id.ee_button,
			  //		R.id.power_button,

			  R.id.clear_button,

			  R.id.open_para_button,
			  R.id.close_para_button,

	};
	private Context mAppContext;  //used for toasts and the like
	private int mStatusBarInset;
	private int mHeaderBaseTop = -1;
	private int mHeaderBaseLeft = -1;

	private ResultListFragment mResultListFrag;   //scroll-able history
	private EditTextDisplay mDisplay;      //main display
	private ViewPager mUnitTypeViewPager;         //controls and displays UnitType
	private DynamicTextView mResultPreview;   //Result preview
	private UnitSelectorDialogBuilder mUnitSelectorDialog;

	// (Used for test) Idling Resource which will be null in production.


	private Button mEqualsButton; //used for changing color
	//main calculator object
	private Calculator mCalc;
	//Crude fix: used to tell the ConvKeyViewPager what unit to select after
	// scrolling to correct UnitType
	private int unitPosToSelectAfterScroll = -1;

	// Page order of the unit strip: unit type keys plus the math pages.
	// Unit type indices (used by Calculator) are positions in this list with
	// the math pages removed, so pageToUnitIndex/unitIndexToPage translate.
	private final ArrayList<String> mPageKeys = new ArrayList<>();

	// Drag-to-refresh for currency rates: drag down over the keypad
	private ImageView mRefreshIcon;
	private int mRefreshIconHeight = 0;
	// Drawer tools: built as rows so each can carry a drag handle.
	private static final String PREF_TOOL_ORDER = "drawer_tool_order";
	// Last page shown on the unit strip, so a math page survives an app switch.
	private static final String PREF_LAST_PAGE = "unit_last_page";
	// One-time hint that long-pressing = opens the drawer.
	private static final String PREF_EQUALS_TIP_SHOWN = "equals_long_press_tip_shown";
	private static final String TOOL_PRICE = "price";
	private static final String TOOL_BILL = "bill";
	private LinearLayout mToolsList;
	private final List<String> mToolOrder = new ArrayList<>();

	private View mKeypad;
	private float mDragStartY = -1f;
	private float mDragStartX = -1f;
	private boolean mIsDragging = false;
	private int mTouchSlop;
	private int mRefreshThreshold;
	private int mMaxPull;

	// Portrait history sheet: drag the grip to hide the unit strip and keypad.
	private static final String PREF_HISTORY_SHEET_COLLAPSED = "history_sheet_collapsed";
	private ViewGroup mBottomSheet;
	private ViewGroup mSheetContent;
	private ViewGroup mUnitContainer;
	private ViewGroup mMainTopGroup;
	private SheetHandleView mSheetHandle;
	private ValueAnimator mSheetAnimator;
	private boolean mSheetCollapsed;
	private boolean mSheetDragging;
	// Latched while the sheet moves if history starts at its newest entry:
	// mid-drag the newest entry can be clipped out of view, which would
	// otherwise lose the pin before the sheet settles.
	private boolean mSheetStickToBottom;
	private float mSheetDownY;
	private float mSheetStartFraction;
	private float mSheetFraction;
	private int mSheetHandleBaseHeight;
	private int mSheetHandleExtra;
	private int mSheetExpandedHeight;
	private int mSheetCollapsedHeight;
	// Sizes of the two stacked parts, kept so hiding the unit strip can give
	// its space back instead of leaving a gap under the keypad.
	private int mSheetUnitHeight;
	private int mSheetKeypadHeight;
	private boolean mUnitViewHidden;
	// Rotation is handled without recreating (see the manifest), so a dialog
	// keeps its input.  When a dialog covers us, the layout switch waits for
	// it to close.
	private boolean mRecreateOnFocus;

	/**
	 * Draw the home currency into the Currencies icon, so the sidebar shows
	 * which currency the tools will start in.
	 */
	private void updateCurrencyMenuItem() {
		NavigationView settingsView = (NavigationView) findViewById(R.id.nav_settings_view);
		if (settingsView == null) return;
		MenuItem item = settingsView.getMenu().findItem(R.id.nav_currency_sources);
		if (item == null) return;
		item.setTitle(getString(R.string.rate_source_priority_title));
		item.setIcon(buildCurrencyIcon(CurrencyHelper.getHomeCode(this)));
	}

	/**
	 * A 24dp icon with the currency's symbol, or a small bold code when it has
	 * no glyph.  Drawn white so the navigation view's tint colours it with the
	 * rest of the menu icons.
	 */
	private Drawable buildCurrencyIcon(String code) {
		int size = ViewUtils.dpToPx(this, 24);
		Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
		Canvas canvas = new Canvas(bitmap);
		Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
		paint.setColor(Color.WHITE);
		paint.setTypeface(Typeface.DEFAULT_BOLD);
		paint.setTextAlign(Paint.Align.CENTER);

		String symbol = CurrencyHelper.symbolFor(code);
		String text = (symbol.equals(code) || symbol.length() > 2) ? code : symbol;
		float textSize;
		if (text.length() <= 1) textSize = size * 0.72f;
		else if (text.length() == 2) textSize = size * 0.56f;
		else textSize = size * 0.38f;
		paint.setTextSize(textSize);

		Paint.FontMetrics metrics = paint.getFontMetrics();
		float baseline = size / 2f - (metrics.ascent + metrics.descent) / 2f;
		canvas.drawText(text, size / 2f, baseline, paint);
		return new BitmapDrawable(getResources(), bitmap);
	}

	/**
	 * Sidebar colors: white with black text/icons in light theme, black with
	 * white ones in dark.  The nav header keeps its own amber styling.
	 */
	private void applyNavigationTheme(NavigationView nav) {
		boolean light = ThemeHelper.isLight(this);
		nav.setBackgroundColor(light ? Color.WHITE : Color.BLACK);
		ColorStateList itemColor = ColorStateList.valueOf(light ? Color.BLACK : Color.WHITE);
		nav.setItemTextColor(itemColor);
		nav.setItemIconTintList(itemColor);
		// Sun in light, moon in dark.  "Follow system" resolves to the
		// system's current mode through isLight().
		MenuItem themeItem = nav.getMenu().findItem(R.id.nav_theme);
		if (themeItem != null) {
			themeItem.setIcon(light ? R.drawable.ic_sun_white : R.drawable.ic_moon_white);
		}
	}

	/** Theme the tools header and the divider above the settings group. */
	private void applyDrawerChrome() {
		boolean light = ThemeHelper.isLight(this);
		TextView toolsHeader = (TextView) findViewById(R.id.nav_tools_header);
		if (toolsHeader != null) {
			toolsHeader.setTextSize(18);
			toolsHeader.setTextColor(0xFFFFBB00);
		}
		View divider = findViewById(R.id.nav_settings_divider);
		if (divider != null)
			divider.setBackgroundColor(light ? 0x1F000000 : 0x33FFFFFF);
	}

	private void buildToolRows() {
		if (mToolsList == null) return;
		mToolOrder.clear();
		mToolOrder.addAll(loadToolOrder());
		mToolsList.removeAllViews();
		for (String key : mToolOrder) mToolsList.addView(buildToolRow(key));
	}

	private List<String> loadToolOrder() {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
		String saved = prefs.getString(PREF_TOOL_ORDER, null);
		List<String> order = new ArrayList<>();
		if (saved != null) {
			for (String key : saved.split(",")) {
				if ((key.equals(TOOL_PRICE) || key.equals(TOOL_BILL))
						&& !order.contains(key)) order.add(key);
			}
		}
		for (String key : new String[]{TOOL_PRICE, TOOL_BILL})
			if (!order.contains(key)) order.add(key);
		return order;
	}

	private void saveToolOrder() {
		PreferenceManager.getDefaultSharedPreferences(this).edit()
				.putString(PREF_TOOL_ORDER, android.text.TextUtils.join(",", mToolOrder))
				.apply();
	}

	private String toolTitle(String key) {
		return key.equals(TOOL_PRICE)
				? getString(R.string.price_compare_title)
				: getString(R.string.bill_split_title);
	}

	private int toolIcon(String key) {
		return key.equals(TOOL_PRICE) ? R.drawable.ic_tag_white : R.drawable.ic_receipt_white;
	}

	private View buildToolRow(String key) {
		boolean light = ThemeHelper.isLight(this);
		LinearLayout row = new LinearLayout(this);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setMinimumHeight(ViewUtils.dpToPx(this, 48));
		row.setPadding(ViewUtils.dpToPx(this, 16), ViewUtils.dpToPx(this, 10),
				ViewUtils.dpToPx(this, 16), ViewUtils.dpToPx(this, 10));
		TypedValue ripple = new TypedValue();
		getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
		row.setBackgroundResource(ripple.resourceId);

		TextView handle = new TextView(this);
		handle.setText("\u283F");
		handle.setTextSize(20);
		handle.setTextColor(light ? 0xFF666666 : 0xFFAAAAAA);
		handle.setPadding(0, 0, ViewUtils.dpToPx(this, 6), 0);
		row.addView(handle);

		ImageView icon = new ImageView(this);
		icon.setImageResource(toolIcon(key));
		icon.setColorFilter(light ? Color.BLACK : Color.WHITE,
				android.graphics.PorterDuff.Mode.SRC_IN);
		row.addView(icon, new LinearLayout.LayoutParams(
				ViewUtils.dpToPx(this, 24), ViewUtils.dpToPx(this, 24)));

		TextView label = new TextView(this);
		label.setText(toolTitle(key));
		label.setTextSize(17);
		label.setTextColor(light ? Color.BLACK : Color.WHITE);
		label.setPadding(ViewUtils.dpToPx(this, 8), 0, 0, 0);
		row.addView(label);

		row.setOnClickListener(v -> {
			DrawerLayout drawer = (DrawerLayout) findViewById(R.id.drawer_layout);
			drawer.closeDrawer(GravityCompat.START);
			drawer.post(() -> {
				if (key.equals(TOOL_PRICE))
					new PricePerUnitDialogBuilder(mAppContext).show();
				else
					new BillSplitDialogBuilder(mAppContext).show();
			});
		});
		attachToolDrag(handle, row, key);
		return row;
	}

	/** Drag a tool row by its handle and keep the new order. */
	private void attachToolDrag(View handle, View row, String key) {
		handle.setOnTouchListener(new View.OnTouchListener() {
			private int dragIndex;
			private float downY;
			private List<Float> baseY;

			private void captureBaseY() {
				baseY = new ArrayList<>();
				for (int i = 0; i < mToolsList.getChildCount(); i++) {
					View child = mToolsList.getChildAt(i);
					int[] loc = new int[2];
					child.getLocationOnScreen(loc);
					baseY.add((float) loc[1] + child.getHeight() / 2f);
				}
			}

			@Override
			public boolean onTouch(View v, MotionEvent event) {
				switch (event.getActionMasked()) {
					case MotionEvent.ACTION_DOWN:
						// The drawer body is a ScrollView: without this it
						// steals a vertical move as a scroll before the handle
						// can drag a row.
						v.getParent().requestDisallowInterceptTouchEvent(true);
						dragIndex = mToolOrder.indexOf(key);
						downY = event.getRawY();
						captureBaseY();
						v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
						row.setScaleX(1.03f);
						row.setScaleY(1.03f);
						row.setElevation(ViewUtils.dpToPx(CalcActivity.this, 6));
						return true;
					case MotionEvent.ACTION_MOVE:
						row.setTranslationY(event.getRawY() - downY);
						return true;
					case MotionEvent.ACTION_UP:
					case MotionEvent.ACTION_CANCEL:
						v.getParent().requestDisallowInterceptTouchEvent(false);
						row.setTranslationY(0);
						row.setScaleX(1f);
						row.setScaleY(1f);
						row.setElevation(0);
						if (event.getActionMasked() == MotionEvent.ACTION_UP
								&& baseY != null && dragIndex >= 0) {
							int target = nearestToolRow(baseY, event.getRawY());
							if (target >= 0 && target != dragIndex) {
								String moved = mToolOrder.remove(dragIndex);
								mToolOrder.add(target, moved);
								saveToolOrder();
								buildToolRows();
							}
						}
						return true;
				}
				return false;
			}
		});
	}

	private int nearestToolRow(List<Float> centers, float y) {
		int best = -1;
		float bestDistance = Float.MAX_VALUE;
		for (int i = 0; i < centers.size(); i++) {
			float distance = Math.abs(y - centers.get(i));
			if (distance < bestDistance) {
				bestDistance = distance;
				best = i;
			}
		}
		return best;
	}

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		// Pick the light/dark resource set before anything is inflated.
		ThemeHelper.applyNightMode(this);
		super.onCreate(savedInstanceState);
		mAppContext = this;
		setContentView(R.layout.drawer_layout);
		ThemeHelper.applySystemBars(this);
		// The content runs edge to edge so the window background shows behind
		// the system bars; pad the content itself so controls stay clear of
		// them, and consume the insets so the drawer does not pad twice.
		View contentRoot = findViewById(android.R.id.content);
		if (contentRoot != null) {
			ViewCompat.setOnApplyWindowInsetsListener(contentRoot, (v, insets) -> {
				Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
				mStatusBarInset = bars.top;
				// The calculator keeps its controls clear of the bars.
				View drawer = findViewById(R.id.drawer_layout);
				if (drawer instanceof ViewGroup && ((ViewGroup) drawer).getChildCount() > 0) {
					View main = ((ViewGroup) drawer).getChildAt(0);
					main.setPadding(bars.left, bars.top, bars.right, bars.bottom);
				}
				// The sidebar itself runs under the status and navigation
				// bars: its background fills the whole window while the
				// header text and the bottom settings stay clear of them.
				View nav = findViewById(R.id.nav_container);
				if (nav != null) nav.setPadding(0, 0, 0, 0);
				View header = findViewById(R.id.nav_header);
				if (header != null) {
					if (mHeaderBaseTop < 0) {
						mHeaderBaseTop = header.getPaddingTop();
						mHeaderBaseLeft = header.getPaddingLeft();
					}
					header.setPadding(mHeaderBaseLeft + bars.left, mHeaderBaseTop + bars.top,
							  header.getPaddingRight(), header.getPaddingBottom());
				}
				// Inset the body's content, not its background, so the panel
				// colour continues under a side or bottom navigation bar.
				View navBody = findViewById(R.id.nav_body);
				if (navBody != null)
					navBody.setPadding(bars.left, 0, 0, bars.bottom);
				if (mRefreshIcon != null) {
					ViewGroup.LayoutParams lp = mRefreshIcon.getLayoutParams();
					if (lp instanceof FrameLayout.LayoutParams) {
						((FrameLayout.LayoutParams) lp).topMargin = bars.top;
						mRefreshIcon.setLayoutParams(lp);
					}
				}
				v.setPadding(0, 0, 0, 0);
				return WindowInsetsCompat.CONSUMED;
			});
		}

		// Refresh icon for drag-to-refresh on keypad.  At most 50dp wide and
		// kept just above the top edge so it slides in as the finger drags.
		mRefreshIcon = new ImageView(this);
		mRefreshIcon.setImageResource(android.R.drawable.ic_popup_sync);
		mRefreshIcon.setColorFilter(ThemeHelper.isLight(this) ? Color.BLACK : 0xFFFFBB00,
				  android.graphics.PorterDuff.Mode.SRC_IN);
		mRefreshIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
		mRefreshIcon.setClickable(false);
		mRefreshIcon.setFocusable(false);
		mRefreshIcon.setVisibility(View.GONE);
		FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
				ViewUtils.dpToPx(this, 50), ViewUtils.dpToPx(this, 50));
		iconParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
		iconParams.topMargin = mStatusBarInset;
		// Add it to the activity content, not the DrawerLayout: as a drawer
		// child it could win the drawer's touch test and swallow menu taps.
		((ViewGroup) findViewById(android.R.id.content)).addView(mRefreshIcon, iconParams);
		if (contentRoot != null)
			contentRoot.post(() -> ViewCompat.requestApplyInsets(contentRoot));

		mTouchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
		mRefreshThreshold = ViewUtils.dpToPx(this, 120);
		mMaxPull = ViewUtils.dpToPx(this, 160);

		// The keypad column: pull-to-refresh only starts inside it.
		View zeroButton = findViewById(R.id.zero_button);
		mKeypad = zeroButton != null ? (View) zeroButton.getParent().getParent() : null;
		setupHistorySheet();

		this.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);

		mToolsList = (LinearLayout) findViewById(R.id.nav_tools_list);
		buildToolRows();

		applyDrawerChrome();

		// Settings live in their own view pinned to the bottom of the drawer.
		NavigationView settingsView = (NavigationView) findViewById(R.id.nav_settings_view);
		settingsView.setNavigationItemSelectedListener(this);
		applyNavigationTheme(settingsView);
		// Keep the area behind the transparent system bars the same colour as
		// the themed window, so light mode never shows a black bar strip.
		DrawerLayout drawerRoot = findViewById(R.id.drawer_layout);
		if (drawerRoot != null) {
			setupDrawerBackNavigation(drawerRoot);
			drawerRoot.setBackgroundColor(ThemeHelper.isLight(this) ? Color.WHITE : Color.BLACK);
			// In light mode the main screen is veiled white instead of being
			// darkened, so the whole surface stays light behind the drawer.
			drawerRoot.setScrimColor(
					  ThemeHelper.isLight(this) ? 0x8CFFFFFF : 0x99000000);
		}

		//either get old calc or create a new one
		mCalc = Calculator.getCalculator(this);
		updateCurrencyMenuItem();

		//main result display
		mDisplay = (EditTextDisplay) findViewById(R.id.textDisplay);
		mResultPreview = (DynamicTextView) findViewById(R.id.resultPreview);
		mDisplay.setCalc(mCalc);
		mDisplay.disableSoftInputFromAppearing();


		//we don't want the text view to go to two lines ever. this fixes that
		mResultPreview.setHorizontallyScrolling(true);

		mResultPreview.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				numButtonPressed("=");
			}
		});

		mResultPreview.setOnLongClickListener(new View.OnLongClickListener() {
			@Override
			public boolean onLongClick(View v) {
				CharSequence copiedText = mResultPreview.getText();

				ClipboardManager clipboard = (ClipboardManager) mAppContext.getSystemService(Context.CLIPBOARD_SERVICE);
				clipboard.setPrimaryClip(ClipData.newPlainText(null, copiedText));

				ViewUtils.toast("Copied: \"" + copiedText + "\"", mAppContext);
				return true;
			}
		});

		//keyboard hiding wasn't working on Samsung device, brute force instead
		mDisplay.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				//ViewUtils.toast("onClick",mAppContext);
				InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
				imm.hideSoftInputFromWindow(mDisplay.getWindowToken(), 0);
			}
		});

		//clicking display will set solve=false, and will make the cursor visible
		mDisplay.setOnTouchListener(new View.OnTouchListener() {
			@Override
			public boolean onTouch(View view, MotionEvent event) {
				if (event.getAction() == MotionEvent.ACTION_DOWN){
					//once the user clicks on part of the expression, don't want # to delete it
					mCalc.setSolved(false);
					mDisplay.setCursorVisible(true);
					mDisplay.clearHighlighted();
				}
//				else if(event.getAction()==MotionEvent.ACTION_UP){
//					ViewUtils.toast("Action Up",mAppContext);
//					InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
//					imm.hideSoftInputFromWindow(mDisplay.getWindowToken(), 0);
//					return true;
//				}
				return false;
			}

		});

//		mDisplay.setOnCreateContextMenuListener(new View.OnCreateContextMenuListener() {
//			@Override
//			public void onCreateContextMenu(ContextMenu contextMenu, View view, ContextMenu.ContextMenuInfo contextMenuInfo) {
//				Log.d("DBG", "in on create context menu");
//			}
//		});

		//use fragment manager to make the result list
		FragmentManager fm = getSupportFragmentManager();
		mResultListFrag = (ResultListFragment) fm.findFragmentById(R.id.resultListFragmentContainer);

		if (mResultListFrag == null){
			mResultListFrag = new ResultListFragment();
			fm.beginTransaction().add(R.id.resultListFragmentContainer, mResultListFrag).commit();
		}


		for (int id : BUTTON_IDS) {
			final Button button = (Button) findViewById(id);

			//used for coloring the equals button
			if (id == R.id.equals_button) mEqualsButton = button;

			if (id == R.id.percent_button){
				((AnimatedHoldButton) button)
						  .setPrimaryText(mCalc.mPreferences.getPercentButMain());
				((AnimatedHoldButton) button)
						  .setSecondaryText(mCalc.mPreferences.getPercentButSec());
			}

//
//			button.setOnTouchListener(new View.OnTouchListener() {
//				@Override
//				public boolean onTouch(View view, MotionEvent motionEvent) {
//					if (motionEvent.getActionMasked() == MotionEvent.ACTION_DOWN){
//						mTimer = System.currentTimeMillis();
//						Log.d("buttonTimer", "Time pressed = " +
//								  String.valueOf(System.currentTimeMillis() - mTimer));
//					}
//					if (motionEvent.getActionMasked() == MotionEvent.ACTION_UP){
//						Log.d("buttonTimer", "Time pressed = " +
//								  String.valueOf(System.currentTimeMillis() - mTimer));
//					}
//					return false;
//				}
//			});

			button.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View view) {
					int buttonId = view.getId();
					String buttonValue = "";
					if (buttonId == R.id.plus_button) {
						buttonValue = "+";
					} else if (buttonId == R.id.minus_button) {
						buttonValue = "-";
					} else if (buttonId == R.id.multiply_button) {
						buttonValue = "*";
					} else if (buttonId == R.id.divide_button) {
						buttonValue = "/";
					} else if (buttonId == R.id.percent_button) {
						if (mCalc.mPreferences.getPercentButMain().equals("%"))
							buttonValue = "%";
						else
							buttonValue = "E";
					} else if (buttonId == R.id.decimal_button) {
						buttonValue = ".";
					} else if (buttonId == R.id.equals_button) {
						buttonValue = "=";
					} else if (buttonId == R.id.clear_button) {
						buttonValue = "c";
					} else if (buttonId == R.id.open_para_button) {
						buttonValue = "(";
					} else if (buttonId == R.id.close_para_button) {
						buttonValue = ")";
					} else if (buttonId == R.id.backspace_button) {
						buttonValue = "b";
					}
					//this for loop checks for numerical values
					for (int i = 0; i < 10; i++)
						if (buttonId == BUTTON_IDS[i])
							buttonValue = String.valueOf(i);
					//pass button to calc, change convert key colors (maybe) and update screen
					numButtonPressed(buttonValue);
				}
			});

			button.setOnLongClickListener(new View.OnLongClickListener() {
				@Override
				public boolean onLongClick(View view) {
					int buttonId = view.getId();
					String buttonValue = "";
					if (buttonId == R.id.multiply_button) {
						buttonValue = "^";
					} else if (buttonId == R.id.clear_button) {
						resetDialog();
					} else if (buttonId == R.id.equals_button) {
						DrawerLayout drawer =
									  (DrawerLayout) findViewById(R.id.drawer_layout);
						drawer.openDrawer(GravityCompat.START);
					} else if (buttonId == R.id.percent_button) {
						if (mCalc.mPreferences.getPercentButSec().equals("EE"))
							buttonValue = "E";
						else
							buttonValue = "%";
					} else if (buttonId == R.id.nine_button) {
						mCalc.refreshAllDynamicUnits(true);
					} else if (buttonId == R.id.minus_button) {
						buttonValue = "n";
					} else if (buttonId == R.id.divide_button) {
						buttonValue = "i";
					} else if (buttonId == R.id.eight_button) {
						setUnitViewVisibility(UnitVisibility.TOGGLE);
					} else if (buttonId == R.id.open_para_button) {
						buttonValue = "[";
					} else if (buttonId == R.id.close_para_button) {
						buttonValue = "]";
					} else {
						return false;
					}
					//pass button to calc, change convert key colors (maybe) and update screen
					if (!buttonValue.equals(""))
						numButtonPressed(buttonValue);
					return true;
				}
			});

			//extra long click for buttons with settings
			if (button instanceof AnimatedHoldButton){
				final AnimatedHoldButton ahb = (AnimatedHoldButton) button;
				ahb.setOnExtraLongClickListener(new AnimatedHoldButton.OnExtraLongClickListener() {
					@Override
					public void onExtraLongClick(View view) {
						int buttonId = view.getId();
						if (buttonId == R.id.percent_button){
							//TODO add code to pop up dialog to switch buttons
							//TODO dialog reads "Set primary button function:"
							//TODO options will be %, E, ^, 1/x, and +/-
							//simple swap
							String main = mCalc.mPreferences.getPercentButMain();
							String sec = mCalc.mPreferences.getPercentButSec();
							mCalc.mPreferences.setPercentButMain(sec);
							mCalc.mPreferences.setPercentButSec(main);
							ViewUtils.toastLong("Button changed to " + sec, mAppContext);
							ahb.setPrimaryText(sec);
							ahb.setSecondaryText(main);
							ahb.invalidate();
						}
					}
				});
			}
		}


		ImageButton backspaceButton = (ImageButton) findViewById(R.id.backspace_button);
		backspaceButton.setOnTouchListener(new View.OnTouchListener() {
			private final int BACKSPACE_REPEAT = ViewUtils.getLongClickTimeout(mAppContext);
			private Handler mColorHoldHandler;
			private View mView;
			private int mInc;
			private static final int NUM_COLOR_CHANGES = 10;
			private final int COLOR_CHANGE_PERIOD = BACKSPACE_REPEAT / NUM_COLOR_CHANGES;
			//set up the runnable for when backspace is held down
			Runnable mBackspaceColor = new Runnable() {
				private int mStartColor = ContextCompat.getColor(mAppContext, R.color.op_button_pressed);
				private int mEndColor = ContextCompat.getColor(mAppContext, R.color.backspace_button_held);

				@Override
				public void run() {
					// after color change is finished, repeat the backspace key every 100ms
					if (mInc == NUM_COLOR_CHANGES){
						numButtonPressed("b");
						mColorHoldHandler.postDelayed(this, 100);
						return;
					}
					mColorHoldHandler.postDelayed(this, COLOR_CHANGE_PERIOD);

					float deltaRed = (float) Color.red(mStartColor) + ((float) Color.red(mEndColor) - (float) Color.red(mStartColor)) * ((float) mInc * (float) mInc * (float) mInc) / ((float) NUM_COLOR_CHANGES * (float) NUM_COLOR_CHANGES * (float) NUM_COLOR_CHANGES);

					int deltaGreen = Color.green(mStartColor) + ((Color.green(mEndColor) - Color.green(mStartColor)) * mInc) / NUM_COLOR_CHANGES;
					int deltaBlue = Color.blue(mStartColor) + ((Color.blue(mEndColor) - Color.blue(mStartColor)) * mInc) / NUM_COLOR_CHANGES;

					setBackgroundRounded(mView, Color.argb(255, (int) deltaRed, deltaGreen, deltaBlue));
					mInc++;
				}
			};

			@Override
			public boolean onTouch(View view, MotionEvent event) {
				switch (event.getAction()) {
					case MotionEvent.ACTION_DOWN:
						numButtonPressed("b");

						mView = view;
						mInc = 0;

						if (mColorHoldHandler != null) return true;
						mColorHoldHandler = new Handler();
						mColorHoldHandler.postDelayed(mBackspaceColor, COLOR_CHANGE_PERIOD);

						break;
					case MotionEvent.ACTION_UP:
						if (mColorHoldHandler == null) return true;
						setBackgroundRounded(view, StyleHelper.isEdge(mAppContext)
								  ? 0xFF909090
								  : ContextCompat.getColor(mAppContext, R.color.op_button_normal));

						mColorHoldHandler.removeCallbacks(mBackspaceColor);
						mColorHoldHandler = null;
						break;
				}
				return false;
			}
		});

		StyleHelper.applyActivity(this);

		boolean showedWhatsNew = showWhatsNewDialog();
		if (!showedWhatsNew)
			showEqualsLongPressTip();

		// A theme choice reloaded the activity: bring the theme dialog back so
		// it looks like it never closed, with the new theme already applied.
		if (sReopenThemeDialog) {
			sReopenThemeDialog = false;
			findViewById(android.R.id.content).post(this::showThemeDialog);
		}
	}

	private void setupUnitTypePager() {
		buildPageKeys();
		// Read the last page before the pager is rebuilt: setAdapter can fire
		// onPageSelected(0) and overwrite it.
		final String lastPage = PreferenceManager.getDefaultSharedPreferences(this)
				  .getString(PREF_LAST_PAGE, null);
		//if we have no Unit Types selected from settings, don't show Units view
		if (mCalc.getUnitTypeSize() == 0){
			setUnitViewVisibility(UnitVisibility.HIDDEN);
			return;
		} else {
			setUnitViewVisibility(UnitVisibility.VISIBLE);
		}

		//use fragment manager to make the result list
		FragmentManager fm = getSupportFragmentManager();

		mUnitTypeViewPager = (ViewPager) findViewById(R.id.unit_pager);
		mUnitTypeViewPager.setAdapter(new FragmentStatePagerAdapter(fm) {
			@Override
			public int getCount() {
				return mPageKeys.size();
			}

			@Override
			public Fragment getItem(int pos) {
				if (isMathPage(pos)) return mathFragment(mPageKeys.get(pos));
				return ConvKeysFragment.newInstance(pageToUnitIndex(pos));
			}

			@Override
			public CharSequence getPageTitle(int pos) {
				if (isMathPage(pos)) return MathFunctions.getPageTitle(mPageKeys.get(pos));
				return mCalc.getUnitTypeName(pageToUnitIndex(pos));
			}
		});

		TabPageIndicator mUnitTypeTabIndicator = (TabPageIndicator) findViewById(R.id.unit_type_titles);
		mUnitTypeTabIndicator.setViewPager(mUnitTypeViewPager);
		mUnitTypeTabIndicator.setVisibility(View.VISIBLE);
		// Fade the tab strip at both ends when more unit types sit beyond the
		// edge (common in landscape).  The fading edge takes the view's solid
		// colour, so match the strip to the app background.
		mUnitTypeTabIndicator.setBackgroundColor(
				  ThemeHelper.isLight(this) ? Color.WHITE : Color.BLACK);
		mUnitTypeTabIndicator.setHorizontalFadingEdgeEnabled(true);
		mUnitTypeTabIndicator.setFadingEdgeLength(ViewUtils.dpToPx(this, 32));

		//need to tell calc when a new UnitType page is selected
		mUnitTypeTabIndicator.setOnPageChangeListener(new ViewPager.OnPageChangeListener() {
			//as the page is being scrolled to
			@Override
			public void onPageSelected(int pos) {
				if (pos >= 0 && pos < mPageKeys.size())
					PreferenceManager.getDefaultSharedPreferences(CalcActivity.this)
							  .edit().putString(PREF_LAST_PAGE, mPageKeys.get(pos)).apply();
				if (!isMathPage(pos)) {
					// clear unit selection from current Unit Type before switching
					mCalc.getCurrUnitType().clearUnitSelection();

					//update the calc with current UnitType selection
					mCalc.setCurrentUnitTypePos(pageToUnitIndex(pos));

					//if we just switched to a dynamic unit, attempt an update
					if (mCalc.getCurrUnitType().containsDynamicUnits())
						mCalc.refreshAllDynamicUnits(false);

					//clear selected unit from adjacent convert key fragment so you
					//a bit of it
					int currUnitTypePos = mUnitTypeViewPager.getCurrentItem();
					clearUnitSelection(currUnitTypePos - 1);
					clearUnitSelection(currUnitTypePos);
					clearUnitSelection(currUnitTypePos + 1);
					mCalc.getCurrUnitType().clearUnitSelection();

					//if this change in UnitType was result of unit-ed result selection,
					// select that unit
					if (unitPosToSelectAfterScroll != -1){
						ConvKeysFragment frag = getConvKeyFrag(mUnitTypeViewPager.getCurrentItem());
						if (frag != null)
							frag.selectUnitAtUnitArrayPos(unitPosToSelectAfterScroll);
						unitPosToSelectAfterScroll = -1;
					}
				} else {
					// math page: no unit type is current, just clear any selection
					mCalc.getCurrUnitType().clearUnitSelection();
				}

				//clear out the unit in expression if it's now cleared
				updateScreen(true);

				//move the cursor to the right end (helps usability a bit)
				mDisplay.setSelectionToEnd();
			}

			@Override
			public void onPageScrolled(int pos, float posOffset, int posOffsetPixels) {
			}

			@Override
			public void onPageScrollStateChanged(int state) {
			}
		});

		//set page back to the previously selected page.  A math page has no
		//UnitType index of its own, so prefer the saved page key.
		int restore = lastPage == null ? -1 : mPageKeys.indexOf(lastPage);
		if (restore < 0) restore = unitIndexToPage(mCalc.getUnitTypePos());
		mUnitTypeViewPager.setCurrentItem(restore);
		mUnitTypeTabIndicator.notifyDataSetChanged();
	}

	/**
	 * Called when any non convert key is pressed
	 *
	 * @param keyPressed ASCII representation of the key pressed ("1", "=" "*", etc)
	 */
	public void numButtonPressed(String keyPressed) {
		//pass button value to CalcActivity to pass to calc
		Calculator.CalculatorResultFlags flags = mCalc.parseKeyPressed(keyPressed);

		if (flags.createDiffUnitDialog){
			AlertDialog diffDialog = new AlertDialog.Builder(this, R.style.AppTheme_Dialog)
					  .setMessage(getText(R.string.click_another_unit))
					  .setPositiveButton(android.R.string.ok, null) //null cancels dialog
					  .create();
			diffDialog.show();
			// Apply the visual style and sizing like every other dialog, or
			// Edge keeps the rounded Material background.
			StyleHelper.applyDialog(diffDialog);
			ViewUtils.applyDialogSideMargin(diffDialog, this, 24);
		}

		//update the result list and do it with the normal scroll (not fast)
		updateScreen(flags.performedSolve);
	}

	/**
	 * Helper function to setup the dialog used to reset the calculator.
	 */
	private void resetDialog() {
		CharSequence[] options = {
				  getText(R.string.reset_clear_history),
				  getText(R.string.reset_factory)
		};
		CharSequence[] rows = new CharSequence[options.length];
		for (int i = 0; i < options.length; i++) rows[i] = "\u00BB " + options[i];

		AlertDialog.Builder builder = new AlertDialog.Builder(mAppContext, R.style.AppTheme_Dialog);
		builder.setCustomTitle(ViewUtils.createDialogHeader(mAppContext, getText(R.string.reset_title)));
		// Same row layout and spacing as the unit overflow dialog.
		android.widget.ArrayAdapter<CharSequence> adapter = new android.widget.ArrayAdapter<>(
				  mAppContext, R.layout.dialog_unit_list_item, R.id.unit_list_item_text, rows);
		builder.setAdapter(adapter, (dialog, which) -> {
			if (which == 0) {
				clearHistory();
			} else {
				AlertDialog confirm = new AlertDialog.Builder(mAppContext, R.style.AppTheme_Dialog)
						  .setMessage(getText(R.string.reset_factory_msg))
						  .setPositiveButton(android.R.string.yes, (d, w) -> resetCalculator())
						  .setNegativeButton(android.R.string.cancel, null)
						  .create();
				confirm.show();
				StyleHelper.applyDialog(confirm);
				ViewUtils.applyDialogSideMargin(confirm, mAppContext, 36);
			}
		});
		builder.setNegativeButton(android.R.string.cancel, null);
		AlertDialog dialog = builder.create();
		dialog.show();
		StyleHelper.applyDialog(dialog);
		if (dialog.getListView() != null) dialog.getListView().setDividerHeight(0);
		ViewUtils.applyDialogSideMargin(dialog, mAppContext, 36);
	}

	/**
	 * Clears the history,  updates the screen, and toasts the user
	 */
	public void clearHistory() {
		mCalc.clearResultList();

		updateScreen(true);

		ViewUtils.toastCentered("History cleared", mAppContext);
	}

	/**
	 * Perform a full reset of the calculator.  Clears expression, history,
	 * preferences, and resets the calculator to original state.
	 */
	public void resetCalculator() {
		mCalc.resetCalc();

		SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);
		SharedPreferences.Editor editor = preferences.edit();
		editor.clear();
		editor.apply();

		setupUnitTypePager();

		updateScreen(true);

		ViewUtils.toastCentered("Calculator reset", mAppContext);
	}

	/**
	 * 6dp of air above the first version line.  Both About and What's New
	 * start with the changelog, so this is a plain top padding on the message.
	 */
	private void addSpaceAboveFirstVersion(AlertDialog dialog) {
		if (dialog == null) return;
		TextView message = dialog.findViewById(android.R.id.message);
		if (message == null) return;
		message.setPadding(message.getPaddingLeft(),
				  message.getPaddingTop() + ViewUtils.dpToPx(this, 6),
				  message.getPaddingRight(), message.getPaddingBottom());
	}

	/** The changelog with its version lines bold and dark grey. */
	private CharSequence styleChangelog(String raw) {
		SpannableStringBuilder styled = new SpannableStringBuilder(raw);
		int start = 0;
		while (start < raw.length()) {
			int end = raw.indexOf('\n', start);
			if (end < 0) end = raw.length();
			String line = raw.substring(start, end).trim();
			if (line.matches("\\d+(\\.\\d+)+")) {
				styled.setSpan(new StyleSpan(Typeface.BOLD), start, end,
						  Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
				styled.setSpan(new ForegroundColorSpan(0xFF444444), start, end,
						  Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
				// One point larger than the body text (16sp -> 17sp).
				styled.setSpan(new android.text.style.RelativeSizeSpan(17f / 16f),
						  start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
			}
			start = end + 1;
		}
		return styled;
	}

	/**
	 * Helper function to create a show what's new dialog when user first opens
	 * this version of the app
	 */
	private boolean showWhatsNewDialog() {
		SharedPreferences sharedPref = getSharedPreferences(PRIVATE_PREF, Context.MODE_PRIVATE);
		int currentVersionNumber = 0;
		String currentVersionName = "";

		int savedVersionNumber = sharedPref.getInt(VERSION_KEY, 0);

		try {
			PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
			currentVersionNumber = pi.versionCode;
			currentVersionName = pi.versionName;
		} catch (Exception e) {}

		if (currentVersionNumber > savedVersionNumber) {
			AlertDialog.Builder builder = new AlertDialog.Builder(this, R.style.AppTheme_Dialog);

			TextView whatsNewTitle = ViewUtils.createDialogHeader(this,
					getString(R.string.whats_new_title));
			builder.setCustomTitle(whatsNewTitle);

			SpannableStringBuilder whatsNewMsg =
					  (SpannableStringBuilder) styleChangelog(getString(R.string.version_description));
			builder.setMessage(whatsNewMsg)
					  .setPositiveButton("OK", new DialogInterface.OnClickListener() {
						  @Override
						  public void onClick(DialogInterface dialog, int which) {
							  dialog.dismiss();
						  }
					  });

			AlertDialog whatsNewDialog = builder.create();
			// The equals-key hint waits until the changelog is out of the way.
			whatsNewDialog.setOnDismissListener(d -> showEqualsLongPressTip());
			whatsNewDialog.show();
			StyleHelper.applyDialog(whatsNewDialog);
			ViewUtils.applyDialogSideMargin(whatsNewDialog, this, 36);
			addSpaceAboveFirstVersion(whatsNewDialog);

			SharedPreferences.Editor editor = sharedPref.edit();

			editor.putInt(VERSION_KEY, currentVersionNumber);
			editor.apply();
			return true;
		}
		return false;
	}

	/**
	 * One-time hint that a long press on = opens the drawer. Shown on the first
	 * launch after installing this build, then never again.
	 */
	private void showEqualsLongPressTip() {
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
		if (prefs.getBoolean(PREF_EQUALS_TIP_SHOWN, false)) return;

		prefs.edit().putBoolean(PREF_EQUALS_TIP_SHOWN, true).apply();

		View root = findViewById(android.R.id.content);
		root.postDelayed(() -> {
			if (!isFinishing())
				ViewUtils.toastLong(getString(R.string.equals_long_press_tip), this);
		}, 500);
	}


	/**
	 * Selects the a unit (used by result list)
	 *
	 * @see ResultListFragment.UnitSelectListener
	 */
	public void selectUnitAtUnitArrayPos(int unitPos, String unitTypeKey) {
		int visibleUnitTypeIndex = mCalc.getUnitTypeIndex(unitTypeKey);

		// if Unit Type is not displayed, update prefs to set it as displayed
		if (visibleUnitTypeIndex == -1){
			//load in Unit Type arrangement prefs
			SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(this);
			Set<String> storedSet = sharedPref.getStringSet(
					  PrefKeys.UNIT_TYPE_PREF_KEY, null);

			assert storedSet != null; // not sure why we'd have a null pref
			HashSet<String> selections = new HashSet<>(storedSet);
			selections.add(unitTypeKey);
			sharedPref.edit().putStringSet(
					  PrefKeys.UNIT_TYPE_PREF_KEY, selections).apply();

			// update the selections in the calculator
			mCalc.setSelectedUnitTypes(selections);
			visibleUnitTypeIndex = mCalc.getUnitTypeIndex(unitTypeKey);

			// update our unit pager to reflect updated prefs
			setupUnitTypePager();
		}
		//if not on right page, scroll there first
		if (unitIndexToPage(visibleUnitTypeIndex) != mUnitTypeViewPager.getCurrentItem()){
			unitPosToSelectAfterScroll = unitPos;
			mUnitTypeViewPager.setCurrentItem(unitIndexToPage(visibleUnitTypeIndex));
		} else {
			ConvKeysFragment frag = getConvKeyFrag(mUnitTypeViewPager.getCurrentItem());
			if (frag != null) frag.selectUnitAtUnitArrayPos(unitPos);
		}
	}

	private void setUnitViewVisibility(UnitVisibility uv) {
		final LinearLayout mUnitContain = (LinearLayout) findViewById(R.id.unit_container);

		if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT){
			boolean hide = uv == UnitVisibility.HIDDEN || mCalc.getUnitTypeSize() == 0 ||
					  (uv == UnitVisibility.TOGGLE && mUnitContain.getVisibility() == LinearLayout.VISIBLE);
			if (hide)
				mUnitContain.setVisibility(LinearLayout.GONE);
			else {
				mUnitContain.setVisibility(LinearLayout.VISIBLE);
				//update the screen to move result list up
				updateScreen(true, true);
			}
			// Keep the sheet sized to what is actually visible, so the keypad
			// does not float above an empty strip.
			mUnitViewHidden = hide;
			if (mBottomSheet != null && mSheetExpandedHeight > 0) {
				if (mSheetCollapsed) applyCollapsedSheet();
				else setSheetFraction(mSheetFraction);
			}
		}
	}

	/**
	 * Grabs newest data from Calculator, updates the main display, and gives an
	 * option to scroll down the result list
	 *
	 * @param updateResult  pass true to update result list
	 * @param instantScroll pass true to scroll instantly, otherwise use animation
	 */
	private void updateScreen(boolean updateResult, boolean instantScroll) {
		mDisplay.updateTextFromCalc(); //Update EditText view

		//will preview become visible during this screen update?
		boolean makePreviewVisible = !mCalc.isSolved()
				  && !mCalc.isPreviewEmpty() && !mCalc.isUnitSelected();

		//if preview just appeared, move the history list up so the last item
		//doesn't get hidden by the preview
		if (mResultPreview.getVisibility() != View.VISIBLE && makePreviewVisible){
			updateResult = true;
			instantScroll = true;
		}

		mResultPreview.setVisibility(makePreviewVisible ? View.VISIBLE : View.GONE);

		updatePreviewText(ContextCompat.getColor(mAppContext, R.color.preview_si_suffix_text_color));

		//if we hit equals, update result list
		if (updateResult)
			mResultListFrag.refresh(instantScroll);
	}

	/**
	 * Grabs newest data from Calculator, updates the main display
	 *
	 * @param updateResult whether or not to update result
	 */
	public void updateScreen(boolean updateResult) {
		//no instant scroll for previous expression
		updateScreen(updateResult, false);

		//see if colored convert button should be not colored (if backspace or
		//clear were pressed, or if expression solved)
		if (!mCalc.isUnitSelected() && mUnitTypeViewPager != null)
			clearUnitSelection(mUnitTypeViewPager.getCurrentItem());
	}

	private void updatePreviewText(int suffixColor) {
		mResultPreview.setText(mCalc.getPreviewText(suffixColor));
	}

	/**
	 * Changes equals button color according the the input boolean value.
	 * Equals button is colored normally when button is not selected. When
	 * a unit is selected, equals button looks like a regular op button
	 */
	public void setEqualButtonColor(boolean unHighlighted) {
		mEqualsButton.setSelected(unHighlighted);
	}

	/**
	 * Clear the unit selection for unit type fragment at position pos
	 *
	 * @param unitTypeFragPos the position of the desired unit type fragment
	 *                        from which to clear selected units
	 */
	private void clearUnitSelection(int unitTypeFragPos) {
		ConvKeysFragment currFragAtPos = getConvKeyFrag(unitTypeFragPos);
		if (currFragAtPos != null)
			currFragAtPos.clearButtonSelection();
	}

	/**
	 * Helper function to return the convert key fragment at position pos
	 *
	 * @param pos the position of the desired convert key fragment
	 * @return will return the fragment or null if it doesn't exist at that position
	 */
	/**
	 * Build mPageKeys from the saved page order: visible unit type keys plus
	 * the enabled math pages, keeping the user's order.
	 */
	private void buildPageKeys() {
		mPageKeys.clear();
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
		boolean fxEnabled = prefs.getBoolean(MathFunctions.PREF_FX_ENABLED, true);
		boolean trigEnabled = prefs.getBoolean(TrigFunctions.PREF_TRIG_ENABLED, true);

		List<String> visible = new ArrayList<>();
		for (int i = 0; i < mCalc.getUnitTypeSize(); i++)
			visible.add(mCalc.getUnitTypeList().getOrderedKey(i));

		String raw = prefs.getString(MathFunctions.PREF_PAGE_ORDER, null);
		if (raw != null) {
			for (String key : raw.split(",")) {
				if (MathFunctions.isMathPageKey(key)) {
					if (isMathPageEnabled(key, fxEnabled, trigEnabled)
							  && !mPageKeys.contains(key)) mPageKeys.add(key);
				} else if (visible.contains(key) && !mPageKeys.contains(key)) {
					mPageKeys.add(key);
				}
			}
		} else {
			// Fresh install: the math pages lead the strip, trig ahead of fx.
			if (trigEnabled) mPageKeys.add(TrigFunctions.TRIG_PAGE_KEY);
			if (fxEnabled) mPageKeys.add(MathFunctions.FX_PAGE_KEY);
		}
		for (String key : visible)
			if (!mPageKeys.contains(key)) mPageKeys.add(key);
		// Pages missing from an older saved order: trig slots in ahead of fx.
		if (trigEnabled && !mPageKeys.contains(TrigFunctions.TRIG_PAGE_KEY)) {
			int fx = mPageKeys.indexOf(MathFunctions.FX_PAGE_KEY);
			if (fx >= 0) mPageKeys.add(fx, TrigFunctions.TRIG_PAGE_KEY);
			else mPageKeys.add(TrigFunctions.TRIG_PAGE_KEY);
		}
		if (fxEnabled && !mPageKeys.contains(MathFunctions.FX_PAGE_KEY))
			mPageKeys.add(MathFunctions.FX_PAGE_KEY);
	}

	private boolean isMathPageEnabled(String key, boolean fxEnabled, boolean trigEnabled) {
		return TrigFunctions.TRIG_PAGE_KEY.equals(key) ? trigEnabled : fxEnabled;
	}

	private boolean isMathPage(int pos) {
		return pos >= 0 && pos < mPageKeys.size()
				  && MathFunctions.isMathPageKey(mPageKeys.get(pos));
	}

	private Fragment mathFragment(String key) {
		if (TrigFunctions.TRIG_PAGE_KEY.equals(key)) return TrigKeysFragment.newInstance();
		return FxKeysFragment.newInstance();
	}

	/** Unit type index (Calculator's numbering) for a page position. */
	private int pageToUnitIndex(int page) {
		int mathPages = 0;
		for (int i = 0; i < page && i < mPageKeys.size(); i++)
			if (MathFunctions.isMathPageKey(mPageKeys.get(i))) mathPages++;
		return page - mathPages;
	}

	/** Page position for a unit type index. */
	private int unitIndexToPage(int unitIndex) {
		int seen = 0;
		for (int i = 0; i < mPageKeys.size(); i++) {
			if (MathFunctions.isMathPageKey(mPageKeys.get(i))) continue;
			if (seen == unitIndex) return i;
			seen++;
		}
		return unitIndex;
	}

	private ConvKeysFragment getConvKeyFrag(int pos) {
		if (isMathPage(pos)) return null;
		FragmentStatePagerAdapter tempAdapter =
				  (FragmentStatePagerAdapter) mUnitTypeViewPager.getAdapter();
		//make sure we aren't trying to access an invalid page fragment
		if (pos < tempAdapter.getCount() && pos >= 0){
			return (ConvKeysFragment) tempAdapter.
					  instantiateItem(mUnitTypeViewPager, pos);
		} else return null;
	}

	/**
	 * Called when an item in the navigation menu drawer is selected
	 *
	 * @param item that is selected
	 */
	@Override
	public boolean onNavigationItemSelected(@NonNull MenuItem item) {
		// Handle navigation view item clicks here.
		final int id = item.getItemId();

		// Close the drawer first, then open the dialog or screen.  Showing a
		// dialog while the drawer is still open can leave it dismissed on some
		// devices, and starting an activity mid-animation is racy too.
		final DrawerLayout drawer = (DrawerLayout) findViewById(R.id.drawer_layout);
		drawer.closeDrawer(GravityCompat.START);

		drawer.post(new Runnable() {
			@Override
			public void run() {
				if (id == R.id.nav_unit_selector){
					UnitSelectorDialogBuilder selector = new UnitSelectorDialogBuilder(mAppContext);
					selector.setOnCategoryChanged(() -> {
						Set<String> visible = selector.getVisibleCategories();
						mCalc.setSelectedUnitTypes(visible);
						setupUnitTypePager();
					});
					selector.setOnUnitSelected((typeKey, unitPos) ->
							selectUnitAtUnitArrayPos(unitPos, typeKey));
					selector.buildDialog();
				} else if (id == R.id.nav_theme){
					showThemeDialog();
				} else if (id == R.id.nav_currency_sources){
					RateSourceDialogBuilder rateDialog = new RateSourceDialogBuilder(mAppContext);
					rateDialog.setOnHomeCurrencyChanged(() -> {
						updateCurrencyMenuItem();
						// Rebind visible timestamps without scrolling history to the bottom.
						if (mResultListFrag.getView() != null)
							mResultListFrag.getListView().invalidateViews();
					});
					rateDialog.show();
				} else if (id == R.id.nav_bill_split){
					new BillSplitDialogBuilder(mAppContext).show();
				} else if (id == R.id.nav_price_compare){
					new PricePerUnitDialogBuilder(mAppContext).show();
				} else if (id == R.id.nav_about){
					PackageInfo pInfo;
					String version = "unknown";
					try {
						pInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
						version = pInfo.versionName;
					} catch (PackageManager.NameNotFoundException e) {
						e.printStackTrace();
					}

					TextView aboutTitle = ViewUtils.createDialogHeader(mAppContext,
							getString(R.string.about_title));

					AlertDialog.Builder aboutBuilder = new AlertDialog.Builder(mAppContext, R.style.AppTheme_Dialog);
					aboutBuilder.setCustomTitle(aboutTitle);
					SpannableStringBuilder aboutMsg =
							  (SpannableStringBuilder) styleChangelog(
										getString(R.string.version_description));
					aboutMsg.append("\n\n---\n");
					String forked = getString(R.string.forked_from);
					int forkStart = aboutMsg.length();
					aboutMsg.append(forked);
					aboutMsg.setSpan(new StyleSpan(Typeface.BOLD), forkStart, aboutMsg.length(),
							  Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
					// 3sp bigger than before, matching the link below.
					aboutMsg.setSpan(new android.text.style.AbsoluteSizeSpan(15, true),
							  forkStart, aboutMsg.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
					// Put the link on its own line so it is never clipped, in a
					// dark grey that is readable on the amber background.
					String repoUrl = "https://github.com/stylistk/EquateExtend";
					int urlStart = aboutMsg.length() + 1;
					aboutMsg.append("\n").append(repoUrl);
					aboutMsg.setSpan(new android.text.style.URLSpan(repoUrl),
							urlStart, aboutMsg.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
					aboutMsg.setSpan(new ForegroundColorSpan(0xFF404040),
							urlStart, aboutMsg.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
					aboutMsg.setSpan(new android.text.style.AbsoluteSizeSpan(15, true),
							urlStart, aboutMsg.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
					aboutBuilder.setMessage(aboutMsg)
							  .setPositiveButton(android.R.string.yes, null);

					AlertDialog aboutDialog = aboutBuilder.create();
					aboutDialog.show();
					StyleHelper.applyDialog(aboutDialog);
					ViewUtils.applyDialogSideMargin(aboutDialog, mAppContext, 36);
					addSpaceAboveFirstVersion(aboutDialog);
					// The platform divider under the title reads as a pale
					// yellow line on the amber dialog; this dialog has enough
					// spacing without it.
					aboutDialog.getWindow().getDecorView().post(
							  () -> removeTitleDividerAndFade(aboutDialog, aboutTitle));
					TextView aboutMessage = aboutDialog.findViewById(android.R.id.message);
					if (aboutMessage != null) {
						aboutMessage.setMovementMethod(
								android.text.method.LinkMovementMethod.getInstance());
						aboutMessage.setLinkTextColor(0xFF404040);
					}
				}
			}
		});
		return true;
	}

	/** Drop the title divider and the fading edges from a dialog's chrome. */
	private static void removeTitleDividerAndFade(android.app.Dialog dialog,
			  TextView title) {
		if (dialog == null || dialog.getWindow() == null || title == null) return;
		// The header's parent is the row that also holds the divider.
		if (title.getParent() instanceof ViewGroup) {
			ViewGroup group = (ViewGroup) title.getParent();
			for (int i = 0; i < group.getChildCount(); i++) {
				View child = group.getChildAt(i);
				if (child != title && !(child instanceof TextView))
					child.setVisibility(View.GONE);
			}
		}
	}

	/**
	 * Theming chooser: the same amber dialog style as the unit overflow list,
	 * with radio buttons for the color theme (System / Light / Dark) and the
	 * visual style (Material / Edge).  Every choice applies at once, so the UI
	 * behind the dialog redraws live; OK simply closes it.
	 */
	private void showThemeDialog() {
		final Context ctx = mAppContext;
		final String currentTheme = ThemeHelper.getTheme(ctx);
		final String currentStyle = StyleHelper.getStyle(ctx);

		LinearLayout container = new LinearLayout(ctx);
		container.setOrientation(LinearLayout.VERTICAL);
		int side = ViewUtils.dpToPx(ctx, 24);
		container.setPadding(side, 0, side, ViewUtils.dpToPx(ctx, 8));
		int rowPad = ViewUtils.dpToPx(ctx, 6);
		int labelGap = ViewUtils.dpToPx(ctx, 8);

		TextView themeHeader = new TextView(ctx);
		themeHeader.setText(R.string.choose_theme_title);
		themeHeader.setTextColor(Color.BLACK);
		themeHeader.setTypeface(null, Typeface.BOLD);
		themeHeader.setTextSize(18);
		themeHeader.setPadding(0, ViewUtils.dpToPx(ctx, 14), 0, rowPad);
		container.addView(themeHeader);

		RadioGroup group = new RadioGroup(ctx);
		group.setOrientation(RadioGroup.VERTICAL);
		String[][] options = {
				  {ThemeHelper.SYSTEM, ctx.getString(R.string.theme_system)},
				  {ThemeHelper.LIGHT, ctx.getString(R.string.theme_light)},
				  {ThemeHelper.DARK, ctx.getString(R.string.theme_dark)}
		};
		int optionId = 0x1000;
		for (String[] option : options) {
			final String value = option[0];
			RadioButton radio = new RadioButton(ctx);
			// RadioGroup only keeps one button checked when each has a unique id.
			radio.setId(optionId++);
			radio.setText(option[1]);
			radio.setTextColor(Color.BLACK);
			radio.setTextSize(18);
			radio.setPadding(0, rowPad, 0, rowPad);
			// A little air between the radio dot and its label.
			radio.setCompoundDrawablePadding(labelGap);
			// Fill the row so the text beside the button is tappable too.
			radio.setLayoutParams(new RadioGroup.LayoutParams(
					  RadioGroup.LayoutParams.MATCH_PARENT,
					  RadioGroup.LayoutParams.WRAP_CONTENT));
			radio.setChecked(value.equals(currentTheme));
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
				radio.setButtonTintList(ColorStateList.valueOf(Color.BLACK));
			}
			radio.setOnClickListener(v ->
					  applyVisualChoice(value, StyleHelper.getStyle(ctx)));
			group.addView(radio);
		}
		container.addView(group);

		TextView styleHeader = new TextView(ctx);
		styleHeader.setText(R.string.choose_style_title);
		styleHeader.setTextColor(Color.BLACK);
		styleHeader.setTypeface(null, Typeface.BOLD);
		styleHeader.setTextSize(18);
		styleHeader.setPadding(0, ViewUtils.dpToPx(ctx, 14), 0, rowPad);
		container.addView(styleHeader);

		RadioGroup styleGroup = new RadioGroup(ctx);
		styleGroup.setOrientation(RadioGroup.VERTICAL);
		String[][] styles = {
				  {StyleHelper.MATERIAL, ctx.getString(R.string.style_material)},
				  {StyleHelper.EDGE, ctx.getString(R.string.style_edge)}
		};
		int styleId = 0x2000;
		for (String[] style : styles) {
			final String value = style[0];
			RadioButton radio = new RadioButton(ctx);
			radio.setId(styleId++);
			radio.setText(style[1]);
			radio.setTextColor(Color.BLACK);
			radio.setTextSize(18);
			radio.setPadding(0, rowPad, 0, rowPad);
			radio.setCompoundDrawablePadding(labelGap);
			radio.setLayoutParams(new RadioGroup.LayoutParams(
					  RadioGroup.LayoutParams.MATCH_PARENT,
					  RadioGroup.LayoutParams.WRAP_CONTENT));
			radio.setChecked(value.equals(currentStyle));
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
				radio.setButtonTintList(ColorStateList.valueOf(Color.BLACK));
			}
			radio.setOnClickListener(v ->
					  applyVisualChoice(ThemeHelper.getTheme(ctx), value));
			styleGroup.addView(radio);
		}
		container.addView(styleGroup);

		AlertDialog.Builder builder = new AlertDialog.Builder(ctx, R.style.AppTheme_Dialog);
		builder.setCustomTitle(ViewUtils.createDialogHeader(ctx,
				  ctx.getString(R.string.theming_title)));
		builder.setView(container);
		builder.setPositiveButton(android.R.string.ok, null);
		AlertDialog dialog = builder.create();
		dialog.show();
		ViewUtils.applyDialogSideMargin(dialog, ctx, 36);
		StyleHelper.applyDialog(dialog);
	}

	/**
	 * Store a theme/style choice and reload the UI so it shows immediately.
	 * The theming dialog reopens after the reload, so it looks like it never
	 * closed while the change previews behind it.
	 */
	private void applyVisualChoice(String theme, String style) {
		boolean themeChanged = !theme.equals(ThemeHelper.getTheme(this));
		boolean styleChanged = !style.equals(StyleHelper.getStyle(this));
		if (!themeChanged && !styleChanged) return;
		ThemeHelper.setTheme(this, theme);
		StyleHelper.setStyle(this, style);
		sReopenThemeDialog = true;
		// The night-mode switch recreates the activity itself; without a mode
		// change (Light vs Follow-system in the daytime) recreate by hand.
		if (!ThemeHelper.applyNightMode(this)) recreate();
	}

	/** Let the system handle Back normally whenever the drawer is closed. */
	private void setupDrawerBackNavigation(DrawerLayout drawer) {
		OnBackPressedCallback closeDrawer = new OnBackPressedCallback(false) {
			@Override public void handleOnBackPressed() {
				drawer.closeDrawer(GravityCompat.START);
			}
		};
		getOnBackPressedDispatcher().addCallback(this, closeDrawer);
		// Restoring an open drawer during the first layout skips onDrawerOpened.
		drawer.post(() -> closeDrawer.setEnabled(drawer.isDrawerOpen(GravityCompat.START)));
		drawer.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
			@Override public void onDrawerOpened(@NonNull View drawerView) {
				closeDrawer.setEnabled(true);
			}

			@Override public void onDrawerClosed(@NonNull View drawerView) {
				closeDrawer.setEnabled(false);
			}
		});
	}

	@Override
	public void onPause() {
		super.onPause();
		try {
			Calculator.getCalculator(this).saveState();
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	@Override
	public void onConfigurationChanged(@NonNull Configuration newConfig) {
		super.onConfigurationChanged(newConfig);
		// Don't recreate while a dialog is on top: that would throw away what
		// was typed into it.  With nothing in front, switch layouts at once.
		if (hasWindowFocus())
			recreate();
		else
			mRecreateOnFocus = true;
	}

	@Override
	public void onWindowFocusChanged(boolean hasFocus) {
		super.onWindowFocusChanged(hasFocus);
		// The dialog that was up during rotation has closed, so the new
		// orientation's layout can be applied now.
		if (hasFocus && mRecreateOnFocus) {
			mRecreateOnFocus = false;
			recreate();
		}
	}

	@Override
	public void onResume() {
		super.onResume();
		// Lets toasts raised from background rate updates find this activity.
		ViewUtils.setCurrentActivity(this);

		//maybe fixes that random crash?
		if (mCalc == null)
			return;

		//load in Unit Type arrangement prefs
		SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(this);
		Set<String> selections = sharedPref.getStringSet(
				  PrefKeys.UNIT_TYPE_PREF_KEY, null);

		// determine if user changed the configuration of the Unit Types
		mCalc.setSelectedUnitTypes(selections);

		setupUnitTypePager();

		// if the Unit Type configuration changed, update tab indicator accordingly
//		if (selectionChanged)

		if (mCalc.getCurrUnitType().containsDynamicUnits())
			mCalc.refreshAllDynamicUnits(false);

		//only set display to Equate if no expression is there yet
		if (mCalc.toString().equals("") && mCalc.getResultList().size() == 0){
			mDisplay.setTypeface(Typeface.DEFAULT_BOLD);
			mDisplay.setText(R.string.app_name);
			mDisplay.setCursorVisible(false);
		} else {
			//	updateScreen(true, true);
			mDisplay.setSelectionToEnd();
			//pull ListFrag's focus, to be sure EditText's cursor blinks when app starts
		}

	}


	public enum UnitVisibility {VISIBLE, HIDDEN, TOGGLE}

	private void setBackgroundRounded(View view, int color) {
		// Edge style: the backspace key has no shape, its icon changes colour.
		if (StyleHelper.isEdge(this) && view instanceof ImageButton) {
			((ImageButton) view).setImageTintList(ColorStateList.valueOf(color));
			return;
		}
		GradientDrawable gd = new GradientDrawable();
		gd.setShape(GradientDrawable.RECTANGLE);
		gd.setCornerRadius(getResources().getDimensionPixelSize(R.dimen.button_radius));
		gd.setColor(color);
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN)
			view.setBackground(gd);
		else
			view.setBackgroundDrawable(gd);
	}

	/**
	 * Track a downward drag over the keypad to force a currency refresh.
	 * The events are never consumed here, so button clicks and long presses
	 * (equals opens the sidebar) keep working exactly as before.
	 */
	@Override
	public boolean dispatchTouchEvent(MotionEvent ev) {
		switch (ev.getActionMasked()) {
			case MotionEvent.ACTION_DOWN:
				if (isInKeypad(ev.getRawX(), ev.getRawY())) {
					mDragStartY = ev.getRawY();
					mDragStartX = ev.getRawX();
				} else {
					mDragStartY = -1f;
				}
				mIsDragging = false;
				break;
			case MotionEvent.ACTION_MOVE:
				if (mDragStartY >= 0) {
					float dy = ev.getRawY() - mDragStartY;
					float dx = Math.abs(ev.getRawX() - mDragStartX);
					if (dy > mTouchSlop && dy > dx) {
						mIsDragging = true;
						updateRefreshIcon(dy);
					}
				}
				break;
			case MotionEvent.ACTION_UP:
			case MotionEvent.ACTION_CANCEL:
				if (mIsDragging) {
					float dy = ev.getRawY() - mDragStartY;
					hideRefreshIcon();
					if (ev.getActionMasked() == MotionEvent.ACTION_UP && dy > mRefreshThreshold) {
						mCalc.refreshAllDynamicUnits(true);
					}
					mIsDragging = false;
				}
				mDragStartY = -1f;
				mDragStartX = -1f;
				break;
		}
		return super.dispatchTouchEvent(ev);
	}

	/** True when the point is inside the number/operator keypad column. */
	private boolean isInKeypad(float rawX, float rawY) {
		if (mKeypad == null) return true;
		int[] loc = new int[2];
		mKeypad.getLocationOnScreen(loc);
		return rawX >= loc[0] && rawX <= loc[0] + mKeypad.getWidth()
				&& rawY >= loc[1] && rawY <= loc[1] + mKeypad.getHeight();
	}

	/**
	 * How far the refresh icon may slide before it reaches the solution text
	 * field (or the preview above it).  The icon's bottom is its layout top
	 * plus the pull, so leave a small gap above the first visible row.
	 */
	private int maxRefreshPull() {
		int fieldTop = Integer.MAX_VALUE;
		int[] loc = new int[2];
		for (int id : new int[]{ R.id.resultPreview, R.id.textDisplay }) {
			View v = findViewById(id);
			if (v == null || v.getVisibility() != View.VISIBLE || v.getHeight() <= 0) continue;
			v.getLocationOnScreen(loc);
			if (loc[1] < fieldTop) fieldTop = loc[1];
		}
		if (fieldTop == Integer.MAX_VALUE) return mMaxPull;
		int iconTop = mRefreshIcon.getTop() > 0 ? mRefreshIcon.getTop() : mStatusBarInset;
		int limit = fieldTop - iconTop - ViewUtils.dpToPx(this, 4);
		return Math.max(0, Math.min(mMaxPull, limit));
	}

	/** Slide the refresh icon down from the top edge in step with the drag. */
	private void updateRefreshIcon(float dy) {
		float pull = Math.min(dy, mMaxPull);
		// Stop above the solution field instead of sliding over it.
		pull = Math.min(pull, maxRefreshPull());
		float progress = Math.min(1f, pull / mRefreshThreshold);
		mRefreshIcon.animate().cancel();
		mRefreshIcon.setVisibility(View.VISIBLE);
		// The icon is GONE while idle, so measure it now to get its height.
		mRefreshIcon.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
				View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
		mRefreshIconHeight = mRefreshIcon.getMeasuredHeight();
		mRefreshIcon.setAlpha(1f);
		// Landscape splits the screen: keep the icon over the keypad side
		// instead of the middle of the whole screen.
		float dx = 0f;
		if (getResources().getConfiguration().orientation
				  == Configuration.ORIENTATION_LANDSCAPE && mKeypad != null) {
			int[] loc = new int[2];
			mKeypad.getLocationOnScreen(loc);
			dx = loc[0] + mKeypad.getWidth() / 2f
					  - getWindow().getDecorView().getWidth() / 2f;
		}
		mRefreshIcon.setTranslationX(dx);
		// Starts fully above the top edge (translationY = -height) and flies
		// in as the pull grows.
		mRefreshIcon.setTranslationY(pull - mRefreshIconHeight);
		mRefreshIcon.setRotation(progress * 360f);
	}

	private void hideRefreshIcon() {
		mRefreshIcon.animate().cancel();
		mRefreshIcon.animate().translationY(-mRefreshIconHeight).alpha(0f)
				.setDuration(200).withEndAction(() -> {
					mRefreshIcon.setVisibility(View.GONE);
					mRefreshIcon.setAlpha(1f);
				}).start();
	}
	// ------------------------------------------------------------------
	// Portrait history sheet
	// ------------------------------------------------------------------

	private void setupHistorySheet() {
		mBottomSheet = findViewById(R.id.bottom_sheet);
		mSheetContent = findViewById(R.id.sheet_content);
		mUnitContainer = findViewById(R.id.unit_container);
		mMainTopGroup = findViewById(R.id.main_top_group);
		mSheetHandle = (SheetHandleView) findViewById(R.id.sheet_handle);
		// The landscape layout has no handle: the split screen already
		// shows the history, so the sheet is a portrait-only affordance.
		if (mBottomSheet == null || mSheetContent == null || mUnitContainer == null
				  || mSheetHandle == null) return;
		mSheetHandleBaseHeight = ViewUtils.dpToPx(this, 12);
		// A taller touch area when closed keeps the upward drag clear of the
		// system home gesture; the pill itself stays centred in it.
		mSheetHandleExtra = ViewUtils.dpToPx(this, 36);
		mSheetCollapsedHeight = mSheetHandleBaseHeight + mSheetHandleExtra;
		mSheetHandle.setEdge(StyleHelper.isEdge(this));
		mSheetHandle.setOnTouchListener(this::onSheetHandleTouch);
		mSheetHandle.setOnClickListener(v -> toggleHistorySheet());
		mSheetCollapsed = PreferenceManager.getDefaultSharedPreferences(this)
				  .getBoolean(PREF_HISTORY_SHEET_COLLAPSED, false);
		mBottomSheet.post(() -> {
			int sheetHeight = mBottomSheet.getHeight();
			if (sheetHeight <= 0) return;
			View root = (View) mBottomSheet.getParent();
			int available = root != null
					  ? root.getHeight() - root.getPaddingTop() - root.getPaddingBottom()
					  : sheetHeight;
			// 12dp off the keypad is handed to the history.  The unit strip
			// takes the remainder, so its row and keys keep their old scale.
			int extra = ViewUtils.dpToPx(this, 12);
			int keypadHeight = Math.max(0, available / 2 - extra);
			mSheetExpandedHeight = sheetHeight - extra;
			int unitHeight = Math.max(0,
					  mSheetExpandedHeight - mSheetHandleBaseHeight - keypadHeight);
			mSheetUnitHeight = unitHeight;
			mSheetKeypadHeight = keypadHeight;
			mSheetContent.getLayoutParams().height = mSheetExpandedHeight;
			mSheetContent.requestLayout();
			setSheetHeight(mUnitContainer, unitHeight);
			setSheetHeight(mKeypad, keypadHeight);
			LinearLayout.LayoutParams topLp =
					  (LinearLayout.LayoutParams) mMainTopGroup.getLayoutParams();
			topLp.height = 0;
			topLp.weight = 1f;
			mMainTopGroup.setLayoutParams(topLp);
			mUnitViewHidden = mUnitContainer.getVisibility() != View.VISIBLE;
			if (mSheetCollapsed) applyCollapsedSheet();
			else {
				mSheetFraction = 0f;
				setSheetFraction(0f);
			}
		});
	}

	private void setSheetHeight(View v, int height) {
		if (v == null) return;
		ViewGroup.LayoutParams lp = v.getLayoutParams();
		if (lp == null) return;
		lp.height = Math.max(0, height);
		if (lp instanceof LinearLayout.LayoutParams)
			((LinearLayout.LayoutParams) lp).weight = 0;
		v.setLayoutParams(lp);
	}

	/**
	 * The sheet's fully open height.  When the unit strip is hidden its
	 * height is handed back, so the keypad does not leave a gap below.
	 */
	private int effectiveExpandedHeight() {
		return Math.max(0, mSheetExpandedHeight - (mUnitViewHidden ? mSheetUnitHeight : 0));
	}

	private void setSheetFraction(float fraction) {
		if (mBottomSheet == null) return;
		// Shrinking the history viewport would leave the newest entries
		// clipped below the keypad. When the list is already at its newest
		// entry, keep it anchored there so it rides up with the sheet; a
		// list scrolled up to older entries keeps its place.
		if (mResultListFrag != null && mResultListFrag.isScrolledToBottom())
			mSheetStickToBottom = true;
		mSheetFraction = Math.max(0f, Math.min(1f, fraction));
		int expanded = effectiveExpandedHeight();
		int height = Math.round(expanded
				  + (mSheetCollapsedHeight - expanded) * mSheetFraction);
		setSheetHeight(mSheetContent, expanded);
		setSheetHeight(mBottomSheet, height);
		setSheetHeight(mSheetHandle, mSheetHandleBaseHeight
				  + Math.round(mSheetHandleExtra * mSheetFraction));
		updateSheetHandle();
		if (mSheetStickToBottom && mResultListFrag != null)
			mResultListFrag.scrollToBottom();
		// At either end of travel the pin has been armed for the settling
		// layout; the next move re-latches from the list's actual place.
		if (mSheetFraction == 0f || mSheetFraction == 1f)
			mSheetStickToBottom = false;
	}

	private void updateSheetHandle() {
		if (mSheetHandle == null) return;
		boolean collapsed = mSheetFraction >= 0.5f;
		mSheetHandle.setContentDescription(getString(collapsed
				  ? R.string.history_handle_show_keypad
				  : R.string.history_handle_hide_keypad));
	}

	private boolean onSheetHandleTouch(View v, MotionEvent event) {
		switch (event.getActionMasked()) {
			case MotionEvent.ACTION_DOWN:
				if (mSheetAnimator != null) mSheetAnimator.cancel();
				mSheetHandle.setAmberHeld(true);
				mSheetDownY = event.getRawY();
				mSheetStartFraction = mSheetFraction;
				mSheetDragging = false;
				return true;
			case MotionEvent.ACTION_MOVE:
				float dy = event.getRawY() - mSheetDownY;
				if (!mSheetDragging && Math.abs(dy) > mTouchSlop) mSheetDragging = true;
				if (mSheetDragging) {
					int total = mSheetExpandedHeight - mSheetCollapsedHeight;
					if (total > 0) setSheetFraction(mSheetStartFraction + dy / total);
				}
				return true;
			case MotionEvent.ACTION_UP:
			case MotionEvent.ACTION_CANCEL:
				mSheetHandle.setAmberHeld(false);
				// A tap reopens a closed keypad, but it must not close an open
				// one: closing needs an actual drag.
				if (!mSheetDragging) {
					if (mSheetFraction >= 0.5f) v.performClick();
				} else {
					animateSheet(mSheetFraction >= 0.5f);
				}
				return true;
		}
		return false;
	}

	private void toggleHistorySheet() {
		animateSheet(!mSheetCollapsed);
	}

	private void animateSheet(final boolean collapse) {
		if (mSheetAnimator != null) mSheetAnimator.cancel();
		mSheetAnimator = ValueAnimator.ofFloat(mSheetFraction, collapse ? 1f : 0f);
		mSheetAnimator.setDuration(220);
		mSheetAnimator.addUpdateListener(
				  a -> setSheetFraction((Float) a.getAnimatedValue()));
		mSheetAnimator.addListener(new AnimatorListenerAdapter() {
			@Override
			public void onAnimationEnd(Animator animation) {
				if (collapse) applyCollapsedSheet();
				else expandSheet();
				saveSheetState();
			}
		});
		mSheetAnimator.start();
	}

	private void applyCollapsedSheet() {
		mSheetCollapsed = true;
		setSheetFraction(1f);
	}

	private void expandSheet() {
		mSheetCollapsed = false;
		setSheetFraction(0f);
	}

	private void saveSheetState() {
		PreferenceManager.getDefaultSharedPreferences(this).edit()
				  .putBoolean(PREF_HISTORY_SHEET_COLLAPSED, mSheetCollapsed).apply();
	}
}
