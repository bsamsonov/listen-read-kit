package io.github.bsamsonov.listenreadkit.anki;

import io.github.bsamsonov.listenreadkit.core.AnkiFormat;
import io.github.bsamsonov.listenreadkit.core.AnkiResult;
import io.github.bsamsonov.listenreadkit.core.Card;
import io.github.bsamsonov.listenreadkit.core.Retry;
import io.github.bsamsonov.listenreadkit.core.TargetLang;
import io.github.bsamsonov.listenreadkit.core.Whitespace;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

public final class AnkiDroid {
    public static final String PERMISSION = "com.ichi2.anki.permission.READ_WRITE_DATABASE";

    private static final String AUTHORITY = "com.ichi2.anki.flashcards";
    private static final String TAG = "AnkiDroid";
    private static final Uri ROOT = Uri.parse("content://" + AUTHORITY);
    private static final Uri MODELS = Uri.withAppendedPath(ROOT, "models");
    private static final Uri DECKS = Uri.withAppendedPath(ROOT, "decks");
    private static final Uri NOTES = Uri.withAppendedPath(ROOT, "notes");
    private static final Uri NOTES_V2 = Uri.withAppendedPath(ROOT, "notes_v2");
    /** The id of a note type whose templates are not written yet: only such a one may be written again. */
    private static final String STATE = "listen_read_kit_anki", UNFINISHED = "unfinished_note_type_";   // + id
    private static final String CSS = """

            .card { font-family: sans-serif; font-size: 22px; text-align: center; }
            .word { font-size: 30px; font-weight: bold; }
            .ipa { color: #888; font-size: 18px; }
            .example { font-style: italic; margin-top: 14px; font-size: 18px; }
            .source { color: #aaa; font-size: 12px; margin-top: 18px; }
            """;
    private static final String ENGLISH = "<div class=\"word\">{{Word}}</div>"
            + "{{#IPA}}<div class=\"ipa\">{{IPA}}</div>{{/IPA}}"
            + "{{#Example}}<div class=\"example\">{{Example}}</div>{{/Example}}"
            + "{{tts en_US:Word}}";
    private static final String TRANSLATION = "<div>{{Translation}}</div>";
    private static final String FRONT = "{{FrontSide}}<hr id=\"answer\">";
    private static final String SOURCE = "<div class=\"source\">{{Source}}</div>";
    private static final String[][] TEMPLATES = {
            {ENGLISH, FRONT + TRANSLATION + SOURCE},
            {TRANSLATION, FRONT + ENGLISH + SOURCE}
    };

    private final Context context;
    private final String deckName, modelName, tags;

    public AnkiDroid(Context context, String deckName, String modelName, String tags) {
        this(context, deckName, modelName, tags, TargetLang.BUILT_IN);
    }

    /** {@code lang} is not used: the card templates are named after the language of each card. */
    public AnkiDroid(Context context, String deckName, String modelName, String tags, String lang) {
        this.context = context.getApplicationContext();
        this.deckName = deckName;
        this.modelName = modelName;
        this.tags = tags;
    }

    @SuppressWarnings("deprecation")
    public static boolean isAvailable(Context context) {
        return context.getPackageManager().resolveContentProvider(AUTHORITY, 0) != null;
    }

    public static boolean hasPermission(Context context) {
        return context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED;
    }

    /** Blocking. Reports provider failures without logging note fields. */
    public AnkiResult add(Card card) {
        return Retry.run(() -> addOnce(card), AnkiResult.FAILED, 2, 1500);
    }

    private AnkiResult addOnce(Card card) {
        synchronized (AnkiDroid.class) {
            String stage = "Checking provider access";
            try {
                if (!isAvailable(context)) return AnkiResult.NO_ANKIDROID;
                if (!hasPermission(context)) return AnkiResult.NO_PERMISSION;
                if (card == null || card.word == null || Whitespace.isBlank(card.word)) throw new Failure("Word is empty");

                String[] templateNames = TargetLang.templates(card.lang);
                ContentResolver resolver = context.getContentResolver();
                stage = "Reading note type";
                NoteType type = findModel(resolver);
                boolean rewrite = false;
                if (type != null) {
                    if (AnkiFormat.fields(card, type.fields) == null) return changed("fields");
                    stage = "Checking for duplicate notes";
                    Boolean duplicate = findDuplicate(resolver, ContentUris.parseId(type.uri),
                            AnkiFormat.wordField(type.fields), card.word);
                    stage = "Reading note type templates";
                    if (duplicate != null) finished(type.uri);
                    switch (AnkiFormat.templates(templates(resolver, type.uri), templateNames,
                            state().contains(unfinished(type.uri)))) {
                        case CHANGED: return changed("templates");
                        case REWRITE: rewrite = true; break;
                        default: finished(type.uri);
                    }
                    if (Boolean.TRUE.equals(duplicate)) return AnkiResult.DUPLICATE;
                }
                if (card.translation == null || Whitespace.isBlank(card.translation)) throw new Failure("Translation is empty");

                stage = "Preparing deck";
                long deckId = findOrCreateDeck(resolver);
                if (type == null) {
                    stage = "Creating note type";
                    type = new NoteType(createModel(resolver, deckId), AnkiFormat.FIELD_NAMES);
                    state().edit().putBoolean(unfinished(type.uri), true).commit();
                    rewrite = true;
                }
                if (rewrite) {
                    stage = "Writing note type templates";
                    writeTemplates(resolver, type.uri, templateNames);
                    finished(type.uri);
                }
                stage = "Adding note";
                addNote(resolver, type, deckId, card);
                return AnkiResult.ADDED;
            } catch (Failure e) {
                Log.w(TAG, e.getMessage());
                if (e.cold) throw e;   // a provider still starting up answers with nothing: once more, as for any exception
                return AnkiResult.FAILED;
            } catch (RuntimeException e) {
                Log.w(TAG, stage + ": " + e.getClass().getSimpleName());
                throw e;
            }
        }
    }

    private SharedPreferences state() { return context.getSharedPreferences(STATE, Context.MODE_PRIVATE); }

    private static String unfinished(Uri type) { return UNFINISHED + ContentUris.parseId(type); }

    /** From now on the templates are the owner's: they are never written again. */
    private void finished(Uri type) {
        if (state().contains(unfinished(type))) state().edit().remove(unfinished(type)).apply();
    }

    private record NoteType(Uri uri, String fields) {}

    private static AnkiResult changed(String what) {
        Log.w(TAG, "Note type was changed: " + what);
        return AnkiResult.NOTE_TYPE_CHANGED;
    }

    private NoteType findModel(ContentResolver resolver) {
        try (Cursor models = query(resolver, MODELS, "_id", "name", "field_names")) {
            while (models.moveToNext()) {
                if (!modelName.equals(models.getString(1))) continue;
                return new NoteType(ContentUris.withAppendedId(MODELS, models.getLong(0)), models.getString(2));
            }
        }
        return null;
    }

    private long findOrCreateDeck(ContentResolver resolver) {
        try (Cursor decks = query(resolver, DECKS, "deck_id", "deck_name", "deck_dyn")) {
            while (decks.moveToNext()) {
                if (!deckName.equalsIgnoreCase(decks.getString(1))) continue;
                if (Boolean.parseBoolean(decks.getString(2))) throw new Failure("Target deck is filtered");
                return decks.getLong(0);
            }
        }
        ContentValues values = new ContentValues();
        values.put("deck_name", deckName);
        Uri deck = resolver.insert(DECKS, values);
        if (deck == null) throw new Failure("Deck insertion failed", true);
        return ContentUris.parseId(deck);
    }

    private Uri createModel(ContentResolver resolver, long deckId) {
        ContentValues values = new ContentValues();
        values.put("name", modelName);
        values.put("field_names", AnkiFormat.FIELD_NAMES);
        values.put("num_cards", TEMPLATES.length);
        values.put("css", CSS);
        values.put("deck_id", deckId);
        Uri model = resolver.insert(MODELS, values);
        if (model == null) throw new Failure("Note type insertion failed", true);
        return model;
    }

    /** The provider cannot delete a model after a failed template update: the next save writes them again. */
    private static void writeTemplates(ContentResolver resolver, Uri model, String[] templateNames) {
        Uri templates = Uri.withAppendedPath(model, "templates");
        for (int i = 0; i < TEMPLATES.length; i++) {
            ContentValues template = new ContentValues();
            template.put("card_template_name", templateNames[i]);
            template.put("question_format", TEMPLATES[i][0]);
            template.put("answer_format", TEMPLATES[i][1]);
            if (resolver.update(ContentUris.withAppendedId(templates, i), template, null, null) != template.size()) {
                throw new Failure("Note type template update was incomplete");
            }
        }
        if (AnkiFormat.templates(templates(resolver, model), templateNames, false) != AnkiFormat.Templates.READY) {
            throw new Failure("Note type templates are incomplete");
        }
    }

    /** The names only: the owner may change the look of the cards. */
    private static List<String> templates(ContentResolver resolver, Uri model) {
        try (Cursor rows = query(resolver, Uri.withAppendedPath(model, "templates"), "card_template_name")) {
            List<String> names = new ArrayList<>();
            while (rows.moveToNext()) names.add(rows.getString(0));
            return names;
        }
    }

    /** True if a note has this word, false if the type has other notes only, null if it has none. */
    private static Boolean findDuplicate(ContentResolver resolver, long modelId, int wordField, String word) {
        // notes_v2 uses SQL, so the word never goes through Anki's browser search parser.
        try (Cursor notes = resolver.query(NOTES_V2, new String[]{"flds"}, "mid = ?",
                new String[]{Long.toString(modelId)}, null)) {
            if (notes == null) throw new Failure("Note query returned no cursor", true);
            Boolean found = null;
            while (notes.moveToNext()) {
                if (AnkiFormat.sameWord(notes.getString(0), wordField, word)) return true;
                found = false;
            }
            return found;
        }
    }

    private void addNote(ContentResolver resolver, NoteType type, long deckId, Card card) {
        ContentValues values = new ContentValues();
        values.put("mid", ContentUris.parseId(type.uri));
        values.put("flds", AnkiFormat.fields(card, type.fields));
        values.put("tags", tags);
        // Only the bulk insert takes a deck; a single one puts the cards into the deck of the note type.
        Uri uri = NOTES.buildUpon().appendQueryParameter("deckId", Long.toString(deckId)).build();
        if (resolver.bulkInsert(uri, new ContentValues[]{values}) != 1) throw new Failure("Note insertion failed", true);
    }

    private static Cursor query(ContentResolver resolver, Uri uri, String... columns) {
        Cursor rows = resolver.query(uri, columns, null, null, null);
        if (rows == null) throw new Failure("Provider returned no cursor for " + uri.getPath(), true);
        return rows;
    }

    private static final class Failure extends RuntimeException {
        /** The provider gave nothing, which a cold AnkiDroid does: worth another try. The rest would fail again. */
        final boolean cold;

        Failure(String message) { this(message, false); }

        Failure(String message, boolean cold) {
            super(message);
            this.cold = cold;
        }
    }
}
