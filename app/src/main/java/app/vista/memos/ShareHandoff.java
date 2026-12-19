package app.vista.memos;

import android.content.Context;
import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class ShareHandoff {
    final String id = UUID.randomUUID().toString();
    final String origin;
    final String text;
    final List<Uri> photos;
    final String payload;
    private final Map<String, File> files;

    ShareHandoff(Context context, ServerAddress server, String text, List<Uri> images) {
        origin = server.origin;
        this.text = text;
        ArrayList<Uri> available = new ArrayList<>();
        JSONArray descriptors = new JSONArray();
        Map<String, File> paths = new LinkedHashMap<>();
        for (Uri image : images) {
            File file = SharedImageProvider.fileFor(context, image);
            if (file == null) continue;
            String mime = SharedImageProvider.mimeOf(file.getName());
            if (mime == null || !mime.startsWith("image/")) continue;

            // These one-time URLs are served only by this WebView while the draft is being filled.
            String url = origin + "/.memos-android/share/" + id + "/" + available.size();
            Map<String, Object> descriptor = new LinkedHashMap<>();
            descriptor.put("url", url);
            descriptor.put("name", file.getName());
            descriptor.put("size", file.length());
            descriptors.put(new JSONObject(descriptor));
            paths.put(url, file);
            available.add(image);
        }
        files = Collections.unmodifiableMap(paths);
        photos = Collections.unmodifiableList(available);
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("text", text);
        values.put("photos", descriptors);
        payload = new JSONObject(values).toString().replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
    }

    WebResourceResponse intercept(WebResourceRequest request) {
        if (request.isForMainFrame() || !"GET".equals(request.getMethod())) return null;
        File file = files.get(request.getUrl().toString());
        if (file == null) return null;
        try {
            return new WebResourceResponse(SharedImageProvider.mimeOf(file.getName()), null, 200, "OK",
                    Collections.singletonMap("Cache-Control", "no-store"), new FileInputStream(file));
        } catch (FileNotFoundException exception) {
            return null;
        }
    }
}
