package app.vista.memos;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;
import java.util.Locale;

public final class SharedImageProvider extends ContentProvider {
    static final String AUTHORITY = "app.vista.memos.images";

    static File directory(Context context) {
        return new File(context.getCacheDir(), "shared-images");
    }

    static Uri uriFor(String path) {
        String[] parts = path.split("/", 2);
        return new Uri.Builder().scheme("content").authority(AUTHORITY)
                .appendPath(parts[0]).appendPath(parts[1]).build();
    }

    static String mimeOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0) return null;
        String extension = name.substring(dot + 1).toLowerCase(Locale.ROOT);
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
    }

    @Override public boolean onCreate() {
        return true;
    }

    @Override public String getType(Uri uri) {
        File file = fileFor(getContext(), uri);
        if (file == null) return null;
        String type = mimeOf(file.getName());
        return type == null ? "application/octet-stream" : type;
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection,
            String[] selectionArgs, String sortOrder) {
        String[] columns = projection == null
                ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}
                : projection;
        MatrixCursor results = new MatrixCursor(columns);
        File file = fileFor(getContext(), uri);
        if (file != null) {
            MatrixCursor.RowBuilder row = results.newRow();
            for (String column : columns) {
                if (OpenableColumns.DISPLAY_NAME.equals(column)) row.add(file.getName());
                else if (OpenableColumns.SIZE.equals(column)) row.add(file.length());
                else row.add(null);
            }
        }
        return results;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = fileFor(getContext(), uri);
        if (!"r".equals(mode) || file == null) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    static File fileFor(Context context, Uri uri) {
        List<String> parts = uri.getPathSegments();
        if (!AUTHORITY.equals(uri.getAuthority()) || parts.size() != 2) return null;
        String batch = parts.get(0);
        String name = parts.get(1);
        if (!batch.matches("[0-9a-f-]{36}") || name.isEmpty() || name.startsWith(".")
                || name.contains("/") || name.contains("\\")) return null;
        File file = new File(new File(directory(context), batch), name);
        return file.isFile() ? file : null;
    }

    @Override public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) {
        throw new UnsupportedOperationException();
    }

    @Override public int delete(Uri uri, String selection, String[] args) {
        throw new UnsupportedOperationException();
    }
}
