package docs.anki;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Toast;

import io.github.bsamsonov.listenreadkit.anki.AnkiDroid;
import io.github.bsamsonov.listenreadkit.core.AnkiResult;
import io.github.bsamsonov.listenreadkit.core.Card;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Saves one card: asks for the permission, adds on a background thread, reports the result. */
public class SaveWordActivity extends Activity {
    private static final int REQUEST_ANKI = 100;

    private final ExecutorService saver = Executors.newSingleThreadExecutor();
    private final Card card = new Card("fox", "", "a wild animal of the dog family",
            "The quick brown fox jumps.", "My Book");

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!AnkiDroid.isAvailable(this)) {
            show("AnkiDroid is not installed");
        } else if (!AnkiDroid.hasPermission(this)) {
            requestPermissions(new String[]{AnkiDroid.PERMISSION}, REQUEST_ANKI);
        } else {
            save();
        }
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(request, permissions, grants);
        if (request != REQUEST_ANKI) return;
        if (AnkiDroid.hasPermission(this)) save();
        else show("No access to AnkiDroid");
    }

    private void save() {
        AnkiDroid anki = new AnkiDroid(this, "English", "My Reader", "my_reader");
        saver.execute(() -> {
            AnkiResult result = anki.add(card);
            runOnUiThread(() -> show(message(result)));
        });
    }

    private static String message(AnkiResult result) {
        return switch (result) {
            case ADDED -> "Added";
            case DUPLICATE -> "Already in Anki";
            case NO_ANKIDROID -> "AnkiDroid is not installed";
            case NO_PERMISSION -> "No access to AnkiDroid";
            case NOTE_TYPE_CHANGED -> "The note type was changed in AnkiDroid";
            case FAILED -> "AnkiDroid did not take the card";
        };
    }

    private void show(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    @Override protected void onDestroy() {
        saver.shutdown();
        super.onDestroy();
    }
}
