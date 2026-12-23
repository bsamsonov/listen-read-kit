package docs.text;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import io.github.bsamsonov.listenreadkit.text.Book;
import io.github.bsamsonov.listenreadkit.text.Books;

import java.io.IOException;
import java.io.InputStream;

public final class OpenFromUri {
    /** Call it on a background thread. */
    static Book open(ContentResolver resolver, Uri uri) throws IOException {
        String name = displayName(resolver, uri);
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) throw new IOException("No stream for " + uri);
            return Books.open(in, name);
        }
    }

    private static String displayName(ContentResolver resolver, Uri uri) {
        String[] columns = {OpenableColumns.DISPLAY_NAME};
        try (Cursor cursor = resolver.query(uri, columns, null, null, null)) {
            return cursor != null && cursor.moveToFirst() ? cursor.getString(0) : uri.getLastPathSegment();
        }
    }
}
