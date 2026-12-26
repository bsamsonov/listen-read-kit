package io.github.bsamsonov.listenreadkit.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.bsamsonov.listenreadkit.core.BookList;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** The list of books of an app: a header with icons, the folder, the search, a message, the books. Where the books come from is up to the app. */
public final class BookListView extends LinearLayout {
    /** The lines of a book; an empty one takes no room. */
    public record Row(String title, String details, String state, boolean current) {}

    private final LinearLayout header;
    private final View sortButton;
    private final ImageButton clear;
    private final LinearLayout folderRow;
    private final TextView folder, folderAction, message;
    private final FrameLayout searchRow;
    private final EditText search;
    private final ListView list;
    private final Rows adapter = new Rows();
    private List<Row> rows = List.of();
    private String folderText = "", folderNote = "";
    private List<BookList.Sort> offered = List.of();
    private BookList.Sort selected;
    private Consumer<BookList.Sort> sortChanged;
    private boolean searchable = true;
    private Runnable queryChanged = () -> {};
    private PopupWindow menu;

    /** back may be null: no arrow. */
    public BookListView(Context c, int title, Runnable back) {
        super(c);
        setOrientation(VERTICAL);
        setBackgroundColor(c.getColor(R.color.kit_background));
        // The search must not take the focus, and the keyboard with it, when the screen opens.
        setFocusableInTouchMode(true);
        header = Ui.header(c, title, back);
        header.setPaddingRelative(header.getPaddingStart(), 0, dp(4), 0);
        addView(header, MATCH_PARENT, WRAP_CONTENT);
        sortButton = addAction(R.drawable.kit_ic_sort, R.string.kit_sort_new, this::showMenu);
        sortButton.setVisibility(GONE);

        folder = label(14, R.color.kit_muted);
        folder.setPadding(0, 0, 0, 0);
        folder.setGravity(Gravity.CENTER_VERTICAL);
        folder.setCompoundDrawablePadding(dp(12));
        folder.setCompoundDrawableTintList(ColorStateList.valueOf(c.getColor(R.color.kit_muted)));
        folderAction = label(16, R.color.kit_accent);
        folderAction.setTypeface(Typeface.DEFAULT_BOLD);
        folderAction.setMaxWidth(dp(150));   // in a large font its words go one under another
        folderAction.setTextAlignment(TEXT_ALIGNMENT_VIEW_END);
        folderAction.setVisibility(GONE);
        folderRow = new LinearLayout(c);
        folderRow.setGravity(Gravity.CENTER_VERTICAL);
        folderRow.addView(folder, new LayoutParams(0, WRAP_CONTENT, 1));
        LayoutParams actionPlace = new LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        actionPlace.setMarginStart(dp(12));
        folderRow.addView(folderAction, actionPlace);
        addView(folderRow, MATCH_PARENT, WRAP_CONTENT);

        search = new EditText(c);
        search.setTextSize(16);
        search.setSingleLine(true);
        search.setHint(R.string.kit_search_books);
        search.setContentDescription(c.getText(R.string.kit_search_books));
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        // The list is filtered while typing: the Search key only takes the keyboard off it.
        search.setOnEditorActionListener((view, action, event) -> {
            c.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(view.getWindowToken(), 0);
            return true;
        });
        search.setTextColor(c.getColor(R.color.kit_text));
        search.setHintTextColor(c.getColor(R.color.kit_muted));
        search.setBackgroundTintList(ColorStateList.valueOf(c.getColor(R.color.kit_accent)));
        search.setMinimumHeight(dp(52));
        search.setPaddingRelative(search.getPaddingStart(), search.getPaddingTop(), dp(48), search.getPaddingBottom());
        clear = Ui.iconButton(c, R.drawable.kit_ic_clear, R.string.kit_clear);
        clear.setVisibility(GONE);
        clear.setOnClickListener(v -> search.setText(""));
        searchRow = new FrameLayout(c);
        searchRow.addView(search, MATCH_PARENT, WRAP_CONTENT);
        searchRow.addView(clear, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END | Gravity.CENTER_VERTICAL));
        LayoutParams searchParams = new LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        searchParams.setMargins(dp(12), 0, dp(12), 0);
        addView(searchRow, searchParams);

        message = label(14, R.color.kit_muted);
        message.setPadding(dp(16), dp(8), dp(16), dp(8));
        message.setVisibility(GONE);
        addView(message, MATCH_PARENT, WRAP_CONTENT);

        list = new ListView(c);
        list.setAdapter(adapter);
        Ui.scrollbar(list, c.getColor(R.color.kit_text));
        list.setDivider(new ColorDrawable(c.getColor(R.color.kit_divider)));
        list.setDividerHeight(dp(1));
        // Not the color of the current book: a row under the finger or the keyboard focus must not look like it.
        list.setSelector(new ColorDrawable(c.getColor(R.color.kit_divider)));
        addView(list, new LayoutParams(MATCH_PARENT, 0, 1));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                clear.setVisibility(s.length() == 0 ? GONE : VISIBLE);
                queryChanged.run();
                list.setSelection(0);
            }
        });
        requestFocus();
    }

    /** An icon at the end of the header, 56 dp wide. */
    public View addAction(int icon, int description, Runnable action) {
        ImageButton button = Ui.iconButton(getContext(), icon, description);
        button.setOnClickListener(v -> action.run());
        header.addView(button, dp(56), dp(56));
        return button;
    }

    /** Offers these orders in a menu behind an icon; changed gets another one chosen there. */
    public void setSort(List<BookList.Sort> offered, BookList.Sort selected, Consumer<BookList.Sort> changed) {
        this.offered = List.copyOf(offered);
        this.selected = selected;
        sortChanged = changed;
        showSort();
    }

    /** The order in effect is shown after the folder, or alone without it; the note goes under them. Either may be empty. */
    public void setFolder(String text, String note) {
        folderText = text;
        folderNote = note;
        showSort();
    }

    /** While there is a folder, its line is a row to tap: an icon, the folder, the order under it and this label. */
    public void setFolderAction(int label, Runnable action) {
        folderAction.setText(label);
        folderRow.setOnClickListener(v -> action.run());
        showSort();
    }

    /** Empty hides it. */
    public void setMessage(CharSequence text) {
        message.setText(text);
        message.setVisibility(text.length() == 0 ? GONE : VISIBLE);
    }

    /** No books: neither the search nor the sort button. */
    public void setSearchable(boolean on) {
        searchable = on;
        searchRow.setVisibility(on ? VISIBLE : GONE);
        showSort();
    }

    public String query() { return search.getText().toString(); }

    public void onQuery(Runnable changed) { queryChanged = changed; }

    public void setRows(List<Row> rows) {
        this.rows = List.copyOf(rows);
        adapter.notifyDataSetChanged();
    }

    /** Gets the number of the row. */
    public void onOpen(IntConsumer open) {
        list.setOnItemClickListener((parent, view, position, id) -> {
            if (position < rows.size()) open.accept(position);
        });
    }

    public void addAboveList(View view, LayoutParams params) { addView(view, indexOfChild(list), params); }

    @Override protected void onDetachedFromWindow() {
        if (menu != null) menu.dismiss();
        super.onDetachedFromWindow();
    }

    private void showSort() {
        boolean shown = searchable && selected != null;
        sortButton.setVisibility(shown ? VISIBLE : GONE);
        boolean tappable = folderAction.length() > 0 && !folderText.isEmpty();
        folderRow.setClickable(tappable);
        folderRow.setMinimumHeight(tappable ? dp(56) : 0);
        folderRow.setPadding(dp(16), dp(8), dp(16), tappable ? dp(8) : 0);
        TypedValue ripple = new TypedValue();
        getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
        folderRow.setBackgroundResource(tappable ? ripple.resourceId : 0);
        folder.setTextAlignment(tappable ? TEXT_ALIGNMENT_VIEW_START : TEXT_ALIGNMENT_GRAVITY);
        folderAction.setVisibility(tappable ? VISIBLE : GONE);
        folder.setCompoundDrawablesRelativeWithIntrinsicBounds(tappable ? R.drawable.kit_ic_folder : 0, 0, 0, 0);
        String text = folderText;
        if (shown) {
            String order = getContext().getString(label(selected));
            String description = getContext().getString(R.string.kit_sort, order);
            sortButton.setContentDescription(description);
            sortButton.setTooltipText(description);
            text = text.isEmpty() ? description : text + (tappable ? "\n" : " · ") + order;
        }
        folder.setText(text.isEmpty() || folderNote.isEmpty() ? text + folderNote : text + "\n" + folderNote);
    }

    private static int label(BookList.Sort sort) {
        return switch (sort) {
            case NEW -> R.string.kit_sort_new;
            case OPENED -> R.string.kit_sort_opened;
            case TITLE -> R.string.kit_sort_title;
            case AUTHOR -> R.string.kit_sort_author;
            case FOLDER -> R.string.kit_sort_folder;
            case ADDED -> R.string.kit_sort_added;
        };
    }

    private void showMenu() {
        Context c = getContext();
        RadioGroup group = new RadioGroup(c);
        PopupWindow popup = new PopupWindow(c);
        TypedValue indicator = new TypedValue();
        c.getTheme().resolveAttribute(android.R.attr.listChoiceIndicatorSingle, indicator, true);
        for (BookList.Sort sort : offered) {
            RadioButton item = new RadioButton(c);
            item.setId(View.generateViewId());
            item.setText(label(sort));
            item.setTextSize(18);
            item.setTextColor(c.getColor(R.color.kit_text));
            item.setMinHeight(dp(56));
            item.setPadding(dp(16), dp(8), dp(16), dp(8));
            // The mark goes after the text.
            Drawable mark = c.getDrawable(indicator.resourceId);
            item.setButtonDrawable(null);
            item.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, mark, null);
            item.setCompoundDrawablePadding(dp(16));
            item.setCompoundDrawableTintList(ColorStateList.valueOf(c.getColor(R.color.kit_accent)));
            item.setOnClickListener(v -> {
                popup.dismiss();
                if (sort == selected) return;
                selected = sort;
                showSort();
                sortChanged.accept(sort);
                list.setSelection(0);
            });
            group.addView(item, new RadioGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
            if (sort == selected) group.check(item.getId());
        }
        ScrollView scroll = new ScrollView(c);
        scroll.addView(group);
        scroll.setClipToOutline(true);
        scroll.setBackground(Ui.rounded(c, R.color.kit_surface, 12));
        // In the width it can have: a label that wraps on a narrow screen makes the menu higher.
        scroll.measure(MeasureSpec.makeMeasureSpec(getWidth(), MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        popup.setContentView(scroll);
        popup.setBackgroundDrawable(Ui.rounded(c, R.color.kit_surface, 12));
        popup.setElevation(dp(8));
        popup.setFocusable(true);
        popup.setWidth(scroll.getMeasuredWidth());
        popup.setHeight(Math.min(scroll.getMeasuredHeight(), popup.getMaxAvailableHeight(header)));
        popup.showAsDropDown(header, 0, 0, Gravity.END);
        menu = popup;
    }

    private int dp(int n) { return Ui.dp(getContext(), n); }

    private TextView label(int sp, int color) {
        TextView view = new TextView(getContext());
        view.setTextSize(sp);
        view.setTextColor(getContext().getColor(color));
        return view;
    }

    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Row getItem(int position) { return rows.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override public View getView(int position, View recycled, ViewGroup parent) {
            BookRow view = recycled == null ? new BookRow() : (BookRow) recycled;
            Row row = getItem(position);
            view.setBackgroundColor(row.current() ? getContext().getColor(R.color.kit_selected) : 0);
            show(view.title, row.title());
            view.title.setTypeface(row.current() ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            show(view.details, row.details());
            show(view.state, row.state());
            return view;
        }

        private void show(TextView view, String text) {
            view.setText(text);
            view.setVisibility(text.isEmpty() ? GONE : VISIBLE);
        }
    }

    /** Title, then details in a quieter color, then what is known of reading it. */
    private final class BookRow extends LinearLayout {
        final TextView title, details, state;

        BookRow() {
            super(BookListView.this.getContext());
            setOrientation(VERTICAL);
            int side = Ui.dp(getContext(), 16), vertical = Ui.dp(getContext(), 12);
            setPadding(side, vertical, side, vertical);
            setMinimumHeight(Ui.dp(getContext(), 72));
            title = line(19, R.color.kit_text, 3, 0);
            details = line(15, R.color.kit_muted, 3, 3);
            state = line(14, R.color.kit_accent, 2, 3);
        }

        private TextView line(int sp, int color, int lines, int top) {
            TextView view = label(sp, color);
            view.setMaxLines(lines);
            view.setEllipsize(TextUtils.TruncateAt.END);
            LayoutParams params = new LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            params.topMargin = Ui.dp(getContext(), top);
            addView(view, params);
            return view;
        }
    }
}
