package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.core.OnlineAnswers;
import io.github.bsamsonov.listenreadkit.core.OnlineVariants;
import io.github.bsamsonov.listenreadkit.core.Trace;
import io.github.bsamsonov.listenreadkit.core.WordDict;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * Translations of words which the dictionary lacks and of selected phrases, by the free service MyMemory
 * (mymemory.translated.net). Only the word or the phrase is sent, without its sentence; a single name is not asked. The host needs the permission {@code INTERNET}. The reader can turn
 * it off by the row of {@link #settings()}; it is on until then.
 */
public final class MyMemorySource implements TranslationSource {
    private static final String TAG = "ListenReadKit";
    private static final String PREF = "mymemory";
    private static final String ADDRESS = "https://api.mymemory.translated.net/get";
    /** For the whole answer: the reader waits for it with the card open. */
    private static final int LIMIT_MS = 5000;
    private static final int MAX_BYTES = 256 * 1024;
    /** A few threads, so a request stuck on a weak network does not hold up the next word. */
    private static final ExecutorService NETWORK = Executors.newFixedThreadPool(3);
    /** Closing a connection is network work too. */
    private static final ExecutorService DISCONNECT = Executors.newCachedThreadPool();
    private static final OnlineAnswers ANSWERS = new OnlineAnswers();

    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());

    public MyMemorySource(Activity activity) { app = activity.getApplicationContext(); }

    @Override public Lookup lookup(Request request, Consumer<Result> done) {
        if (request.kind() == Kind.SENTENCE || !isOn(app.getSharedPreferences(WordCard.PREFS, Context.MODE_PRIVATE))) return null;
        boolean phrase = request.kind() == Kind.PHRASE;
        String word = phrase ? OnlineAnswers.phrase(request.text()) : OnlineAnswers.question(request.text(), request.sentence());
        if (word == null) return null;
        List<String> kept = ANSWERS.get(word, request.lang());
        if (kept != null) {
            done.accept(result(word, kept, ANSWERS.doubtful(word, request.lang())));
            return new Lookup(() -> {}, null);
        }
        if (ANSWERS.isPaused(SystemClock.elapsedRealtime())) return null;
        Call call = new Call(word, phrase, request.lang(), done);
        call.task = NETWORK.submit(call::ask);
        main.postDelayed(call.late, LIMIT_MS);
        return new Lookup(call::end, app.getString(R.string.kit_mymemory_loading));
    }

    /** The buttons are left to the external translator. */
    @Override public boolean translate(Request request, Runnable openExternal, Consumer<Result> supplement,
                                       Consumer<String> sentenceHint) {
        return false;
    }

    /** The doubtful ones only if there is nothing better. */
    private Result result(String word, List<String> good, List<String> doubtful) {
        List<String> translations = good.isEmpty() ? doubtful : good;
        if (translations.isEmpty()) return null;
        List<WordDict.Sense> senses = new ArrayList<>();
        for (String t : translations) senses.add(new WordDict.Sense("", "", t));
        return new Result(new WordDict.Entry(word, senses), app.getString(good.isEmpty() ? R.string.kit_mymemory_unchecked
                : R.string.kit_mymemory_label), good.isEmpty());
    }

    /** One request. It ends on the main thread, once: with an answer, by the limit of time or by the card. */
    private final class Call {
        private final String word, lang;
        private final boolean phrase;
        private final Consumer<Result> done;
        private final Runnable late = () -> finish(null, List.of());
        private Future<?> task;   // main thread only
        private volatile boolean ended;
        private volatile HttpURLConnection connection;

        Call(String word, boolean phrase, String lang, Consumer<Result> done) {
            this.word = word;
            this.phrase = phrase;
            this.lang = lang;
            this.done = done;
        }

        /** Without a callback. */
        void end() {
            if (ended) return;
            ended = true;
            main.removeCallbacks(late);
            task.cancel(true);
            HttpURLConnection open = connection;
            if (open != null) DISCONNECT.execute(open::disconnect);
        }

        private void finish(List<String> translations, List<String> doubtful) {
            if (ended) return;
            end();
            done.accept(translations == null ? null : result(word, translations, doubtful));
        }

        private void deliver(List<String> translations, List<String> doubtful) { main.post(() -> finish(translations, doubtful)); }

        void ask() {
            List<OnlineVariants.Match> matches = null;
            try {
                matches = fetch();
            } catch (IOException | JSONException | RuntimeException e) {
                if (!ended) Log.d(TAG, "MyMemory: " + e.getClass().getSimpleName());   // its message may have the word
            }
            if (ended) return;
            if (matches == null) {
                deliver(null, List.of());
                return;
            }
            if (phrase) {
                List<String> translations = OnlineVariants.ofPhrase(word, lang, matches);
                ANSWERS.put(word, lang, translations);
                deliver(translations, List.of());
                return;
            }
            List<OnlineVariants.Match> answer = matches;
            // The dictionary is open on this thread only.
            WordCard.WORKER.execute(() -> {
                if (ended) return;
                List<String> translations = null, doubtful = List.of();
                try {
                    Dicts.Opened opened = WordCard.dict(app);
                    if (opened.lang().equals(lang)) {
                        translations = OnlineVariants.plausible(word, lang, answer, opened.dict());
                        if (translations.isEmpty()) doubtful = OnlineVariants.doubtful(word, lang, answer, opened.dict());
                        ANSWERS.putDoubtful(word, lang, doubtful);
                        ANSWERS.put(word, lang, translations);
                    }
                } catch (IOException | RuntimeException e) {
                    Log.e(TAG, "dictionary: " + Trace.of(e));
                }
                deliver(translations, doubtful);
            });
        }

        /** Null if the service refuses to answer. */
        private List<OnlineVariants.Match> fetch() throws IOException, JSONException {
            HttpURLConnection c = (HttpURLConnection) new URL(Uri.parse(ADDRESS).buildUpon().appendQueryParameter("q", word)
                    .appendQueryParameter("langpair", "en|" + lang).build().toString()).openConnection();
            connection = c;
            try {
                if (ended) return null;
                c.setConnectTimeout(LIMIT_MS);
                c.setReadTimeout(LIMIT_MS);
                c.setRequestProperty("User-Agent", "ListenReadKit");   // the usual one names the phone
                int http = c.getResponseCode();
                if (OnlineAnswers.refused(http, null, false)) return refused();
                if (http != HttpURLConnection.HTTP_OK) throw new IOException("HTTP " + http);
                JSONObject body = new JSONObject(read(c));
                String status = body.optString("responseStatus");   // a number or a text
                if (OnlineAnswers.refused(http, status, body.optBoolean("quotaFinished"))) return refused();
                if (!status.equals("200")) throw new IOException("status");
                List<OnlineVariants.Match> matches = new ArrayList<>();
                JSONArray list = body.optJSONArray("matches");
                for (int i = 0; list != null && i < list.length(); i++) {
                    JSONObject m = list.optJSONObject(i);
                    if (m == null || m.isNull("segment") || m.isNull("translation")) continue;
                    matches.add(new OnlineVariants.Match(m.optString("segment"), m.optString("translation"),
                            m.optString("created-by").equals("MT!")));
                }
                return matches;
            } finally {
                c.disconnect();
            }
        }

        private List<OnlineVariants.Match> refused() {
            Log.d(TAG, "MyMemory: refused");
            ANSWERS.pause(SystemClock.elapsedRealtime());
            return null;
        }
    }

    private static String read(HttpURLConnection c) throws IOException {
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1; ) {
                out.write(buffer, 0, n);
                if (out.size() > MAX_BYTES) throw new IOException("too long");
            }
            return new String(out.toByteArray(), UTF_8);
        }
    }

    private static boolean isOn(SharedPreferences settings) { return settings.getBoolean(PREF, true); }

    /** The switch for the Translation section: return it from {@link SettingsActivity#translationSettings()}. */
    public static TranslationSettings settings() {
        return new TranslationSettings() {
            private SharedPreferences prefs;
            private TextView value;

            @Override public View create(Activity activity, SharedPreferences settings, RowFactory rows) {
                prefs = settings;
                value = new TextView(activity);
                value.setTextSize(16);
                value.setTextColor(activity.getColor(R.color.kit_muted));
                return rows.create(R.string.kit_mymemory_title, value, () -> {
                    prefs.edit().putBoolean(PREF, !isOn(prefs)).apply();
                    show();
                });
            }

            @Override public void refresh(String lang) { show(); }

            private void show() { value.setText(isOn(prefs) ? R.string.kit_mymemory_on : R.string.kit_mymemory_off); }
        };
    }
}
