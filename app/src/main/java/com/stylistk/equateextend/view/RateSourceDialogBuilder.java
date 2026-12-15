package com.stylistk.equateextend.view;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.preference.PreferenceManager;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.animation.LinearInterpolator;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.stylistk.equateextend.Calculator;
import com.stylistk.equateextend.CurrencyHelper;
import com.stylistk.equateextend.R;
import com.stylistk.equateextend.unit.updater.UnitUpdater;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Currency rate source priority dialog.  It is self-contained so it can be
 * shown straight from the calculator (sidebar) instead of from the Settings
 * screen, which used to appear behind it.
 */
public class RateSourceDialogBuilder {
    private final Context mContext;

    // Health check state per source: true = working, false = failed.
    private final Map<String, Boolean> mSourceHealth = new HashMap<>();
    // Failed sources from the last fetch (persisted by UnitUpdater).
    private final Set<String> mSourceFailed = new HashSet<>();
    // Section containers and working orders, kept so the health check can
    // rebuild the rows to show check / alert icons.
    private LinearLayout mFiatSection;
    private LinearLayout mCryptoSection;
    private List<String> mFiatWorking;
    private List<String> mCryptoWorking;
    // Refresh icon spin while a health check runs.
    private ImageView mRefreshButton;
    private ObjectAnimator mRefreshSpin;
    // Called after the home currency changes, so the sidebar can update.
    private Runnable mOnHomeCurrencyChanged;

    public RateSourceDialogBuilder(Context context) {
        mContext = context;
    }

    public void setOnHomeCurrencyChanged(Runnable callback) {
        mOnHomeCurrencyChanged = callback;
    }

    /** Show the dialog. */
    public void show() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(mContext);

        // Remember which sources last failed so the draglist can show red alerts.
        String failedStr = prefs.getString("rate_source_last_failures", null);
        if (failedStr != null && !failedStr.isEmpty()) {
            for (String k : failedStr.split(",")) {
                if (!k.isEmpty()) mSourceFailed.add(k);
            }
        }

        String[] fiat = {"floatrates", "frankfurter", "openerapi"};
        String[] crypto = {"binance", "coinpaprika", "coinbase", "cryptocom",
                "gemini", "kraken"};

        List<String> fiatOrder = loadPriority(prefs,
                PrefKeys.RATE_SOURCE_FIAT_PRIORITY_KEY, fiat);
        List<String> cryptoOrder = loadPriority(prefs,
                PrefKeys.RATE_SOURCE_CRYPTO_PRIORITY_KEY, crypto);

        mFiatWorking = new ArrayList<>(fiatOrder);
        mCryptoWorking = new ArrayList<>(cryptoOrder);

        AlertDialog.Builder builder = new AlertDialog.Builder(mContext, R.style.AppTheme_Dialog);

        // Custom title: "Rate Source Priority" text on the left,
        // refresh icon at the far right on the same line.
        LinearLayout titleRow = new LinearLayout(mContext);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        titleRow.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams titleRowParams =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        titleRow.setLayoutParams(titleRowParams);

        TextView titleText = ViewUtils.createDialogHeader(mContext,
                mContext.getString(R.string.rate_source_priority_title));
        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        titleParams.gravity = android.view.Gravity.CENTER_VERTICAL;
        titleText.setLayoutParams(titleParams);
        titleRow.addView(titleText);

        ImageView refreshBtn = new ImageView(mContext);
        // Same icon as the pull-to-refresh indicator on the keypad.
        refreshBtn.setImageResource(android.R.drawable.ic_popup_sync);
        refreshBtn.setColorFilter(Color.BLACK, android.graphics.PorterDuff.Mode.SRC_IN);
        refreshBtn.setContentDescription(mContext.getString(R.string.rate_source_refresh));
        refreshBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        // The glyph is nudged further from the edge so its margin matches
        // the left-hand text margin.
        int refreshSize = ViewUtils.dpToPx(mContext, 22);
        int refreshRightPad = ViewUtils.dpToPx(mContext, 18);
        int refreshTopPad = ViewUtils.dpToPx(mContext, 4);
        refreshBtn.setLayoutParams(new LinearLayout.LayoutParams(
                refreshSize + refreshRightPad, refreshSize));
        refreshBtn.setPadding(0, refreshTopPad, refreshRightPad, 0);
        // The padding pushes the glyph left of the view center, so spin
        // around the glyph's own center instead of the padded view's.
        refreshBtn.setPivotX(refreshSize / 2f);
        refreshBtn.setPivotY((refreshSize + refreshTopPad) / 2f);
        refreshBtn.setOnClickListener(v -> runHealthCheck());
        mRefreshButton = refreshBtn;
        titleRow.addView(refreshBtn);

        builder.setCustomTitle(titleRow);

        LinearLayout container = new LinearLayout(mContext);
        container.setOrientation(LinearLayout.VERTICAL);
        // Rows pad 24px themselves; add the rest so their text starts at the
        // header's 24dp inset.
        container.setPadding(ViewUtils.dpToPx(mContext, 24) - 24, 16, 0, 16);

        // Hint text below the title.
        TextView hint = new TextView(mContext);
        hint.setText(R.string.rate_source_priority_hint);
        hint.setTextSize(14);
        hint.setTextColor(0xFF444444);
        hint.setPadding(24, 0, 0, 8);

        container.addView(buildHomeCurrencyRow());

        TextView rateLabel = new TextView(mContext);
        rateLabel.setText("Rate sources:");
        rateLabel.setTextSize(19);
        rateLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        rateLabel.setTextColor(Color.BLACK);
        rateLabel.setPadding(24, 8, 0, 4);
        container.addView(rateLabel);
        container.addView(hint);

        mFiatSection = new LinearLayout(mContext);
        mFiatSection.setOrientation(LinearLayout.VERTICAL);
        addSection(mFiatSection, prefs, R.string.rate_source_fiat_category, mFiatWorking);
        container.addView(mFiatSection);

        mCryptoSection = new LinearLayout(mContext);
        mCryptoSection.setOrientation(LinearLayout.VERTICAL);
        addSection(mCryptoSection, prefs, R.string.rate_source_crypto_category, mCryptoWorking);
        container.addView(mCryptoSection);

        builder.setView(container);
        final boolean[] refreshAfterDismiss = {false};
        builder.setPositiveButton(android.R.string.ok, (dialog, which) -> {
            savePriority(prefs, PrefKeys.RATE_SOURCE_FIAT_PRIORITY_KEY, mFiatWorking);
            savePriority(prefs, PrefKeys.RATE_SOURCE_CRYPTO_PRIORITY_KEY, mCryptoWorking);
            // Refresh after this dialog is gone: its toasts must not be added
            // to a window that is being dismissed in the same click.
            refreshAfterDismiss[0] = true;
        });
        builder.setNegativeButton(android.R.string.cancel, null);
        AlertDialog alertDialog = builder.show();
        StyleHelper.applyDialog(alertDialog);
        Button okButton = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE);
        Button cancelButton = alertDialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        if (okButton != null) okButton.setTextColor(Color.BLACK);
        if (cancelButton != null) cancelButton.setTextColor(Color.BLACK);
        ViewUtils.applyDialogSideMargin(alertDialog, mContext, 36);
        // Toasts raised while this dialog is open ("Checking sources...") must
        // draw above its dimmed background, so route them into the dialog's
        // own window until it is dismissed.
        if (alertDialog.getWindow() != null) {
            ViewUtils.pushOverlayRoot((ViewGroup) alertDialog.getWindow().getDecorView());
        }
        alertDialog.setOnDismissListener(d -> {
            ViewUtils.popOverlayRoot();
            if (refreshAfterDismiss[0]) forceRefreshRates();
        });
    }

    /**
     * Home currency row: the default currency for every tool, shown as a
     * plain text button with a chevron like the tool dialogs' dropdowns.
     */
    private View buildHomeCurrencyRow() {
        LinearLayout row = new LinearLayout(mContext);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(24, 0, 24, 12);

        TextView label = new TextView(mContext);
        label.setText("Home Currency:");
        label.setTextSize(16);
        label.setTextColor(Color.BLACK);
        row.addView(label, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        TextView chip = new TextView(mContext);
        chip.setText(CurrencyHelper.labelFor(CurrencyHelper.getHomeCode(mContext)) + " \u25BE");
        chip.setTextSize(16);
        chip.setTextColor(Color.BLACK);
        chip.setTypeface(null, android.graphics.Typeface.BOLD);
        chip.setGravity(android.view.Gravity.CENTER);
        chip.setPadding(4, 8, ViewUtils.dpToPx(mContext, 14), 8);
        chip.setBackground(null);
        chip.setOnClickListener(v -> {
            final List<String> codes = CurrencyHelper.getCurrencyCodes(mContext);
            if (codes.isEmpty()) return;
            String current = CurrencyHelper.getHomeCode(mContext);
            String[] items = new String[codes.size()];
            int selected = 0;
            for (int i = 0; i < codes.size(); i++) {
                items[i] = CurrencyHelper.labelFor(codes.get(i));
                if (codes.get(i).equals(current)) selected = i;
            }
            ViewUtils.showDropdown(chip, items, selected, index -> {
                String code = codes.get(index);
                CurrencyHelper.setHomeCode(mContext, code);
                chip.setText(CurrencyHelper.labelFor(code) + " \u25BE");
                if (mOnHomeCurrencyChanged != null) mOnHomeCurrencyChanged.run();
            });
        });
        row.addView(chip);
        return row;
    }

    /**
     * Build one category section: a section header followed by one row per
     * source.  Each row is [checkbox] [source name] [drag handle].
     */
    private void addSection(LinearLayout container, SharedPreferences prefs,
                            int titleRes, List<String> workingOrder) {
        final ArrayList<View> rowViews = new ArrayList<>();
        rebuildSection(container, prefs, titleRes, workingOrder, rowViews);
    }

    private static int indexOfRowAtYList(ArrayList<Float> baseY, float rawY) {
        int best = -1;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < baseY.size(); i++) {
            float dist = Math.abs(rawY - baseY.get(i));
            if (dist < bestDist) {
                bestDist = dist;
                best = i;
            }
        }
        return best;
    }

    /**
     * Rebuild one section's rows from the current working order, creating
     * fresh views.
     */
    private void rebuildSection(LinearLayout section, SharedPreferences prefs,
                                int titleRes, List<String> workingOrder,
                                final ArrayList<View> rowViews) {
        section.removeAllViews();
        TextView header = new TextView(mContext);
        header.setText(titleRes);
        header.setTextSize(17);
        header.setTypeface(null, android.graphics.Typeface.BOLD);
        header.setTextColor(Color.BLACK);
        header.setPadding(24, 16, 0, 8);
        section.addView(header);
        rowViews.clear();
        int index = 0;
        for (String key : workingOrder) {
            LinearLayout row = buildSourceRow(prefs, key, index, workingOrder, rowViews,
                    section, titleRes);
            section.addView(row);
            rowViews.add(row);
            index++;
        }
        // Rows rebuilt after a health check are fresh views, so Edge styling
        // (its 24dp checkbox) must be applied again or they fall back to the
        // Material checkbox and the rows grow.
        StyleHelper.applyTree(section);
    }

    /**
     * Create one source row: [checkbox] [source name] [drag handle].  The
     * drag handle floats the whole row under the finger; on release the row
     * is dropped at the closest position within this category.
     */
    private LinearLayout buildSourceRow(SharedPreferences prefs,
                                        String key, int index,
                                        List<String> workingOrder,
                                        final ArrayList<View> rowViews,
                                        final LinearLayout section, int titleRes) {
        // Every source is on by default.
        boolean enabled = prefs.getBoolean(key, true);

        LinearLayout row = new LinearLayout(mContext);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        // 2dp more top and bottom than the old 6dp: the health glyph then
        // fits inside the row instead of stretching it when it appears.
        row.setPadding(24, 8, 24, 8);
        // Same row pitch in both styles: Edge's 24dp checkbox is shorter than
        // Material's, so without a floor its rows sit closer together.
        row.setMinimumHeight(ViewUtils.dpToPx(mContext, 38));

        CheckBox cb = new CheckBox(mContext);
        cb.setButtonTintList(android.content.res.ColorStateList.valueOf(Color.BLACK));
        cb.setChecked(enabled);
        cb.setPadding(4, 0, 14, 0);
        final String cbKey = key;
        cb.setOnCheckedChangeListener((buttonView, isChecked) ->
                prefs.edit().putBoolean(cbKey, isChecked).apply());

        TextView tvName = new TextView(mContext);
        tvName.setText(getSourceTitle(key));
        tvName.setTextSize(17);
        tvName.setTextColor(Color.BLACK);
        LinearLayout.LayoutParams nameParams =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        nameParams.gravity = android.view.Gravity.CENTER_VERTICAL;
        tvName.setLayoutParams(nameParams);
        tvName.setPadding(4, 0, 4, 0);

        // Health indicator: green check = working, red alert = failed.
        TextView healthIcon = new TextView(mContext);
        healthIcon.setTextSize(17);
        healthIcon.setGravity(android.view.Gravity.CENTER);
        // The glyph's extra font padding is what stretched the row.
        healthIcon.setIncludeFontPadding(false);
        healthIcon.setPadding(4, 0, ViewUtils.dpToPx(mContext, 12), 0);
        // Always reserve the same space (it is only invisible, not gone), so
        // the name and checkbox do not shift when a health symbol appears.
        // A fixed height keeps the glyph from ever stretching the row.  Edge
        // swaps in its own 24dp checkbox, which is shorter than Material's,
        // so without this the row still grew there when the symbol appeared.
        LinearLayout.LayoutParams healthParams =
                new LinearLayout.LayoutParams(ViewUtils.dpToPx(mContext, 34),
                        ViewUtils.dpToPx(mContext, 24));
        healthIcon.setLayoutParams(healthParams);
        updateHealthIcon(healthIcon, key);

        TextView dragHandle = new TextView(mContext);
        dragHandle.setText("\u283F"); // braille pattern: drag handle
        dragHandle.setTextSize(20);
        dragHandle.setTextColor(0xFF444444);
        // Leading edge, matching the unit selector dialog.
        dragHandle.setPadding(0, 0, 8, 0);

        row.addView(dragHandle);
        row.addView(cb);
        row.addView(tvName);
        row.addView(healthIcon);

        dragHandle.setOnTouchListener(new View.OnTouchListener() {
            private int dragIndex;
            private float downY;
            private ArrayList<Float> baseY;

            private void captureBaseY() {
                baseY = new ArrayList<>(rowViews.size());
                for (int i = 0; i < rowViews.size(); i++) {
                    View r = rowViews.get(i);
                    int[] loc = new int[2];
                    r.getLocationOnScreen(loc);
                    baseY.add((float) loc[1] + r.getHeight() / 2f);
                }
            }

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int action = event.getActionMasked();
                switch (action) {
                    case MotionEvent.ACTION_DOWN:
                        dragIndex = workingOrder.indexOf(key);
                        downY = event.getRawY();
                        captureBaseY();
                        // The dialog list lives in a ScrollView; without this
                        // the scroll view steals the drag after one row.
                        ViewUtils.disallowAncestorIntercept(v, true);
                        v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                        v.setBackgroundColor(0x55FFFFFF);
                        row.setScaleX(1.06f);
                        row.setScaleY(1.06f);
                        row.setTranslationY(0f);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (dragIndex < 0) return true;
                        row.setTranslationY(event.getRawY() - downY);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        ViewUtils.disallowAncestorIntercept(v, false);
                        if (dragIndex >= 0) {
                            v.setBackgroundColor(0x00FFFFFF);
                            row.setScaleX(1f);
                            row.setScaleY(1f);
                            row.setTranslationY(0f);
                            float releaseY = event.getRawY();
                            int target = indexOfRowAtYList(baseY, releaseY);
                            if (target < 0) target = 0;
                            if (target >= workingOrder.size()) target = workingOrder.size() - 1;
                            if (target != dragIndex) {
                                String moved = workingOrder.remove(dragIndex);
                                workingOrder.add(target, moved);
                                final int finalTarget = target;
                                final int finalDragIndex = dragIndex;
                                final ArrayList<View> finalRowViews = rowViews;
                                section.post(() -> {
                                    View dragged = finalRowViews.get(finalDragIndex);
                                    ViewParent p = dragged.getParent();
                                    if (p != null && p instanceof ViewGroup)
                                        ((ViewGroup) p).removeView(dragged);
                                    int idx = Math.min(Math.max(finalTarget + 1, 0),
                                            section.getChildCount());
                                    section.addView(dragged, idx);
                                    finalRowViews.remove(finalDragIndex);
                                    finalRowViews.add(finalTarget, dragged);
                                });
                            }
                            dragIndex = -1;
                        }
                        return true;
                }
                return false;
            }
        });

        return row;
    }

    private List<String> loadPriority(SharedPreferences prefs, String key, String[] defaults) {
        List<String> order = new ArrayList<>();
        String str = prefs.getString(key, null);
        if (str != null && !str.isEmpty()) {
            for (String k : str.split(",")) {
                // Drop sources that no longer exist (e.g. a removed provider).
                if (k != null && !k.isEmpty() && !order.contains(k)
                        && java.util.Arrays.asList(defaults).contains(k)) order.add(k);
            }
        }
        for (String k : defaults) {
            if (!order.contains(k)) order.add(k);
        }
        return order;
    }

    private void savePriority(SharedPreferences prefs, String key, List<String> order) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < order.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(order.get(i));
        }
        prefs.edit().putString(key, sb.toString()).apply();
    }

    /** Force an immediate currency rate refresh (user toggled/reordered sources). */
    private void forceRefreshRates() {
        // The updater reports the real outcome ("updated" or "no internet");
        // claiming success here would be wrong when offline or no source is on.
        Calculator.getCalculator(mContext.getApplicationContext()).refreshAllDynamicUnits(true);
    }

    /** Rebuild both sections so health icons reflect the latest state. */
    private void rebuildSections() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(mContext);
        mFiatSection.removeAllViews();
        mCryptoSection.removeAllViews();
        addSection(mFiatSection, prefs, R.string.rate_source_fiat_category, mFiatWorking);
        addSection(mCryptoSection, prefs, R.string.rate_source_crypto_category, mCryptoWorking);
    }

    /**
     * Check whether every enabled source can fetch rates.  Runs on a
     * background thread; results are posted back to the UI thread and shown
     * as green check or red alert icons next to each source name.
     */
    private void runHealthCheck() {
        startRefreshSpin();

        new Thread(() -> {
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(mContext);
            String[] allSources = {
                    "floatrates", "frankfurter", "openerapi",
                    "binance", "coinpaprika", "coinbase", "cryptocom", "gemini", "kraken"
            };
            List<String> enabled = new ArrayList<>();
            for (String key : allSources) {
                if (prefs.getBoolean(key, true)) enabled.add(key);
            }

            final Map<String, Boolean> results = new HashMap<>();
            try {
                for (String key : enabled) {
                    results.put(key, UnitUpdater.testSource(mContext, key));
                }
            } finally {
                mFiatSection.post(() -> {
                    mSourceFailed.clear();
                    mSourceHealth.clear();
                    mSourceHealth.putAll(results);
                    rebuildSections();
                    stopRefreshSpin();
                });
            }
        }).start();
    }

    /** Spin the refresh icon until the health check posts its result. */
    private void startRefreshSpin() {
        if (mRefreshButton == null) return;
        mRefreshButton.setEnabled(false);
        mRefreshSpin = ObjectAnimator.ofFloat(mRefreshButton, "rotation", 0f, 360f);
        mRefreshSpin.setDuration(1600);
        mRefreshSpin.setRepeatCount(ValueAnimator.INFINITE);
        mRefreshSpin.setInterpolator(new LinearInterpolator());
        mRefreshSpin.start();
    }

    private void stopRefreshSpin() {
        if (mRefreshSpin != null) {
            mRefreshSpin.cancel();
            mRefreshSpin = null;
        }
        if (mRefreshButton != null) {
            mRefreshButton.setRotation(0f);
            mRefreshButton.setEnabled(true);
        }
    }

    /** Set the health icon for one source row. */
    private void updateHealthIcon(TextView icon, String key) {
        if (mSourceFailed.contains(key)) {
            icon.setText("\u26A0"); // warning sign (solid triangle)
            icon.setTextColor(0xFFCC0000);
            icon.setTextSize(17);
            icon.setVisibility(View.VISIBLE);
            return;
        }
        Boolean healthy = mSourceHealth.get(key);
        if (healthy != null && healthy) {
            icon.setText("\u2713"); // check mark
            icon.setTextColor(0xFF00AA00);
            icon.setTextSize(17);
            icon.setVisibility(View.VISIBLE);
        } else if (healthy != null && !healthy) {
            icon.setText("\u26A0");
            icon.setTextColor(0xFFCC0000);
            icon.setTextSize(17);
            icon.setVisibility(View.VISIBLE);
        } else {
            icon.setVisibility(View.INVISIBLE);
        }
    }

    private String getSourceTitle(String key) {
        switch (key) {
            case "floatrates": return mContext.getString(R.string.rate_source_floatrates);
            case "frankfurter": return mContext.getString(R.string.rate_source_frankfurter);
            case "exchangeratehost": return mContext.getString(R.string.rate_source_exchangeratehost);
            case "openerapi": return mContext.getString(R.string.rate_source_openerapi);
            case "binance": return mContext.getString(R.string.rate_source_binance);
            case "coinpaprika": return mContext.getString(R.string.rate_source_coinpaprika);
            case "coinbase": return mContext.getString(R.string.rate_source_coinbase);
            case "cryptocom": return mContext.getString(R.string.rate_source_cryptocom);
            case "gemini": return mContext.getString(R.string.rate_source_gemini);
            case "kraken": return mContext.getString(R.string.rate_source_kraken);
            default: return key;
        }
    }
}
