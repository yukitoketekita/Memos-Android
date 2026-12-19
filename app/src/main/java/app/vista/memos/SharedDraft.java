package app.vista.memos;

import android.content.ClipData;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

final class SharedDraft {
    private static final String TEXT = "text";
    private static final String IMAGES = "images";
    private static final int MAX_TEXT = 64_000;
    private static final int MAX_IMAGES = 12;
    private static final long IMAGE_LIMIT = 32L * 1024 * 1024;
    private static final long TOTAL_LIMIT = 96L * 1024 * 1024;
    private static final ExecutorService IMPORTS = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Object IMAGE_LOCK = new Object();
    private static final AtomicInteger IMPORT_COUNT = new AtomicInteger();

    private final SharedPreferences preferences;
    private final Context context;
    private final ContentResolver resolver;

    SharedDraft(Context context) {
        this.context = context.getApplicationContext();
        preferences = this.context.getSharedPreferences("shared_draft", Context.MODE_PRIVATE);
        resolver = this.context.getContentResolver();
    }

    String text() {
        return preferences.getString(TEXT, "");
    }

    boolean importingImages() {
        return IMPORT_COUNT.get() > 0;
    }

    boolean appendText(CharSequence text) {
        if (text == null || text.toString().trim().isEmpty()) return true;
        String current = text();
        String separator = current.isEmpty() ? "" : "\n\n";
        if (current.length() + separator.length() + text.length() > MAX_TEXT) return false;
        preferences.edit().putString(TEXT, current + separator + text).apply();
        return true;
    }

    void removeInsertedText(String inserted) {
        String current = text();
        if (current.equals(inserted)) preferences.edit().remove(TEXT).apply();
        else if (current.startsWith(inserted + "\n\n")) {
            preferences.edit().putString(TEXT, current.substring(inserted.length() + 2)).apply();
        }
    }

    List<Uri> images() {
        List<Uri> uris = new ArrayList<>();
        for (String key : imageKeys()) uris.add(SharedImageProvider.uriFor(key));
        return uris;
    }

    void removeInsertedImages(List<Uri> inserted) {
        synchronized (IMAGE_LOCK) {
            List<String> keys = imageKeys();
            keys.removeIf(key -> {
                if (!inserted.contains(SharedImageProvider.uriFor(key))) return false;
                deleteImage(key);
                return true;
            });
            preferences.edit().putString(IMAGES, new JSONArray(keys).toString()).apply();
        }
    }

    private void deleteImage(String key) {
        File image = new File(SharedImageProvider.directory(context), key);
        image.delete();
        image.getParentFile().delete();
    }

    static List<Uri> imageUris(Intent intent) {
        LinkedHashSet<Uri> sources = new LinkedHashSet<>();
        if (Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction())) {
            ArrayList<Uri> items;
            if (Build.VERSION.SDK_INT >= 33) items = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri.class);
            else items = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (items != null) sources.addAll(items);
        } else {
            Uri item;
            if (Build.VERSION.SDK_INT >= 33) item = intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
            else item = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (item != null) sources.add(item);
        }
        ClipData clip = intent.getClipData();
        if (clip != null) {
            for (int i = 0; i < clip.getItemCount(); i++) {
                Uri uri = clip.getItemAt(i).getUri();
                if (uri != null) sources.add(uri);
            }
        }
        sources.removeIf(uri -> uri == null || !"content".equals(uri.getScheme())
                || SharedImageProvider.AUTHORITY.equals(uri.getAuthority()));
        return new ArrayList<>(sources);
    }

    void importImages(List<Uri> sources, IntConsumer onComplete) {
        IMPORT_COUNT.incrementAndGet();
        IMPORTS.execute(() -> {
            int imported = 0;
            for (Uri source : sources) {
                if (imageKeys().size() >= MAX_IMAGES) break;
                try {
                    if (stage(source)) imported++;
                } catch (IOException | RuntimeException ignored) {
                    // A share target may lose its read grant or the source may no longer exist.
                }
            }
            int failures = sources.size() - imported;
            MAIN.post(() -> {
                IMPORT_COUNT.decrementAndGet();
                onComplete.accept(failures);
            });
        });
    }

    private boolean stage(Uri source) throws IOException {
        String name = displayName(source);
        String type = resolver.getType(source);
        if (type == null || "image/*".equals(type) || "application/octet-stream".equals(type)) {
            type = SharedImageProvider.mimeOf(name);
        }
        if (type == null || !type.startsWith("image/")) return false;
        name = sanitizeName(name, type);

        File root = SharedImageProvider.directory(context);
        List<String> keys = imageKeys();
        long stored = 0;
        for (String key : keys) stored += new File(root, key).length();
        long limit = Math.min(IMAGE_LIMIT, TOTAL_LIMIT - stored);
        if (limit <= 0) return false;

        File batch = new File(root, UUID.randomUUID().toString());
        if (!batch.mkdirs()) return false;
        File file = new File(batch, name);
        boolean keep = false;
        try {
            copyImage(source, file, limit);
            if (file.length() == 0) return false;
            synchronized (IMAGE_LOCK) {
                keys = imageKeys();
                keys.add(batch.getName() + "/" + name);
                preferences.edit().putString(IMAGES, new JSONArray(keys).toString()).apply();
            }
            keep = true;
            return true;
        } finally {
            if (!keep) {
                file.delete();
                batch.delete();
            }
        }
    }

    private void copyImage(Uri source, File file, long limit) throws IOException {
        try (InputStream input = resolver.openInputStream(source);
             FileOutputStream output = new FileOutputStream(file)) {
            if (input == null) throw new IOException("Image unavailable");
            byte[] buffer = new byte[32 * 1024];
            long total = 0;
            for (int count; (count = input.read(buffer)) != -1;) {
                total += count;
                if (total > limit) throw new IOException("Image exceeds the import limit");
                output.write(buffer, 0, count);
            }
        }
    }

    private String displayName(Uri source) {
        try (Cursor cursor = resolver.query(source, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst() && cursor.getString(0) != null) return cursor.getString(0);
        }
        String segment = source.getLastPathSegment();
        return segment == null ? "image" : segment;
    }

    private static String sanitizeName(String name, String type) {
        name = name.replaceAll("[\\\\/\\p{Cntrl}]", "_").replaceFirst("^\\.+", "");
        if (name.isEmpty()) name = "image";
        if (name.length() <= 60 && type.equals(SharedImageProvider.mimeOf(name))) return name;
        int dot = name.lastIndexOf('.');
        if (dot > 0) name = name.substring(0, dot);
        if (name.length() > 56) name = name.substring(0, name.offsetByCodePoints(0, Math.min(56, name.codePointCount(0, name.length()))));
        String extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(type);
        return extension == null ? name : name + "." + extension;
    }

    private List<String> imageKeys() {
        List<String> keys = new ArrayList<>();
        File root = SharedImageProvider.directory(context);
        try {
            JSONArray array = new JSONArray(preferences.getString(IMAGES, "[]"));
            for (int i = 0; i < array.length(); i++) {
                String key = array.getString(i);
                if (new File(root, key).isFile()) keys.add(key);
            }
        } catch (JSONException ignored) {
            // An empty draft can still accept more shares.
        }
        return keys;
    }
}
