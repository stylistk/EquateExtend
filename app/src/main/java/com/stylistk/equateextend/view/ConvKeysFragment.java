package com.stylistk.equateextend.view;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.stylistk.equateextend.Calculator;
import com.stylistk.equateextend.R;
import com.stylistk.equateextend.unit.UnitHistCurrency;
import com.stylistk.equateextend.unit.UnitType;
import com.stylistk.equateextend.unit.UnitType.OnConvertKeyUpdateFinishedListener;

import java.util.ArrayList;

public class ConvKeysFragment extends Fragment implements OnConvertKeyUpdateFinishedListener {

    //this is for communication with the parent activity
    OnConvertKeySelectedListener mCallback;
    private static final int SEARCH_DIALOG_MIN_SIZE = 30;
    private UnitSearchDialogBuilder mSearchDialogBuilder;

    private UnitType mUnitType;
    private ArrayList<Button> mConvButton;
    private Button mMoreButton;
    private int mNumConvButtons;
    private int[] convertButtonIds = {
        R.id.convert_button1, R.id.convert_button2, R.id.convert_button3,
        R.id.convert_button4, R.id.convert_button5,
        R.id.convert_button6, R.id.convert_button7, R.id.convert_button8,
        R.id.convert_button9, R.id.convert_button10
    };

    // For square sizing on every layout pass
    private View v;

    // Container Activity must implement this interface
    public interface OnConvertKeySelectedListener {
        void updateScreen(boolean updateResult);

        void setEqualButtonColor(boolean unitSet);
    }

    //used for the extra
    private static final String EXTRA_UNIT_TYPE_POS = "com.stylistk.equateextend.unit_type_pos";

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);

        try {
            mCallback = (OnConvertKeySelectedListener) context;
        } catch (ClassCastException e) {
            throw new ClassCastException(context.toString()
                      + " must implement OnConvertKeySelectedListener");
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        int pos = getArguments().getInt(EXTRA_UNIT_TYPE_POS);
        mUnitType = Calculator.getCalculator(getActivity()).getUnitType(pos);
        mUnitType.setDynamicUnitCallback(this);
    }

    public static ConvKeysFragment newInstance(int unitTypePos) {
        Bundle args = new Bundle();
        args.putInt(EXTRA_UNIT_TYPE_POS, unitTypePos);
        ConvKeysFragment fragment = new ConvKeysFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle savedInstanceState) {
        v = inflater.inflate(R.layout.fragment_convert_keys, parent, false);

        mConvButton = new ArrayList<>();
        mNumConvButtons = convertButtonIds.length;

        //if we have more than 10 unit buttons, replace last convert button with a more button
        if (mUnitType.size() > convertButtonIds.length){
            mNumConvButtons = convertButtonIds.length - 1;

            mMoreButton = v.findViewById(convertButtonIds[mNumConvButtons]);
            mMoreButton.setText(getText(R.string.more_button));
            mMoreButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (mUnitType.size() > SEARCH_DIALOG_MIN_SIZE){
                        createSearchDialog(getText(R.string.more_button_search_hint),
                                  new AdapterView.OnItemClickListener() {
                                      @Override
                                      public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                                          mSearchDialogBuilder.cancelDialog();
                                          UnitSearchItem selectedItem = mSearchDialogBuilder.getItem(position);
                                          clickUnitButton(mUnitType
                                                      .findButtonPositionforUnitArrayPos(
                                                              selectedItem.getUnitPosition()));
                                      }
                                  });
                    }
                    else {
                        createMoreUnitsDialog(getText(R.string.select_unit),
                                  new DialogInterface.OnClickListener() {
                                      @Override
                                      public void onClick(DialogInterface dialog, int item) {
                                          clickUnitButton(item + mNumConvButtons);
                                      }
                                  },
                                  null);
                    }
                }
            });
        }


        for (int i = 0; i < mNumConvButtons; i++) {
            Button button = (Button) v.findViewById(convertButtonIds[i]);

            //add ellipses for long press when there are more units than slots
            if (mUnitType.size() > mNumConvButtons)
                ((SecondaryTextButton) button).setSecondaryText((String) getText(R.string.ellipsis));

            mConvButton.add(button);

            //if button is empty, don't create OnClickListener for it
            if (mUnitType.getUnitDisplayName(i).equals(""))
                continue;

            refreshButtonText(i);

            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    int viewId = view.getId();
                    for (int i = 0; i < mNumConvButtons; i++) {
                        if (convertButtonIds[i] == viewId){
                            clickUnitButton(i);
                            break;
                        }
                    }
                }
            });

            final int buttonPos = i;
            button.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View view) {
                    if (mUnitType.size() <= mNumConvButtons) return true;

                    String title = getText(R.string.word_Change)
                              + " " + mUnitType.getUnit(buttonPos).getAbbreviation()
                              + " " + getText(R.string.word_button)
                              + " " + getText(R.string.word_to) + ":";

                    if (mUnitType.size() > SEARCH_DIALOG_MIN_SIZE){
                        createSearchDialog(title, new AdapterView.OnItemClickListener() {
                            @Override
                            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                                mSearchDialogBuilder.cancelDialog();
                                UnitSearchItem selectedItem = mSearchDialogBuilder.getItem(position);
                                swapUnitAndRefresh(buttonPos, mUnitType
                                          .findButtonPositionforUnitArrayPos(selectedItem.getUnitPosition()));
                            }
                        });
                    }
                    else {
                        createMoreUnitsDialog(title, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int item) {
                                swapUnitAndRefresh(buttonPos, item + mNumConvButtons);
                            }
                        }, null);
                    }
                    return false;
                }
            });
        }

        StyleHelper.applyTree(v);
        return v;
    }

    /**
     * Used by parent activity to select a unit within this fragment
     *
     * @param unitPos the position of Unit selected
     */
    public void selectUnitAtUnitArrayPos(int unitPos) {
        if (unitPos != -1 && mUnitType != null)
            clickUnitButton(mUnitType.findButtonPositionforUnitArrayPos(unitPos));
    }

    /**
     * Helper function to build a dialog box that lists overflow units not shown
     * on the screen.  Dialog lists has a cancel button.
     *
     * @param title             to display at top of dialog box
     * @param itemClickListener OnClickListener for when the user selects one of the
     *                          units in the dialog list
     */
    private void createMoreUnitsDialog(CharSequence title,
                                                    DialogInterface.OnClickListener itemClickListener,
                                                    DialogInterface.OnClickListener customClickListener) {
        Context context = getActivity();
        AlertDialog.Builder builder = new AlertDialog.Builder(context, R.style.AppTheme_Dialog);
        CharSequence[] rawItems = mUnitType.getUndisplayedUnitNames(mNumConvButtons);
        CharSequence[] items = new CharSequence[rawItems.length];
        for (int i = 0; i < rawItems.length; i++) items[i] = "\u00BB " + rawItems[i];
        // Custom rows: indented to the header text and tightly spaced so the
        // dialog doesn't grow taller than it needs to.
        android.widget.ArrayAdapter<CharSequence> adapter =
                new android.widget.ArrayAdapter<>(context,
                        R.layout.dialog_unit_list_item,
                        R.id.unit_list_item_text, items);
        builder.setCustomTitle(ViewUtils.createDialogHeader(context, title));
        builder.setAdapter(adapter, itemClickListener);
        builder.setNegativeButton(android.R.string.cancel, null);
        AlertDialog alert = builder.create();
        alert.show();
        StyleHelper.applyDialog(alert);
        if (alert.getListView() != null) alert.getListView().setDividerHeight(0);
        ViewUtils.applyDialogSideMargin(alert, context, 36);
    }

    /**
     * Helper function to build a list dialog box that has a search function
     */
    private void createSearchDialog(CharSequence hint,
                                              AdapterView.OnItemClickListener itemClickListener) {
        Context context = getActivity();
        mSearchDialogBuilder = new UnitSearchDialogBuilder(mUnitType);
        mSearchDialogBuilder.buildDialog(context, hint, itemClickListener);
    }

    public void refreshAllButtonsText() {
        for (int i = 0; i < mConvButton.size(); i++) {
            refreshButtonText(i);
        }
    }

    private void refreshButtonText(int buttonPos) {
        if (mUnitType.isUnitSelected()){
            // The selected unit is the active/ready one: show its name with no
            // arrow. Every other unit gets the arrow prefix so the user can tap
            // it to convert the current value to that unit. Always set the text
            // (even on the selected button) so a highlighted key never ends up
            // blank, e.g. after the fragment is recreated on app resume.
            String arrow = isAdded() ? getResources().getString(R.string.convert_arrow) : "";
            String prefix = (buttonPos == mUnitType.getCurrUnitButtonPos()) ? "" : arrow;
            refreshButtonText(prefix, buttonPos);
            setSelectedButtonHighlight(true);
        }
        else {
            refreshButtonText("", buttonPos);
        }
    }

    private void refreshButtonText(String textPrefix, int buttonPos) {
        if (buttonPos >= mNumConvButtons)
            return;

        String displayText = mUnitType.getUnitDisplayName(buttonPos);
        if (displayText.equals(""))
            return;
        displayText = textPrefix + displayText;

        boolean updating = mUnitType.containsDynamicUnits() && mUnitType.isUpdating()
                && mUnitType.isUnitDynamic(buttonPos) && isAdded();
        if (updating) displayText = "";

        Button button = mConvButton.get(buttonPos);
        if (button instanceof ConvertButton)
            ((ConvertButton) button).setUpdating(updating);
        button.setText(displayText);
        button.setHovered(!textPrefix.equals(""));

        if (mMoreButton != null)
            mMoreButton.setHovered(!textPrefix.equals(""));
    }

    /**
     * Used to pass selected unit to the UnitType model class
     *
     * @param buttonPos the position in the list of buttons to select
     */
    private void clickUnitButton(final int buttonPos) {
        if (mUnitType.isUnitHistorical(buttonPos)){
            final UnitHistCurrency uhc = (UnitHistCurrency) mUnitType.getUnit(buttonPos);
            final CharSequence[] years = uhc.getPossibleYearsReversed();
            final int[] selected = {uhc.getReversedYearIndex()};

            // A plain Dialog with our own layout: the AlertDialog chrome kept
            // adding divider lines and padding that could not be removed.
            final android.app.Dialog dialog =
                    new android.app.Dialog(getActivity(), R.style.AppTheme_Dialog);
            LinearLayout root = new LinearLayout(getActivity());
            root.setOrientation(LinearLayout.VERTICAL);
            int side = ViewUtils.dpToPx(getActivity(), 36);
            // No right padding: the list reaches the dialog edge so its
            // scroll indicator sits there like in every other dialog.
            // 12dp less on the left than the header, so the radios sit closer
            // to the edge; the header keeps its own 12dp.
            root.setPadding(ViewUtils.dpToPx(getActivity(), 24),
                    ViewUtils.dpToPx(getActivity(), 16), 0,
                    ViewUtils.dpToPx(getActivity(), 20));

            TextView header = new TextView(getActivity());
            header.setText(R.string.historical_dialog_title);
            header.setTextSize(24);
            header.setTypeface(null, android.graphics.Typeface.BOLD);
            header.setTextColor(android.graphics.Color.BLACK);
            header.setPadding(0, 0, side, 0);
            root.addView(header);

            final ListView yearList = new ListView(getActivity());
            yearList.setDivider(null);
            yearList.setDividerHeight(0);
            yearList.setCacheColorHint(android.graphics.Color.TRANSPARENT);
            yearList.setPadding(0, ViewUtils.dpToPx(getActivity(), 8), 0, 0);
            yearList.setClipToPadding(false);
            ViewUtils.applyThinScrollbar(yearList, getActivity(),
                    ViewUtils.DIALOG_SCROLLBAR_COLOR, ViewUtils.DIALOG_SCROLLBAR_WIDTH_DP);

            final android.widget.BaseAdapter adapter = new android.widget.BaseAdapter() {
                @Override public int getCount() { return years.length; }
                @Override public Object getItem(int position) { return years[position]; }
                @Override public long getItemId(int position) { return position; }
                @Override public View getView(int position, View convertView, ViewGroup parent) {
                    LinearLayout row;
                    TextView yearText;
                    ImageView radio;
                    if (convertView instanceof LinearLayout
                            && convertView.getTag() instanceof View[]) {
                        row = (LinearLayout) convertView;
                        View[] holder = (View[]) row.getTag();
                        yearText = (TextView) holder[0];
                        radio = (ImageView) holder[1];
                    } else {
                        row = new LinearLayout(getActivity());
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                        row.setPadding(0, ViewUtils.dpToPx(getActivity(), 8),
                                ViewUtils.dpToPx(getActivity(), 36),
                                ViewUtils.dpToPx(getActivity(), 8));
                        yearText = new TextView(getActivity());
                        yearText.setTextSize(16);
                        yearText.setTextColor(android.graphics.Color.BLACK);
                        yearText.setLayoutParams(new LinearLayout.LayoutParams(
                                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                        radio = new ImageView(getActivity());
                        radio.setLayoutParams(new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT));
                        radio.setPadding(0, 0, ViewUtils.dpToPx(getActivity(), 8), 0);
                        row.addView(radio);
                        row.addView(yearText);
                        row.setTag(new View[]{yearText, radio});
                    }
                    yearText.setText(years[position]);
                    yearText.setTypeface(null, position == selected[0]
                            ? android.graphics.Typeface.BOLD
                            : android.graphics.Typeface.NORMAL);
                    boolean edge = StyleHelper.isEdge(getActivity());
                    radio.setImageResource(position == selected[0]
                            ? (edge ? R.drawable.ic_radio_checked_edge
                                    : R.drawable.ic_radio_checked_black)
                            : (edge ? R.drawable.ic_radio_unchecked_edge
                                    : R.drawable.ic_radio_unchecked));
                    return row;
                }
            };
            yearList.setAdapter(adapter);

            // Size the list to its rows, capped so it never fills the screen.
            View sample = adapter.getView(0, null, yearList);
            sample.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int rowHeight = Math.max(sample.getMeasuredHeight(),
                    ViewUtils.dpToPx(getActivity(), 1));
            int maxListHeight =
                    (int) (getResources().getDisplayMetrics().heightPixels * 0.6f);
            int listHeight = Math.min(rowHeight * years.length, maxListHeight);
            root.addView(yearList, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, listHeight));

            TextView cancelButton = new TextView(getActivity());
            cancelButton.setText(android.R.string.cancel);
            cancelButton.setTextSize(16);
            cancelButton.setTextColor(android.graphics.Color.BLACK);
            cancelButton.setGravity(android.view.Gravity.END);
            cancelButton.setPadding(0, ViewUtils.dpToPx(getActivity(), 12),
                    side, 0);
            cancelButton.setOnClickListener(v -> dialog.dismiss());
            StyleHelper.applyButtonHighlight(cancelButton);
            root.addView(cancelButton);

            dialog.setContentView(root);
            yearList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view,
                                        int position, long id) {
                    dialog.dismiss();
                    uhc.setYearIndexReversed(position);
                    refreshButtonText(buttonPos);
                    tryConvert(buttonPos);
                }
            });
            dialog.show();
            StyleHelper.applyDialog(dialog);
            // Same width rule as the other dialogs: screen minus the side
            // margin, capped so landscape does not stretch it edge to edge.
            ViewUtils.applyDialogSideMargin(dialog, getActivity(), 60);
            // Open with the active year centered in the list.
            yearList.post(() -> {
                int offset = Math.max(0, (listHeight - rowHeight) / 2);
                yearList.setSelectionFromTop(Math.max(0, selected[0]), offset);
            });
        }
        else
            tryConvert(buttonPos);
    }


    /** Hide plain 1-2dp divider views inside a dialog. */
    private void hideThinDividers(View root, int maxHeightPx) {
        if (!(root instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) root;
        for (int i = group.getChildCount() - 1; i >= 0; i--) {
            View child = group.getChildAt(i);
            if (child instanceof ViewGroup) {
                hideThinDividers(child, maxHeightPx);
            } else if (!(child instanceof ViewGroup)
                    && child.getVisibility() == View.VISIBLE
                    && child.getHeight() > 0 && child.getHeight() <= maxHeightPx) {
                child.setVisibility(View.GONE);
            }
        }
    }

    private void tryConvert(int buttonPos) {
        clearButtonSelection();

        boolean requestConvert = mUnitType.selectUnit(buttonPos);

        Calculator calc = Calculator.getCalculator(getActivity());
        if (requestConvert){
            calc.convertFromTo(mUnitType.getPrevUnit(), mUnitType.getCurrUnit());
            clearButtonSelection();
        }
        else if (mUnitType.isUnitSelected()){
            calc.setSolved(false);
            if (calc.isExpressionEmpty()){
                calc.parseKeyPressed("1");
                calc.setSelection(0, calc.toString().length());
            }
            colorSelectedButton();
        }

        mCallback.updateScreen(true);
    }

    private void colorSelectedButton() {
        if (mUnitType == null)
            return;

        if (mUnitType.isUnitSelected()){
            for (int i = 0; i < mConvButton.size(); i++) {
                if (i != mUnitType.getCurrUnitButtonPos()){
                    refreshButtonText(getResources().getString(R.string.convert_arrow), i);
                }
            }
            setSelectedButtonHighlight(true);
        }
    }

    public void clearButtonSelection() {
        if (mConvButton == null) return;

        for (int i = 0; i < mConvButton.size(); i++) {
            refreshButtonText("", i);
        }

        setSelectedButtonHighlight(false);
    }

    /**
     * Swap the units on two keys and redraw every key afterwards.  The
     * selection highlight belongs to the selected unit's key, and a swap can
     * move that unit to another key (or into the overflow list), so the old
     * highlight has to be cleared before redrawing or the key keeps its
     * accent background while its text turns accent too.
     */
    private void swapUnitAndRefresh(int pos1, int pos2) {
        if (mConvButton == null) return;
        for (Button b : mConvButton) b.setSelected(false);
        mUnitType.swapUnits(pos1, pos2);
        refreshAllButtonsText();
        // The selected unit is no longer on a visible key: drop the selection.
        if (mUnitType.isUnitSelected() && mUnitType.getCurrUnitButtonPos() >= mNumConvButtons) {
            mUnitType.clearUnitSelection();
            clearButtonSelection();
        }
    }


    private void setSelectedButtonHighlight(boolean highlighted) {
        mCallback.setEqualButtonColor(highlighted);
        if (mUnitType.getCurrUnitButtonPos() < mNumConvButtons){
            int currButtonPos = mUnitType.getCurrUnitButtonPos();
            if (currButtonPos == -1)
                return;
            if (currButtonPos >= mConvButton.size())
                return;

            mConvButton.get(currButtonPos).setSelected(highlighted);
        }
    }

    public void onConvertKeyUpdateFinished() {
        refreshAllButtonsText();
    }
}