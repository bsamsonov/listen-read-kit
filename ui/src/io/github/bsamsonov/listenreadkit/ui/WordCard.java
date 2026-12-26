package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.anki.AnkiDroid;
import io.github.bsamsonov.listenreadkit.core.AnkiResult;
import io.github.bsamsonov.listenreadkit.core.Card;
import io.github.bsamsonov.listenreadkit.core.CardTranslations;
import io.github.bsamsonov.listenreadkit.core.CopiedTranslation;
import io.github.bsamsonov.listenreadkit.core.DownloadsCopy;
import io.github.bsamsonov.listenreadkit.core.EntryOrder;
import io.github.bsamsonov.listenreadkit.core.OwnTranslations;
import io.github.bsamsonov.listenreadkit.core.SaveTrouble;
import io.github.bsamsonov.listenreadkit.core.SenseGroups;
import io.github.bsamsonov.listenreadkit.core.SenseHint;
import io.github.bsamsonov.listenreadkit.core.TargetLang;
import io.github.bsamsonov.listenreadkit.core.Trace;
import io.github.bsamsonov.listenreadkit.core.TranslationEdit;
import io.github.bsamsonov.listenreadkit.core.UnsavedTranslations;
import io.github.bsamsonov.listenreadkit.core.WordActions;
import io.github.bsamsonov.listenreadkit.core.WordDict;
import io.github.bsamsonov.listenreadkit.core.WordParts;
import io.github.bsamsonov.listenreadkit.core.Words;
import io.github.bsamsonov.listenreadkit.core.WordsTsv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.UnaryOperator;

/**
 * The lower half of the screen: senses of the tapped word, marked in the text above. The chosen senses (the first one unless
 * the owner taps others) go to Anki and to words.tsv. Main thread only; the dictionary and saving work on their own threads.
 */
public final class WordCard extends LinearLayout {
    public static final int REQ_ANKI = 3;
    public static final String PREFS = "settings";
    public static final String PREF_DECK = "deck";
    /** The translation row (56 dp) and its gap above the save and close row. */
    public static final int TRANSLATION_BAR_HEIGHT = 64;
    private static final String TAG = "ListenReadKit";
    private static final String PREF_OWN_COPIES = "own_translation_copies";
    private static final String TRANSLATOR = "com.google.android.apps.translate";
    private static final String CHATGPT = "com.openai.chatgpt";
    /** {@code ClipDescription.EXTRA_IS_SENSITIVE} of Android 13; password managers set it on earlier versions too. */
    private static final String SENSITIVE = "android.content.extra.IS_SENSITIVE";

    /** What one app differs in; {@link #builder()} requires every value except ownExportName, modelNames and saveIsMain. */
    public static final class Config {
        private final String defaultDeck, modelName, tags, exportName, ownExportName;
        private final UnaryOperator<String> modelNames;
        private final int closeLabel;
        private final boolean saveIsMain;

        private Config(Builder b) {
            defaultDeck = required(b.defaultDeck, "defaultDeck");
            modelName = required(b.modelName, "modelName");
            tags = required(b.tags, "tags");
            exportName = required(b.exportName, "exportName");
            ownExportName = b.ownExportName;
            modelNames = b.modelNames;
            if (b.closeLabel == 0) throw new IllegalStateException("WordCard.Config: closeLabel is not set");
            closeLabel = b.closeLabel;
            saveIsMain = b.saveIsMain;
        }

        private static String required(String value, String name) {
            if (value == null) throw new IllegalStateException("WordCard.Config: " + name + " is not set");
            return value;
        }

        public static Builder builder() { return new Builder(); }

        public String defaultDeck() { return defaultDeck; }
        public String modelName() { return modelName; }
        /** The Anki note type for the translation language, a code such as "uk". */
        public String modelName(String lang) {
            String own = modelNames == null ? null : modelNames.apply(lang);
            return own == null ? TargetLang.model(modelName, lang) : own;
        }
        public String tags() { return tags; }
        public String exportName() { return exportName; }
        public String ownExportName() { return ownExportName; }
        public int closeLabel() { return closeLabel; }
        public boolean saveIsMain() { return saveIsMain; }

        public static final class Builder {
            private String defaultDeck, modelName, tags, exportName, ownExportName;
            private UnaryOperator<String> modelNames;
            private int closeLabel;
            private boolean saveIsMain;

            private Builder() {}

            /** The Anki deck until the user names another. */
            public Builder defaultDeck(String value) { defaultDeck = value; return this; }
            /** The Anki note type of Russian; other languages add their name to it. */
            public Builder modelName(String value) { modelName = value; return this; }
            /**
             * Optional, for an app whose readers have note types with other names already: the name for the code of a translation
             * language, null for the usual one. Two languages must not share a name. It is called on worker threads, perhaps two at
             * once, and must always give the same name for a language: a function without state, which does not throw.
             */
            public Builder modelNames(UnaryOperator<String> byLang) { modelNames = byLang; return this; }
            /** Anki tags, separated by spaces. */
            public Builder tags(String value) { tags = value; return this; }
            /** The name of the copy of words.tsv in Downloads. */
            public Builder exportName(String value) { exportName = value; return this; }
            /** The optional name of the copy of own_translations.tsv in Downloads. */
            public Builder ownExportName(String value) { ownExportName = value; return this; }
            /** The string resource of the button that closes the card. */
            public Builder closeLabel(int value) { closeLabel = value; return this; }
            /**
             * Optional: true makes the button that saves the word the filled and wide one instead of the button that closes the
             * card. When no translation has been found, in the dictionary or by the source, only the translate button is filled.
             */
            public Builder saveIsMain(boolean value) { saveIsMain = value; return this; }

            public Config build() { return new Config(this); }
        }
    }

    /** The key in {@link #PREFS} of the deck for the translation language chosen now. */
    public static String deckKey(Context c) { return TargetLang.deckKey(Dicts.current(c)); }

    /** One for the process: the dictionary file must not be unpacked by two threads. */
    static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static Dicts.Opened dict;   // worker only
    /** Apart from the lookups: a slow AnkiDroid must not hold up the dictionary. One thread keeps the order of saves. */
    private static final ExecutorService SAVER = Executors.newSingleThreadExecutor();
    /** One for all cards of the app: the next screen shows what this one could not write. */
    private static final UnsavedTranslations UNSAVED = new UnsavedTranslations();

    private final Activity activity;
    /** An open card stays as it was made when the theme changes under it: rows built later must match the others. */
    private final Palette colors;
    private final Config config;
    private final TranslationSource translationSource;
    private final Runnable onClosed;
    private final Handler main = new Handler(Looper.getMainLooper());
    /** For the bar at the bottom of the screen, shown together with the card; height is WRAP_CONTENT. */
    public final LinearLayout buttons;
    private final TextView title;
    private final ImageButton pencil;
    private final LinearLayout senses;
    private final ScrollView scroll;
    private final Button add;
    private final Button translateWord;
    /** The row of the translate buttons. */
    private final View translationBar;
    /** To save the word and to close the card; while the translation is edited, Cancel and Done are here instead. */
    private final View cardActions, editActions;
    private final EditText own;
    private final FrameLayout ownRow;
    private final ImageButton clearOwn;
    private final LinearLayout ownActions;
    private final Button deleteOwn;

    private volatile Words words;
    private TranslationSource.Lookup lookup;
    private int lookupId, translationId;
    private String sentence = "";
    private String lang = TargetLang.BUILT_IN;
    private int cardId;
    private String source = "";
    /** Chosen senses and the headword they belong to. */
    private final List<WordDict.Sense> chosen = new ArrayList<>();
    private WordDict.Entry entry;
    /** The reader has tapped a sense of this card. */
    private boolean manuallyChosen;
    private boolean ankiAvailable, fileOnly;
    /** The word has been saved; a late translation must not replace the card. */
    private boolean saved;
    private int saving;
    /** A selected phrase without a translation cannot be saved. */
    private boolean unknownPhrase;
    private boolean dictionaryPending;
    private List<WordDict.Entry> dictionaryEntries = Collections.emptyList();
    private String dictionaryError;
    /** Of a word the dictionary lacks; empty if there are none. */
    private List<WordParts.Part> parts = Collections.emptyList();
    /** The rows are parts or doubtful translations: a word can be saved without any of them. */
    private boolean showsParts;
    private final List<WordDict.Entry> ownEntries = new ArrayList<>();
    private final Set<WordDict.Sense> correctedSenses = new HashSet<>();
    private int topOwnCount;
    private AlertDialog deleteDialog;
    private TranslationEdit edit;
    /** The same edit for the file. */
    private UnsavedTranslations.Edit storedEdit;
    /** The own translation the edit may replace, null if there is none. */
    private WordDict.Entry ownBeforeEdit;
    private boolean correctedBeforeEdit;
    private boolean editsRows, saveBeforeEdit;
    private int scrollBeforeEdit;
    /** When ChatGPT was asked about this card, or the time of the last text looked at since; 0 if it was not asked. */
    private long askedChatGpt;
    private boolean insertsCopied;
    /** The translation from ChatGPT, while it can be undone. */
    private Copied copied;
    private View undo;
    private TranslationSource.Result pendingSupplement;
    private TranslationSource.Result shownSupplement;
    /** The answer from the network which is all the card has. */
    private TranslationSource.Result shownOnline;
    /** The supplementary entry shown above the dictionary entries, null if there is none. */
    private WordDict.Entry supplementEntry;
    private LinearLayout supplementSection;
    private final Map<WordDict.Sense, View> rows = new LinkedHashMap<>();

    public WordCard(Activity activity, Runnable onClosed, Config config) {
        this(activity, onClosed, config, null);
    }

    /** The source is optional and belongs to this card for the lifetime of its activity. */
    public WordCard(Activity activity, Runnable onClosed, Config config, TranslationSource translationSource) {
        super(activity);
        this.translationSource = translationSource;
        this.activity = activity;
        colors = new Palette(activity);
        this.config = config;
        this.onClosed = onClosed;
        setOrientation(VERTICAL);
        setPadding(dp(20), dp(4), dp(8), 0);
        android.graphics.drawable.GradientDrawable back = Ui.filled(activity, colors.surface, 0);
        float r = dp(20);
        back.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        setBackground(back);
        setElevation(dp(12));
        setClickable(true);   // taps between the rows must not reach the text below
        setFocusableInTouchMode(true);   // an empty translation field does not take focus on its own
        setDefaultFocusHighlightEnabled(false);   // focus comes here when the field gives it up
        setVisibility(GONE);

        LinearLayout heading = new LinearLayout(activity);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setMinimumHeight(dp(48));   // the title stays in its place without the pencil
        title = text(20);
        heading.addView(title, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        pencil = Ui.iconButton(activity, R.drawable.kit_ic_edit, R.string.kit_own_edit, colors, colors.accent);
        pencil.setVisibility(GONE);
        pencil.setOnClickListener(v -> { Ui.buzz(v); openOwnTranslation(true); });
        LayoutParams icon = new LayoutParams(dp(48), dp(48));
        icon.gravity = Gravity.TOP;
        heading.addView(pencil, icon);
        addView(heading);

        own = ownField();
        clearOwn = Ui.iconButton(activity, R.drawable.kit_ic_clear, R.string.kit_clear, colors, colors.accent);
        clearOwn.setOnClickListener(v -> own.setText(""));
        ownRow = new FrameLayout(activity);
        ownRow.setVisibility(GONE);
        ownRow.addView(own, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ownRow.addView(clearOwn, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END | Gravity.CENTER_VERTICAL));
        LayoutParams fieldRow = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fieldRow.setMargins(0, dp(4), dp(12), dp(4));
        addView(ownRow, fieldRow);

        senses = new LinearLayout(activity);
        senses.setOrientation(VERTICAL);
        ownActions = new LinearLayout(activity);
        ownActions.setVisibility(GONE);
        LayoutParams copy = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        copy.setMarginEnd(dp(8));
        ownActions.addView(ownButton(R.string.kit_copy, this::copyOwnTranslation), copy);
        deleteOwn = ownButton(R.string.kit_own_delete, this::confirmDelete);
        ownActions.addView(deleteOwn, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(VERTICAL);
        content.addView(senses);
        content.addView(ownActions);
        scroll = new ScrollView(activity);
        scroll.setScrollbarFadingEnabled(false);   // there is more below
        Ui.scrollbar(scroll, colors.text);
        scroll.setPadding(0, 0, dp(12), 0);
        scroll.addView(content);
        addView(scroll, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        buttons = new LinearLayout(activity);
        buttons.setOrientation(VERTICAL);
        buttons.setVisibility(GONE);
        LinearLayout translation = new LinearLayout(activity);
        translateWord = new FitButton(activity, 1);
        translateWord.setOnClickListener(v -> {
            if (words == null) return;
            requestTranslation(words.word(), words.isPhrase() ? TranslationSource.Kind.PHRASE : TranslationSource.Kind.WORD);
        });
        LayoutParams first = new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
        first.setMarginEnd(dp(8));
        translation.addView(translateWord, first);
        Button translateSentence = new FitButton(activity, 1);
        styleTranslate(translateSentence, Ui.OUTLINE);
        translateSentence.setText(R.string.kit_translate_sentence);
        translateSentence.setOnClickListener(v -> requestTranslation(sentence, TranslationSource.Kind.SENTENCE));
        LayoutParams second = new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f);   // the longest word is here
        second.setMarginEnd(dp(8));
        translation.addView(translateSentence, second);
        Button chatGpt = new FitButton(activity, 1 / 3f);
        Ui.style(chatGpt, Ui.OUTLINE, colors);
        chatGpt.setText(R.string.kit_ask_chatgpt);
        chatGpt.setOnClickListener(v -> askChatGpt());
        chatGpt.setPadding(dp(12), 0, dp(12), 0);
        // As wide as its short label, up to a third of the row; the translate buttons share the rest.
        translation.addView(chatGpt, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LayoutParams translationRow = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        translationRow.bottomMargin = dp(TRANSLATION_BAR_HEIGHT - 56);
        buttons.addView(translation, translationRow);
        translationBar = translation;

        LinearLayout actions = new LinearLayout(activity);
        boolean saveIsMain = config.saveIsMain();
        add = Ui.bigButton(activity, saveIsMain, colors);
        fitOneLine(add);
        add.setOnClickListener(v -> { Ui.buzz(v); add(); });
        LayoutParams third = new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, saveIsMain ? 2 : 1);
        third.setMarginEnd(dp(12));
        actions.addView(add, third);
        Button close = Ui.bigButton(activity, !saveIsMain, colors);
        close.setText(config.closeLabel());
        fitOneLine(close);
        close.setOnClickListener(v -> { Ui.buzz(v); close(); });
        actions.addView(close, new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, saveIsMain ? 1 : 2));
        buttons.addView(actions, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(Ui.BIG)));
        cardActions = actions;

        LinearLayout editing = new LinearLayout(activity);
        LayoutParams left = new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
        left.setMarginEnd(dp(12));
        editing.addView(editButton(R.string.kit_dict_cancel, false, this::cancelEdit), left);
        editing.addView(editButton(R.string.kit_own_done, true, this::leaveField),
                new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        editing.setVisibility(GONE);
        buttons.addView(editing, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(Ui.BIG)));
        editActions = editing;
    }

    private Button editButton(int label, boolean main, Runnable action) {
        Button b = Ui.bigButton(activity, main, colors);
        b.setText(label);
        fitOneLine(b);
        b.setOnClickListener(v -> { Ui.buzz(v); action.run(); });
        return b;
    }

    /** With a large system font the label becomes smaller; it does not lose its second word. */
    private static void fitOneLine(Button b) {
        b.setAutoSizeTextTypeUniformWithConfiguration(8, 20, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
    }

    private EditText ownField() {
        EditText field = new EditText(activity);
        field.setTextSize(20);
        field.setTextColor(colors.text);
        field.setHintTextColor(colors.muted);
        field.setHint(R.string.kit_translation_hint);
        field.setMinHeight(dp(56));
        // One line of text which wraps, with Done on the keyboard
        field.setInputType(InputType.TYPE_CLASS_TEXT);
        field.setHorizontallyScrolling(false);
        field.setMaxLines(3);
        field.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        field.setOnFocusChangeListener((v, focused) -> {
            updateActions();
            requestLayout();
        });
        field.setOnEditorActionListener((v, action, event) -> {
            leaveField();
            return true;
        });
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { ownChanged(); }
        });
        return field;
    }

    private boolean typing() { return edit != null; }

    /** Empty while the field is closed. */
    private String ownText() { return typing() ? WordActions.ownTranslation(own.getText().toString()) : ""; }

    private void updatePencil() {
        boolean visible = !typing() && !dictionaryPending && lookup == null && (!rows.isEmpty() || showsParts);
        pencil.setVisibility(visible ? VISIBLE : GONE);
    }

    private void openOwnTranslation(boolean focus) {
        scrollBeforeEdit = scroll.getScrollY();
        saveBeforeEdit = add.isEnabled();
        editsRows = focus;
        TranslationEdit opened = new TranslationEdit(words.word(), chosen.isEmpty() ? null : entry,
                chosen, dictionaryEntries, ownEntries, parts);
        edit = opened;
        storedEdit = new UnsavedTranslations.Edit();
        ownBeforeEdit = CardTranslations.find(opened.word(), ownEntries);
        correctedBeforeEdit = ownBeforeEdit != null && correctedSenses.containsAll(ownBeforeEdit.senses);
        GradientDrawable background = Ui.filled(activity, focus ? colors.selected : 0, 10);
        if (!focus) background.setStroke(dp(1), colors.accent, dp(4), dp(3));
        own.setBackground(background);
        own.setPaddingRelative(dp(12), dp(8), dp(48), dp(8));
        ownRow.setVisibility(VISIBLE);
        own.setText(opened.initial());
        own.setSelection(own.length());
        ownChanged();
        updateDelete();
        updatePencil();
        if (!focus) return;
        senses.setVisibility(GONE);
        ownActions.setVisibility(VISIBLE);
        scroll.scrollTo(0, 0);
        own.requestFocus();
        own.post(() -> {
            if (edit == opened && own.hasFocus()) keyboard().showSoftInput(own, InputMethodManager.SHOW_IMPLICIT);
        });
    }

    private void ownChanged() {
        if (!typing()) return;
        clearOwn.setVisibility(own.length() == 0 ? GONE : VISIBLE);
        updateActions();
        updateSave();
    }

    /** An empty field nobody has touched is no edit. */
    private boolean editing() {
        return typing() && (editsRows || own.hasFocus() || own.length() != 0 || edit.written() != null);
    }

    /** While the translation is edited, only what belongs to the edit is on the screen. */
    private void updateActions() {
        boolean editing = editing();
        translationBar.setVisibility(editing ? GONE : VISIBLE);
        cardActions.setVisibility(editing ? GONE : VISIBLE);
        editActions.setVisibility(editing ? VISIBLE : GONE);
    }

    private void updateDelete() {
        deleteOwn.setVisibility(CardTranslations.find(edit.word(), ownEntries) == null ? INVISIBLE : VISIBLE);   // Copy stays in its place
    }

    private boolean hasEditedText() {
        // A write during onStop leaves the field open and the old selection in place.
        return typing() && (edit.written() != null || edit.isChanged(ownText()));
    }

    private void updateSave() {
        boolean changed = hasEditedText();
        boolean translated = changed && !ownText().isEmpty();
        add.setText(saveLabel(fileOnly && !translated));
        if (typing()) add.setEnabled(changed ? translated : saveBeforeEdit);
    }

    private void copyOwnTranslation() {
        askedChatGpt = 0;
        String copied = edit.copied(ownText());
        activity.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(edit.word(), copied));
        if (Build.VERSION.SDK_INT <= 32) Toast.makeText(activity, R.string.kit_copied, Toast.LENGTH_SHORT).show();
    }

    /** Keep the new entry visible even if the file cannot take it yet. */
    private void storeOwnTranslation() {
        if (!typing()) return;
        String text = edit.store(ownText());
        if (text == null) return;
        askedChatGpt = 0;
        forgetCopied();
        String word = edit.word(), target = lang;
        WordDict.Entry previous = CardTranslations.find(word, ownEntries);
        forgetOwn(previous);
        WordDict.Sense sense = new WordDict.Sense("", "", text);
        ownEntries.add(new WordDict.Entry(word, List.of(sense)));
        if (edit.corrects() || previous != null) correctedSenses.add(sense);
        updateDelete();

        UnsavedTranslations.Edit stored = storedEdit;
        Context app = activity.getApplicationContext();
        WORKER.execute(() -> {
            try {
                OwnTranslations own = new OwnTranslations(ownFile(app));
                if (UNSAVED.put(own, word, target, text, LocalDate.now(), stored).changed()) exportOwn(app);
            } catch (IOException | RuntimeException e) {
                ownFailed(app, e);
            }
        });
    }

    private void forgetOwn(WordDict.Entry previous) {
        if (previous == null) return;
        ownEntries.remove(previous);
        correctedSenses.removeAll(previous.senses);
    }

    /** For the host's back button, before it closes the card: leaves the field and returns true if there is something to return to. */
    public boolean onBack() {
        if (!isOpen() || !editing()) return false;
        leaveField();
        return true;
    }

    /** The card becomes what it was before the edit; Done, Back and the other ways out keep what was typed. */
    private void cancelEdit() {
        if (!typing()) return;
        boolean rowsEdited = editsRows;
        if (edit.written() != null) takeBack(edit.word(), ownBeforeEdit, correctedBeforeEdit, storedEdit);
        closeField();
        if (rowsEdited) {
            int y = scrollBeforeEdit;
            afterLayout(() -> scroll.scrollTo(0, y));
        } else openOwnTranslation(false);
    }

    /** For a text which is already in the file: the app has been left during the edit, or the text came from ChatGPT. */
    private void takeBack(String word, WordDict.Entry before, boolean corrected, UnsavedTranslations.Edit stored) {
        forgetOwn(CardTranslations.find(word, ownEntries));
        if (before != null) {
            ownEntries.add(before);
            if (corrected) correctedSenses.addAll(before.senses);
        }
        Context app = activity.getApplicationContext();
        WORKER.execute(() -> {
            try {
                if (UNSAVED.cancel(new OwnTranslations(ownFile(app)), stored)) exportOwn(app);
            } catch (IOException | RuntimeException e) {
                ownFailed(app, e);
            }
        });
    }

    private void leaveField() {
        if (!typing()) return;
        storeOwnTranslation();
        WordDict.Entry written = edit.written() == null ? null : CardTranslations.find(edit.word(), ownEntries);
        if (written == null && !editsRows) {
            own.setText("");   // only spaces are no translation
            hideKeyboard();
            return;
        }
        closeField();
        if (written == null) {
            int y = scrollBeforeEdit;
            afterLayout(() -> scroll.scrollTo(0, y));
        } else {
            pendingSupplement = shownSupplement;
            resetEntries();
            saved = false;
            show(dictionaryEntries, dictionaryError, false, written);
            View row = rows.get(written.senses.get(0));
            afterLayout(() -> reveal(row));
        }
    }

    // ---------------------------------------------------------------- the translation copied in ChatGPT

    /**
     * Whether the short translation the reader copies in ChatGPT comes to the card by itself. Off at first: the card then never
     * looks at the clipboard. Turned off, it forgets a tap on ChatGPT made before.
     */
    public void setInsertsCopied(boolean on) {
        insertsCopied = on;
        if (!on) askedChatGpt = 0;
    }

    /** What Undo needs: the entry made of the copied text; the own translation, the choice and the answer from the network before it. */
    private record Copied(WordDict.Entry made, UnsavedTranslations.Edit stored, WordDict.Entry before, boolean corrected,
            WordDict.Entry entry, List<WordDict.Sense> chosen, TranslationSource.Result online, boolean notFound) {}

    /** Only an app with the focus may look at the clipboard: when the reader is back, {@code onStart} is too early. */
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) takeCopied();
    }

    private void takeCopied() {
        if (askedChatGpt == 0 || !isOpen() || dictionaryPending || lookup != null || editing()) return;
        ClipboardManager clipboard = activity.getSystemService(ClipboardManager.class);
        if (!mayBeCopied(clipboard.getPrimaryClipDescription())) return;
        ClipData clip = clipboard.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0 || !mayBeCopied(clip.getDescription())) return;   // it may be another one by now
        askedChatGpt = clip.getDescription().getTimestamp();   // another text is not read twice
        String text = CopiedTranslation.of(clip.getItemAt(0).getText(), words.word(), sentence);
        if (!text.isEmpty()) insertCopied(text);
    }

    private boolean mayBeCopied(ClipDescription about) {
        return about != null && CopiedTranslation.mayBe(askedChatGpt, about.getTimestamp(), about.hasMimeType("text/*"),
                about.getExtras() != null && about.getExtras().getBoolean(SENSITIVE));
    }

    /** As if the reader had typed it into the field with nothing chosen: ChatGPT was asked about the tapped word, not about the chosen entry. */
    private void insertCopied(String text) {
        WordDict.Entry entryBefore = entry;
        List<WordDict.Sense> chosenBefore = List.copyOf(chosen);
        TranslationSource.Result onlineBefore = shownOnline;
        boolean notFoundBefore = showsParts;
        entry = null;
        chosen.clear();
        if (!typing()) openOwnTranslation(false);
        own.setText(text);
        storeOwnTranslation();
        WordDict.Entry made = CardTranslations.find(edit.word(), ownEntries);
        if (!chosenBefore.isEmpty()) correctedSenses.addAll(made.senses);
        copied = new Copied(made, storedEdit, ownBeforeEdit, correctedBeforeEdit, entryBefore, chosenBefore, onlineBefore, notFoundBefore);
        leaveField();
    }

    private void undoCopied() {
        Copied undone = copied;
        if (undone == null) return;
        forgetCopied();
        takeBack(undone.made().headword, undone.before(), undone.corrected(), undone.stored());
        TranslationSource.Result supplement = shownSupplement, online = undone.online();
        startOver();
        pendingSupplement = supplement;
        if (online == null) show(dictionaryEntries, dictionaryError, false, null);   // the network has been asked already
        else if (undone.notFound()) showNotFound(null, online);
        else showTranslation(online);
        if (!rows.keySet().containsAll(undone.chosen())) return;
        for (WordDict.Sense sense : List.copyOf(chosen)) toggle(entry, sense);
        for (WordDict.Sense sense : undone.chosen()) toggle(undone.entry(), sense);
    }

    private void forgetCopied() {
        copied = null;
        if (undo != null) undo.setVisibility(GONE);
    }

    private View copiedHeading() {
        LinearLayout heading = new LinearLayout(activity);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(attribution(activity.getText(R.string.kit_own_from_chatgpt)),
                new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        undo = ownButton(R.string.kit_undo, this::undoCopied);
        undo.setMinimumWidth(dp(88));
        undo.setPadding(dp(16), 0, dp(16), 0);
        heading.addView(undo, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return heading;
    }

    private static void reveal(View row) {
        row.requestRectangleOnScreen(new Rect(0, 0, row.getWidth(), row.getHeight()), true);
    }

    private void afterLayout(Runnable action) {
        int mine = cardId;
        scroll.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                scroll.getViewTreeObserver().removeOnPreDrawListener(this);
                if (isOpen() && words != null && cardId == mine && !typing()) action.run();
                return true;
            }
        });
    }

    /** Closing the card still keeps what was typed. */
    private void dropOwnTranslation() {
        if (!typing()) return;
        storeOwnTranslation();
        closeField();
    }

    private void closeField() {
        hideKeyboard();
        edit = null;
        ownRow.setVisibility(GONE);
        own.setText("");
        ownActions.setVisibility(GONE);
        senses.setVisibility(VISIBLE);
        updatePencil();
        updateActions();
        add.setEnabled(saveBeforeEdit);
        updateSave();
    }

    private void hideKeyboard() {
        keyboard().hideSoftInputFromWindow(getWindowToken(), 0);
        if (own.hasFocus()) requestFocus();
    }

    private InputMethodManager keyboard() { return activity.getSystemService(InputMethodManager.class); }

    /**
     * For the host's layout, before it measures: {@code low} says that little height is left, as with the keyboard
     * on the screen. While the translation field has focus, true
     * is returned: the host should give the card the room of everything above it.
     */
    public boolean setLowRoom(boolean low) {
        return low && isOpen() && typing() && own.hasFocus();
    }

    /** Filled when the dictionary has nothing. A filled save button turns pale then: one of the two at a time. */
    private void fillTranslate(boolean on) {
        styleTranslate(translateWord, on ? Ui.MAIN : Ui.OUTLINE);
        if (!config.saveIsMain()) return;
        Ui.style(add, on ? Ui.SECOND : Ui.MAIN, colors);
        add.setPadding(0, 0, 0, 0);
    }

    /** Three buttons share the row: the words need the width more than the padding. */
    private void styleTranslate(Button b, int style) {
        Ui.style(b, style, colors);
        b.setPadding(dp(8), 0, dp(8), 0);
    }

    public boolean isOpen() { return getVisibility() == VISIBLE; }

    /** AnkiDroid may be installed or removed while the app runs. */
    private void checkAnki() {
        ankiAvailable = AnkiDroid.isAvailable(activity);
        updateSave();
    }

    private int saveLabel() {
        return saveLabel(fileOnly);
    }

    private int saveLabel(boolean fileOnly) {
        return WordActions.toAnki(ankiAvailable, fileOnly) ? R.string.kit_to_anki : R.string.kit_to_file;
    }

    /** For the host's {@code onStart}: look for AnkiDroid again and resume the translation source. */
    public void onStart() {
        checkAnki();
        if (translationSource != null) translationSource.onStart();
    }

    /** For the host's {@code onStop}: let the translation source release UI-related resources. */
    public void onStop() {
        storeOwnTranslation();
        if (translationSource != null) translationSource.onStop();
    }

    /** For the host's {@code onDestroy}: cancel translations and release the source. */
    public void onDestroy() {
        dismissDelete();
        dropOwnTranslation();
        cancelLookup();
        words = null;
        closeTranslation();
        if (translationSource != null) translationSource.destroy();
    }

    public void close() {
        if (!isOpen()) return;
        dismissDelete();
        cancelLookup();
        closeTranslation();
        dropOwnTranslation();
        words = null;
        pendingSupplement = null;
        setVisibility(GONE);
        buttons.setVisibility(GONE);
        onClosed.run();
    }

    public void open(Words w, String source) {
        dismissDelete();
        cancelLookup();
        closeTranslation();
        dropOwnTranslation();
        int mine = ++cardId;
        words = w;
        lang = Dicts.current(activity);
        this.source = source;
        resetEntries();
        dictionaryPending = true;
        dictionaryEntries = Collections.emptyList();
        dictionaryError = null;
        parts = Collections.emptyList();
        ownEntries.clear();
        correctedSenses.clear();
        pendingSupplement = null;
        askedChatGpt = 0;
        forgetCopied();
        updatePencil();
        unknownPhrase = w.isPhrase();
        fileOnly = false;
        saved = false;
        int[] s = w.sentence();
        sentence = w.text.substring(s[0], s[1]);
        translateWord.setText(w.isPhrase() ? R.string.kit_translate_phrase : R.string.kit_translate_word);
        fillTranslate(false);
        message(activity.getString(R.string.kit_dict_loading));
        checkAnki();
        add.setEnabled(false);
        setVisibility(VISIBLE);
        buttons.setVisibility(VISIBLE);
        Context app = activity.getApplicationContext();
        String target = lang;
        WORKER.execute(() -> {
            List<WordDict.Entry> found = new ArrayList<>();
            List<WordParts.Part> split = Collections.emptyList();
            String error = null, foundLang = target;
            long started = System.nanoTime();
            try {
                Dicts.Opened opened = dict(app);
                foundLang = opened.lang();
                WordDict d = opened.dict();
                for (String e : w.expressions()) for (WordDict.Entry x : d.lookup(e)) addNew(found, x);
                for (WordDict.Entry x : d.lookup(w.word(), w.isName())) addNew(found, x);
                EntryOrder.sort(w, found);
                if (found.isEmpty() && !w.isName() && !w.isPhrase()) split = WordParts.of(d, w.word());
            } catch (IOException | RuntimeException e) {
                Log.e(TAG, "dictionary: " + Trace.of(e));
                error = app.getString(R.string.kit_dict_unread, why(app, e));
            }
            List<WordDict.Entry> ownFound = findOwnTranslations(app, w.word(), found, foundLang);
            Log.d(TAG, "lookup " + (System.nanoTime() - started) / 1000 + " us");
            String failed = error, answered = foundLang;
            List<WordParts.Part> splitFound = split;
            main.post(() -> {
                if (words != w || cardId != mine) return;
                if (answered != null && !answered.equals(lang)) {
                    closeTranslation();
                    pendingSupplement = null;
                    askedChatGpt = 0;   // about the other language
                    lang = answered;
                }
                ownEntries.addAll(ownFound);
                parts = splitFound;
                show(found, failed, true, null);
                takeCopied();   // the reader may be back already
            });
        });
    }

    private List<WordDict.Entry> findOwnTranslations(Context app, String tapped, List<WordDict.Entry> found, String target) {
        OwnTranslations file;
        try {
            file = new OwnTranslations(ownFile(app));
            if (UNSAVED.retry(file, LocalDate.now())) exportOwn(app);
        } catch (RuntimeException e) {
            Log.e(TAG, "own_translations.tsv: " + Trace.of(e));
            return List.of();
        }
        List<WordDict.Entry> entries = new ArrayList<>();
        for (String word : CardTranslations.words(tapped, found)) {
            try {
                WordDict.Entry own = UNSAVED.find(file, word, target);
                if (own != null) entries.add(own);
            } catch (IOException | RuntimeException e) {
                Log.e(TAG, "own_translations.tsv: " + Trace.of(e));
            }
        }
        return entries;
    }

    /** The word and what has become of it, in one line while it fits. */
    private void message(CharSequence message) {
        String word = words.word();
        // A long selection must not push the message and the senses off the card.
        if (word.length() > 90) word = word.substring(0, 89) + "…";
        SpannableStringBuilder t = new SpannableStringBuilder(word);
        int end = t.length();
        t.setSpan(new StyleSpan(Typeface.BOLD), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        t.setSpan(new ForegroundColorSpan(colors.accent), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (message.length() != 0) {
            t.append("   ").append(message);
            t.setSpan(new RelativeSizeSpan(0.7f), end, t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            t.setSpan(new ForegroundColorSpan(colors.muted), end, t.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        title.setText(t);
    }

    private static void addNew(List<WordDict.Entry> list, WordDict.Entry e) {
        for (WordDict.Entry x : list) if (x.headword.equals(e.headword)) return;
        list.add(e);
    }

    private void resetEntries() {
        senses.removeAllViews();
        rows.clear();
        chosen.clear();
        entry = null;
        supplementEntry = null;
        supplementSection = null;
        shownSupplement = null;
        shownOnline = null;
        topOwnCount = 0;
        manuallyChosen = false;
        showsParts = false;
        scroll.scrollTo(0, 0);
    }

    private void show(List<WordDict.Entry> found, String error, boolean askMissing, WordDict.Entry preferred) {
        dictionaryPending = false;
        dictionaryEntries = found;
        dictionaryError = error;
        TranslationSource.Result supplement = pendingSupplement;
        pendingSupplement = null;
        if (!ownEntries.isEmpty() || !found.isEmpty()) {
            List<WordDict.Entry> ordered = CardTranslations.ordered(words.word(), found, ownEntries);
            addOwnEntries(ordered, 0);
            topOwnCount = senses.getChildCount();
            for (int i = 0; i < found.size(); i++) {
                if (i > 0) addOwnEntries(ordered, i);
                addEntry(senses, found.get(i), i == 0);
            }
            WordDict.Entry selected = preferred != null ? preferred : CardTranslations.first(words.word(), found, ordered);
            if (selected != null && !selected.senses.isEmpty()) toggle(selected, selected.senses.get(0));
            message(error != null ? error : "");
            fillTranslate(false);
            unknownPhrase = false;
            fileOnly = false;
            add.setText(saveLabel());
            add.setEnabled(!chosen.isEmpty());
            if (supplement != null) addSupplement(supplement);
            updatePencil();
            return;
        }
        if (supplement != null) showSupplement(supplement);
        else if (!askMissing || error != null || translationSource == null) showNotFound(error, null);
        else lookupMissing(words);
    }

    private void addOwnEntries(List<WordDict.Entry> ordered, int place) {
        for (WordDict.Entry own : ordered) {
            if (CardTranslations.place(own, words.word(), dictionaryEntries) != place) continue;
            LinearLayout section = new LinearLayout(activity);
            section.setOrientation(VERTICAL);
            boolean fromChatGpt = copied != null && copied.made() == own;
            section.addView(fromChatGpt ? copiedHeading() : attribution(activity.getText(R.string.kit_own_translation)));
            addEntry(section, own, true);
            senses.addView(section);
        }
    }

    private Button ownButton(int label, Runnable action) {
        Button b = new FitButton(activity, 1);
        styleTranslate(b, Ui.OUTLINE);
        b.setText(label);
        b.setMinHeight(dp(48));
        b.setOnClickListener(v -> { Ui.buzz(v); action.run(); });
        return b;
    }

    private void confirmDelete() {
        if (!typing() || deleteDialog != null) return;
        int mine = cardId;
        TranslationEdit confirmed = edit;
        deleteDialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.kit_own_delete_title)
                .setMessage(R.string.kit_own_anki_unchanged)
                .setNegativeButton(R.string.kit_dict_cancel, null)
                .setPositiveButton(R.string.kit_own_delete, (dialog, which) -> {
                    if (cardId == mine && edit == confirmed && deleteDialog == dialog) deleteOwnTranslation();
                })
                .create();
        deleteDialog.setOnDismissListener(dialog -> { if (deleteDialog == dialog) deleteDialog = null; });
        deleteDialog.show();
    }

    private void dismissDelete() {
        if (deleteDialog != null) {
            deleteDialog.dismiss();
            deleteDialog = null;
        }
    }

    /** The card of the same word before its entries are shown. */
    private void startOver() {
        cancelLookup();
        closeTranslation();
        resetEntries();
        pendingSupplement = null;
        unknownPhrase = words.isPhrase();
        saved = false;
    }

    private void deleteOwnTranslation() {
        Words w = words;
        String word = edit.word(), target = lang;
        WordDict.Entry previous = CardTranslations.find(word, ownEntries);
        closeField();
        int mine = ++cardId;
        Context app = activity.getApplicationContext();
        startOver();
        dictionaryPending = true;
        add.setEnabled(false);
        updatePencil();
        WORKER.execute(() -> {
            boolean removed = false;
            try {
                OwnTranslations own = new OwnTranslations(ownFile(app));
                boolean existed = own.find(word, target) != null;
                UNSAVED.remove(own, word, target);
                removed = true;
                if (existed) exportOwn(app);
            } catch (IOException | RuntimeException e) {
                ownFailed(app, e);
            }
            boolean success = removed;
            main.post(() -> {
                if (words != w || cardId != mine) return;
                if (success) forgetOwn(previous);
                show(dictionaryEntries, dictionaryError, true, null);
            });
        });
    }

    private void addEntry(LinearLayout list, WordDict.Entry e, boolean first) {
        // The title says it already; further down a headword also ends the senses of the one above.
        if (!first || !e.headword.equalsIgnoreCase(words.word())) {
            TextView head = text(20);
            head.setTypeface(Typeface.DEFAULT_BOLD);
            head.setText(e.headword);
            head.setTextColor(colors.accent);
            head.setPadding(0, dp(6), 0, dp(2));
            list.addView(head);
        }
        List<List<WordDict.Sense>> groups = SenseGroups.byPos(e.senses);
        for (List<WordDict.Sense> group : groups) {
            String label = SenseGroups.posLabel(group.get(0).pos);
            // Untagged senses after tagged ones must not read as part of the group above.
            if (label.isEmpty() && group != groups.get(0)) label = "other";
            if (!label.isEmpty()) {
                TextView header = text(13);
                header.setText(label);
                header.setTextColor(colors.muted);
                header.setPaddingRelative(dp(12), dp(6), dp(12), dp(2));
                list.addView(header);
            }
            for (WordDict.Sense s : group) {
                TextView row = text(18);
                if (s.gloss.isEmpty()) {
                    row.setText(s.translations);
                } else {
                    SpannableStringBuilder t = new SpannableStringBuilder(s.translations);
                    int from = t.length();
                    t.append("\n").append(s.gloss);
                    t.setSpan(new RelativeSizeSpan(0.78f), from, t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    t.setSpan(new ForegroundColorSpan(colors.muted), from, t.length(),
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    row.setText(t);
                }
                row.setPadding(dp(12), dp(4), dp(12), dp(4));
                row.setMinHeight(dp(48));
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setOnClickListener(v -> { Ui.buzz(v); manuallyChosen = true; toggle(e, s); });
                rows.put(s, row);
                list.addView(row, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        }
    }

    /** {@code doubtful}: translations nobody has checked, null if there are none. They stand above the parts, and none is chosen. */
    private void showNotFound(String error, TranslationSource.Result doubtful) {
        showsParts = !parts.isEmpty() || doubtful != null;
        shownOnline = doubtful;
        message(error != null ? error : activity.getString(!parts.isEmpty() && doubtful == null ? R.string.kit_in_parts : R.string.kit_not_in_dict));
        unknownPhrase = words.isPhrase();
        TextView hint = null;
        if (error == null) {
            fillTranslate(true);
            if (!unknownPhrase) {
                hint = text(14);
                hint.setText(R.string.kit_select_phrase_hint);
                hint.setTextColor(colors.muted);
                hint.setPadding(0, dp(8), 0, 0);
            }
        }
        fileOnly = !unknownPhrase;
        add.setText(saveLabel());
        add.setEnabled(!unknownPhrase);
        senses.removeAllViews();
        if (doubtful != null) {
            addEntry(senses, doubtful.entry(), true);
            if (doubtful.attribution() != null) senses.addView(attribution(doubtful.attribution()));
        }
        for (WordParts.Part part : parts) {
            if (part.entry() != null) addEntry(senses, part.entry(), true);
            else senses.addView(affix(part.affix()));
        }
        if (hint != null) senses.addView(hint);
        if (showsParts) updatePencil();
        else openOwnTranslation(false);
    }

    /** A piece of a word which is no word itself, and what it adds. */
    private TextView affix(String affix) {
        SpannableStringBuilder t = new SpannableStringBuilder(affix);
        int end = t.length();
        t.setSpan(new StyleSpan(Typeface.BOLD), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        t.setSpan(new ForegroundColorSpan(colors.accent), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        t.append("   ").append(getResources().getStringArray(R.array.kit_affixes)[WordParts.AFFIXES.indexOf(affix)]);
        t.setSpan(new RelativeSizeSpan(0.8f), end, t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView row = text(20);
        row.setText(t);
        row.setPadding(0, dp(6), 0, dp(6));
        return row;
    }

    private void lookupMissing(Words w) {
        int mine = ++lookupId;
        String target = lang;
        TranslationSource.Request request = request(w.word(), w.isPhrase() ? TranslationSource.Kind.PHRASE : TranslationSource.Kind.WORD);
        TranslationSource.Lookup started = translationSource.lookup(request, result -> {
            if (mine != lookupId || words != w || !target.equals(lang) || saved) return;
            lookupId++;
            lookup = null;
            if (hasEntry(result) && result.doubtful() && !w.isPhrase()) showNotFound(null, result);
            else if (hasEntry(result)) showTranslation(result);
            else showNotFound(null, null);
            takeCopied();
        });
        if (mine != lookupId) return;   // a cached answer may already have arrived
        if (started == null) {
            lookupId++;
            showNotFound(null, null);
            return;
        }
        lookup = started;
        if (started.loadingMessage() != null) message(started.loadingMessage());
        // A single word can go to the file while the source is slow; a phrase needs its translation first.
        fileOnly = !unknownPhrase;
        add.setText(saveLabel());
        add.setEnabled(fileOnly);
    }

    private void cancelLookup() {
        lookupId++;
        TranslationSource.Lookup previous = lookup;
        lookup = null;
        if (previous != null) previous.cancel().run();
    }

    private static boolean hasEntry(TranslationSource.Result result) {
        return result != null && result.entry() != null && !result.entry().senses.isEmpty();
    }

    /** The reader explicitly requested this translation, so the word can be saved again with it. */
    private void acceptSupplement(TranslationSource.Result result) {
        if (!hasEntry(result)) return;
        cancelLookup();
        // The dictionary may still be loading when the source answers; its entries keep the first choice.
        if (dictionaryPending) pendingSupplement = result;
        else if (!ownEntries.isEmpty() || !dictionaryEntries.isEmpty()) {
            if (!typing()) addSupplement(result);
        }
        else if (WordActions.canReplaceField(ownText())) showSupplement(result);
        takeCopied();   // the lookup it waited for is cancelled
    }

    /** Chooses the sense used in the translation of the sentence, unless the reader has already made the choice. */
    private void acceptSentence(Words w, String translation) {
        if (words != w || !TargetLang.isBuiltIn(lang) || w.isPhrase() || dictionaryPending || manuallyChosen || saved
                || !ownEntries.isEmpty() || typing()) return;
        WordDict.Sense hint = SenseHint.find(dictionaryEntries, translation);
        if (hint == null) return;
        for (WordDict.Entry e : dictionaryEntries) {
            if (!e.senses.contains(hint)) continue;
            chosen.clear();
            toggle(e, hint);
            View row = rows.get(hint);
            int mine = translationId;
            String target = lang;
            // The dictionary rows may have arrived just before the translation and still need layout.
            afterLayout(() -> {
                if (currentTranslation(w, mine, target) && !manuallyChosen && !saved && chosen.contains(hint)) reveal(row);
            });
            return;
        }
    }

    /** Above the senses of the dictionary, one of which stays chosen: the reader asked for this translation and looks for it. */
    private void addSupplement(TranslationSource.Result supplement) {
        WordDict.Entry result = supplement.entry();
        boolean chosenBefore = false;
        if (supplementEntry != null) {
            senses.removeView(supplementSection);
            for (WordDict.Sense s : supplementEntry.senses) {
                rows.remove(s);
                chosenBefore |= chosen.remove(s);
            }
        }
        // Time at the start of a sentence is the "time" of the dictionary: their senses can be chosen together.
        for (WordDict.Entry e : dictionaryEntries) {
            if (!e.headword.equalsIgnoreCase(result.headword)) continue;
            result = new WordDict.Entry(e.headword, result.senses);
            break;
        }
        shownSupplement = supplement;
        supplementEntry = result;
        supplementSection = new LinearLayout(activity);
        supplementSection.setOrientation(VERTICAL);
        addEntry(supplementSection, result, true);
        if (supplement.attribution() != null) supplementSection.addView(attribution(supplement.attribution()));
        senses.addView(supplementSection, topOwnCount);
        if (chosenBefore && supplement.doubtful()) add.setEnabled(!chosen.isEmpty());
        else if (chosenBefore) toggle(result, result.senses.get(0));
        scroll.scrollTo(0, 0);
    }

    private void showSupplement(TranslationSource.Result result) {
        if (typing()) closeField();
        resetEntries();
        saved = false;
        fillTranslate(false);
        showTranslation(result);
    }

    private void showTranslation(TranslationSource.Result result) {
        showsParts = false;
        shownOnline = result;
        addEntry(senses, result.entry(), true);
        if (!result.doubtful()) toggle(result.entry(), result.entry().senses.get(0));
        if (result.attribution() != null) senses.addView(attribution(result.attribution()));
        updatePencil();
        message("");
        unknownPhrase = false;
        fileOnly = false;
        add.setText(saveLabel());
        add.setEnabled(!chosen.isEmpty());
    }

    private TextView attribution(CharSequence translatorLabel) {
        TextView attribution = text(12);
        attribution.setText(translatorLabel);
        attribution.setTextColor(colors.muted);
        attribution.setPadding(dp(12), dp(4), 0, dp(4));
        return attribution;
    }

    /** Senses of one headword can be combined; one of another headword starts over. */
    private void toggle(WordDict.Entry e, WordDict.Sense s) {
        if (entry == null || !entry.headword.equals(e.headword)) chosen.clear();
        entry = e;
        if (!chosen.remove(s)) chosen.add(s);
        for (Map.Entry<WordDict.Sense, View> r : rows.entrySet()) {
            r.getValue().setBackground(chosen.contains(r.getKey()) ? Ui.filled(activity, colors.selected, 10) : null);
        }
        if (showsParts) {   // with no part chosen it is the word itself that is saved, to the file
            fileOnly = chosen.isEmpty();
            if (fileOnly) entry = null;
            add.setText(saveLabel());
        }
        add.setEnabled(showsParts || !chosen.isEmpty());
    }

    // ---------------------------------------------------------------- buttons

    private void add() {
        if (words == null) return;
        boolean translated = hasEditedText() ? !ownText().isEmpty() : !chosen.isEmpty();
        if (translated && ankiAvailable && !AnkiDroid.hasPermission(activity) && !asked) {
            asked = true;
            waiting = cardId;
            activity.requestPermissions(new String[]{AnkiDroid.PERMISSION}, REQ_ANKI);
            return;   // goes on in onRequestPermissionsResult()
        }
        save();
    }

    /** The system asks once per start of the app; after a refusal words still go to the file. */
    private boolean asked;
    /** The card whose word waits for the answer; 0 if none does. */
    private int waiting;

    /**
     * For the host's {@code onRequestPermissionsResult}, with any request code: after the question about AnkiDroid
     * the word is saved, after a refusal to the file only.
     */
    public void onRequestPermissionsResult(int requestCode) {
        if (requestCode != REQ_ANKI || waiting == 0) return;   // the host may use the same code for its own request
        boolean same = waiting == cardId;
        waiting = 0;
        if (same && isOpen()) save();
    }

    private void save() {
        Words w = words;
        if (w == null || dictionaryPending || !add.isEnabled()) return;
        leaveField();
        if (unknownPhrase) return;
        int mine = cardId;
        List<String> translations = new ArrayList<>();
        for (WordDict.Sense s : chosen) translations.add(s.translations);
        Card card = new Card(entry == null ? WordActions.line(w.word()) : entry.headword, "", String.join("; ", translations),
                sentence, source, lang);
        Context app = activity.getApplicationContext();
        String deck = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(TargetLang.deckKey(card.lang),
                TargetLang.defaultDeck(config.defaultDeck(), card.lang));
        boolean available = ankiAvailable;
        cancelLookup();
        saved = true;
        int turn = ++saving;
        add.setEnabled(false);
        message(activity.getString(R.string.kit_adding));
        if (typing()) saveBeforeEdit = false;   // the empty field stays open after a file-only save
        boolean corrected = chosen.size() == 1 && correctedSenses.contains(chosen.get(0));
        SAVER.execute(() -> {
            Told told = save(app, card, deck, available, corrected);
            main.post(() -> {
                // The next saving of the same card tells for itself.
                if (words != w || cardId != mine || saving != turn) return;
                if (told.anki() == null || WordActions.tells(told.anki(), !saved)) message(told.text());
            });
        });
    }

    public static File wordsFile(Context c) { return new File(c.getExternalFilesDir(null), "words.tsv"); }

    public static File ownFile(Context c) { return new File(c.getExternalFilesDir(null), "own_translations.tsv"); }

    private void ownFailed(Context app, Exception e) {
        Log.e(TAG, "own_translations.tsv: " + Trace.of(e));
        main.post(() -> Toast.makeText(app, app.getString(R.string.kit_not_saved, why(app, e)), Toast.LENGTH_LONG).show());
    }

    /** For the reader: the message of an exception is for programmers. */
    private static String why(Context c, Exception e) {
        return c.getString(SaveTrouble.noSpace(e) ? R.string.kit_no_space : R.string.kit_file_trouble);
    }

    private void exportOwn(Context app) {
        if (config.ownExportName() == null) return;
        try {
            byte[] snapshot = Files.readAllBytes(ownFile(app).toPath());
            SAVER.execute(() -> export(app, config.ownExportName(), true, out -> out.write(snapshot)));
        } catch (IOException | RuntimeException e) {
            Log.e(TAG, "copy in Downloads: " + Trace.of(e));
        }
    }

    /** What to tell the reader; {@code anki} is null if AnkiDroid was not asked. */
    private record Told(String text, AnkiResult anki) {}

    private Told save(Context c, Card card, String deck, boolean ankiAvailable, boolean corrected) {
        File file = wordsFile(c);
        WordsTsv.Saved saved;
        try {
            saved = new WordsTsv(file).add(card, LocalDate.now());
        } catch (IOException e) {
            Log.e(TAG, "words.tsv: " + Trace.of(e));
            return new Told(c.getString(R.string.kit_not_saved, why(c, e)), null);
        }
        String copy = export(c, config.exportName(), false, out -> Files.copy(file.toPath(), out));
        if (card.translation.isEmpty()) return new Told(onlyFile(c, saved, copy, c.getString(R.string.kit_no_translation)), null);
        if (!ankiAvailable) return new Told(onlyFile(c, saved, copy, c.getString(R.string.kit_no_ankidroid)), null);
        String model = config.modelName(card.lang);
        AnkiResult result = new AnkiDroid(c, deck, model, config.tags(), card.lang).add(card);
        return new Told(switch (result) {
            case ADDED -> withOther(c, saved, c.getString(R.string.kit_added, deck));
            case DUPLICATE -> withOther(c, saved, c.getString(corrected ? R.string.kit_own_duplicate : R.string.kit_duplicate));
            case NO_ANKIDROID -> onlyFile(c, saved, copy, c.getString(R.string.kit_no_ankidroid));
            case NO_PERMISSION -> onlyFile(c, saved, copy, c.getString(R.string.kit_no_permission));
            case NOTE_TYPE_CHANGED -> onlyFile(c, saved, copy, c.getString(R.string.kit_note_type_changed, model));
            case FAILED -> onlyFile(c, saved, copy, c.getString(R.string.kit_anki_failed));
        }, result);
    }

    /** The file keeps the first translation of a word: the owner must know that this one is not there. */
    private static String withOther(Context c, WordsTsv.Saved saved, String result) {
        return saved.outcome() == WordsTsv.Outcome.OTHER ? result + ". " + inFile(c, saved) : result;
    }

    private static String inFile(Context c, WordsTsv.Saved saved) {
        if (saved.outcome() == WordsTsv.Outcome.SAME) return c.getString(R.string.kit_file_same);
        String t = saved.translation();
        return c.getString(R.string.kit_file_other, t.length() > 120 ? t.substring(0, 119) + "…" : t);
    }

    private static String onlyFile(Context c, WordsTsv.Saved saved, String copy, String why) {
        if (saved.outcome() == WordsTsv.Outcome.SAME || saved.outcome() == WordsTsv.Outcome.OTHER) {
            return c.getString(R.string.kit_not_in_anki, inFile(c, saved), why);
        }
        return copy == null ? c.getString(R.string.kit_only_file_inside, why)
                : c.getString(R.string.kit_only_file, copy, why);
    }

    /**
     * A copy in Downloads, for the import of AnkiDroid: other apps can't open a file in Android/data.
     * Returns the name of the copy, null if there is none.
     */
    private String export(Context c, String exportName, boolean ownCopy, DownloadsCopy.Content content) {
        return DownloadsCopy.export(new MediaStoreDownloads(c), exportName, ownCopy, content);
    }

    private static final class MediaStoreDownloads implements DownloadsCopy.Downloads<Uri> {
        private final ContentResolver resolver;
        private final SharedPreferences prefs;

        MediaStoreDownloads(Context c) {
            resolver = c.getContentResolver();
            prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        }

        @Override public Set<String> ownCopies() {
            return prefs.getStringSet(PREF_OWN_COPIES, Collections.emptySet());
        }

        @Override public boolean recordOwnCopies(Set<String> copies) {
            return prefs.edit().putStringSet(PREF_OWN_COPIES, copies).commit();
        }

        @Override public void keepOwnCopies(Set<String> copies) {
            prefs.edit().putStringSet(PREF_OWN_COPIES, copies).apply();
        }

        @Override public Map<Uri, String> files(String folder) {
            Uri downloads = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            Bundle query = new Bundle();
            Uri all = Compat.includingPending(downloads, query);
            query.putString(ContentResolver.QUERY_ARG_SQL_SELECTION, MediaStore.MediaColumns.RELATIVE_PATH + " = ?");
            query.putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, new String[]{folder});
            Map<Uri, String> found = new LinkedHashMap<>();
            try (Cursor rows = resolver.query(all, new String[]{MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.DISPLAY_NAME}, query, null)) {
                while (rows != null && rows.moveToNext()) {
                    String name = rows.getString(1);
                    found.put(ContentUris.withAppendedId(downloads, rows.getLong(0)), name);
                }
            }
            return found;
        }

        @Override public Uri create(String name) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            values.put(MediaStore.MediaColumns.MIME_TYPE, "text/tab-separated-values");
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);
            return resolver.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values);
        }

        @Override public OutputStream open(Uri file) throws IOException {
            return resolver.openOutputStream(file);
        }

        @Override public boolean publish(Uri file) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.IS_PENDING, 0);
            return resolver.update(file, values, null, null) == 1;
        }

        @Override public boolean delete(Uri file) {
            return resolver.delete(file, null, null) == 1;
        }

        @Override public void rename(Uri file, String name) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            resolver.update(file, values, null, null);
        }

        @Override public String name(Uri file) {
            try (Cursor row = resolver.query(file, new String[]{MediaStore.MediaColumns.DISPLAY_NAME}, null, null, null)) {
                return row != null && row.moveToFirst() ? row.getString(0) : null;
            } catch (RuntimeException e) {
                Log.w(TAG, "name of the copy in Downloads: " + Trace.of(e));
                return null;
            }
        }

        @Override public void error(String what, Exception e) {
            Log.e(TAG, what + ": " + Trace.of(e));
        }

        @Override public void warning(String what, Exception e) {
            Log.w(TAG, what + ": " + Trace.of(e));
        }
    }

    private TranslationSource.Request request(String text, TranslationSource.Kind kind) {
        return new TranslationSource.Request(text, sentence, lang, kind);
    }

    /** The source may handle translation buttons or leave them to the external translator. */
    private void requestTranslation(String text, TranslationSource.Kind kind) {
        Words w = words;
        if (w == null) return;
        int mine = translationId;
        String target = lang;
        Runnable external = () -> {
            if (currentTranslation(w, mine, target)) translate(text);
        };
        if (translationSource == null || !translationSource.translate(request(text, kind), external, result -> {
            if (currentTranslation(w, mine, target)) acceptSupplement(result);
        }, result -> {
            if (currentTranslation(w, mine, target)) acceptSentence(w, result);
        })) external.run();
    }

    private boolean currentTranslation(Words w, int mine, String target) {
        return isOpen() && words == w && translationId == mine && target.equals(lang);
    }

    private void closeTranslation() {
        translationId++;
        if (translationSource != null) translationSource.close();
    }

    /**
     * The requested text in the small window of Google Translate over the book. The window keeps its own languages, the reader chooses
     * them there. The app catches the address of the site too, but opens it empty: the site is only for a phone without the app.
     */
    private void translate(String text) {
        if (words == null) return;
        try {
            activity.startActivity(new Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain").setPackage(TRANSLATOR)
                    .putExtra(Intent.EXTRA_PROCESS_TEXT, text).putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true));
        } catch (ActivityNotFoundException e) {
            try {
                activity.startActivity(new Intent(Intent.ACTION_VIEW, translateUri(text, lang)));
            } catch (ActivityNotFoundException noBrowser) {
                message(activity.getString(R.string.kit_no_translator));
            }
        }
    }

    static Uri translateUri(String text, String lang) {
        return Uri.parse("https://translate.google.com/").buildUpon()
                .appendQueryParameter("sl", "en").appendQueryParameter("tl", lang)
                .appendQueryParameter("text", text).appendQueryParameter("op", "translate").build();
    }

    /** The tapped word or phrase and its sentence in ChatGPT. */
    private void askChatGpt() {
        if (words == null) return;
        askedChatGpt = insertsCopied ? System.currentTimeMillis() : 0;   // as the clipboard counts
        String prompt = activity.getString(R.string.kit_chatgpt_prompt, words.word(), sentence, TargetLang.english(lang));
        try {
            activity.startActivity(new Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(CHATGPT)
                    .putExtra(Intent.EXTRA_TEXT, prompt));
        } catch (ActivityNotFoundException e) {
            try {
                activity.startActivity(new Intent(Intent.ACTION_VIEW, chatGptUri(prompt)));
            } catch (ActivityNotFoundException noBrowser) {
                askedChatGpt = 0;
                message(activity.getString(R.string.kit_no_chatgpt));
            }
        }
    }

    static Uri chatGptUri(String prompt) {
        return Uri.parse("https://chatgpt.com/").buildUpon()
                .appendQueryParameter("q", prompt).build();
    }

    // ---------------------------------------------------------------- dictionary

    /** Unpacks the dictionary ahead of the first tap. */
    public static void prepare(Context app) {
        WORKER.execute(() -> {
            try { dict(app); } catch (IOException | RuntimeException e) { Log.e(TAG, "dictionary: " + Trace.of(e)); }
        });
    }

    /** On {@link #WORKER} only. */
    static Dicts.Opened dict(Context app) throws IOException {
        Dicts.Opened downloaded = Dicts.open(app, dict);
        if (downloaded != null) return dict = downloaded;
        SharedPreferences p = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        File file = new File(app.getNoBackupFilesDir(), "dict.tsv");
        long installed;
        try {
            installed = app.getPackageManager().getPackageInfo(app.getPackageName(), 0).lastUpdateTime;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            throw new IOException(e);
        }
        if (!file.exists() || p.getLong("dict", 0) != installed) {
            File part = new File(file.getPath() + ".part");
            try (InputStream in = app.getAssets().open("dict.tsv")) {
                Files.copy(in, part.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            if (!part.renameTo(file)) throw new IOException("can't rename " + part);
            p.edit().putLong("dict", installed).apply();
        }
        return dict = Dicts.openFile(TargetLang.BUILT_IN, Long.toString(installed), file, null, dict);
    }

    // ---------------------------------------------------------------- views

    private TextView text(int sp) {
        TextView t = new TextView(activity);
        t.setTextSize(sp);
        t.setTextColor(colors.text);
        return t;
    }

    private int dp(int n) { return Ui.dp(activity, n); }
}
