package docs.ui;

import io.github.bsamsonov.listenreadkit.core.WordDict;
import io.github.bsamsonov.listenreadkit.ui.TranslationSource;

import android.os.Handler;
import android.os.Looper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** A translation source over a slow backend of the host. One instance belongs to one card. */
public final class GlossarySource implements TranslationSource {
    /** The service of the host. It blocks and returns null when it has no answer. */
    public interface Backend {
        String translate(String text, String sentence, String lang);
    }

    private final Backend backend;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    /** Main thread only. */
    private final Map<String, Result> cache = new HashMap<>();
    private final Set<Task> handled = new HashSet<>();

    public GlossarySource(Backend backend) {
        this.backend = backend;
    }

    /** One request to the backend; cancel() and the delivery both run on the main thread. */
    private static final class Task {
        boolean cancelled;
    }

    @Override public Lookup lookup(Request request, Consumer<Result> done) {
        if (request.kind() == Kind.SENTENCE) return null;
        Result cached = cache.get(key(request));
        if (cached != null) {
            done.accept(cached);
            return new Lookup(() -> {}, null);
        }
        Task task = ask(request, text -> done.accept(result(request, text)));
        return new Lookup(() -> task.cancelled = true, "Looking it up…");
    }

    @Override public boolean translate(Request request, Runnable openExternal, Consumer<Result> supplement,
                                       Consumer<String> sentenceHint) {
        // This backend has the built-in language only; leave the rest to the external translator.
        if (!request.lang().equals("ru")) return false;
        Task[] task = new Task[1];
        task[0] = ask(request, text -> {
            handled.remove(task[0]);
            if (text == null) openExternal.run();
            else if (request.kind() == Kind.SENTENCE) sentenceHint.accept(text);
            else supplement.accept(result(request, text));
        });
        handled.add(task[0]);
        return true;
    }

    /** Cancels the requests of the buttons. The source stays usable for the next card. */
    @Override public void close() {
        for (Task task : handled) task.cancelled = true;
        handled.clear();
    }

    /** For the host's onDestroy, after card.onDestroy(): the card has no call which releases the source. */
    public void shutdown() {
        worker.shutdownNow();
    }

    private Task ask(Request request, Consumer<String> answer) {
        Task task = new Task();
        worker.execute(() -> {
            String found;
            try {
                found = backend.translate(request.text(), request.sentence(), request.lang());
            } catch (RuntimeException e) {
                found = null;
            }
            String text = found;
            main.post(() -> {
                if (!task.cancelled) answer.accept(text);
            });
        });
        return task;
    }

    private Result result(Request request, String text) {
        // translated() gives null for a null or blank text, which the card treats as a failure.
        WordDict.Entry entry = WordDict.translated(request.text(), text);
        Result result = new Result(entry, "Glossary");
        if (entry != null) cache.put(key(request), result);
        return result;
    }

    private static String key(Request request) {
        return request.lang() + "\n" + request.text() + "\n" + request.sentence();
    }
}
