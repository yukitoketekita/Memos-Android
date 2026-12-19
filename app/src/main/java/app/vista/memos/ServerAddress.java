package app.vista.memos;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

final class ServerAddress {
    final String url;
    final String origin;

    private ServerAddress(String url, String origin) {
        this.url = url;
        this.origin = origin;
    }

    static ServerAddress parse(String input) {
        String value = input.trim();
        if (value.isEmpty()) return null;
        if (!value.contains("://")) value = "https://" + value;

        URI uri = httpUri(value);
        if (uri == null || uri.getRawQuery() != null || uri.getRawFragment() != null) return null;
        String origin = originOf(uri);
        String path = uri.normalize().getRawPath();
        return new ServerAddress(origin + (path.isEmpty() ? "/" : path), origin);
    }

    boolean contains(String url) {
        URI uri = httpUri(url);
        return uri != null && origin.equals(originOf(uri));
    }

    static URI httpUri(String url) {
        if (url == null) return null;
        try {
            URI uri = new URI(url).parseServerAuthority();
            if (!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) return null;
            if (uri.getHost() == null || uri.getUserInfo() != null || uri.getPort() == 0 || uri.getPort() > 65535) return null;
            return uri;
        } catch (URISyntaxException exception) {
            return null;
        }
    }

    private static String originOf(URI uri) {
        String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        int port = uri.getPort();
        boolean defaultPort = port < 0 || (scheme.equals("https") ? port == 443 : port == 80);
        return scheme + "://" + host + (defaultPort ? "" : ":" + port);
    }
}
