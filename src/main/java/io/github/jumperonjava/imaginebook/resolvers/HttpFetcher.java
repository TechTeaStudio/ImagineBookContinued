package io.github.jumperonjava.imaginebook.resolvers;

import io.github.jumperonjava.imaginebook.resolvers.DownloadError.Kind;
import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes.Mode;
import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes.Route;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLConnection;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Opens an address by the ways the settings allow ({@link NetworkRoutes}), one after another until one
 * answers, and names the failure when none does. The settings are read for every download, so a change
 * needs no restart.
 */
public final class HttpFetcher implements DownloadManager.Fetcher {
    public record Settings(Mode mode, String proxyHost, int proxyPort, int connectMillis, int readMillis) {
    }

    /** A connection check that succeeded: by which way, and how long it took. */
    public record Probe(Route route, long millis) {
    }

    private record Opened(URLConnection connection, Route route) {
    }

    static final String USER_AGENT = "ImagineBook-Surpassed (Minecraft client mod)";
    /** Imgur sends whoever asks for a deleted picture here. */
    private static final String REMOVED = "/removed.png";

    private final Supplier<Settings> settings;
    private final Function<URI, Optional<Route>> systemProxy;

    public HttpFetcher(Supplier<Settings> settings, Function<URI, Optional<Route>> systemProxy) {
        this.settings = settings;
        this.systemProxy = systemProxy;
    }

    @Override
    public DownloadManager.Response fetch(URI uri) throws IOException {
        Opened opened = open(uri);
        var connection = opened.connection();
        if (connection.getURL().getPath().equals(REMOVED) && !REMOVED.equals(uri.getPath())) {
            connection.getInputStream().close();
            throw new DownloadFailedException(new DownloadError(Kind.REMOVED, "", opened.route()));
        }
        return new DownloadManager.Response(connection.getContentLengthLong(), connection.getInputStream());
    }

    public Probe probe(URI uri) throws IOException {
        long started = System.nanoTime();
        Opened opened = open(uri);
        opened.connection().getInputStream().close();
        return new Probe(opened.route(), (System.nanoTime() - started) / 1_000_000);
    }

    private Opened open(URI uri) throws IOException {
        Settings now = settings.get();
        var system = now.mode() == Mode.AUTO ? systemProxy.apply(uri) : Optional.<Route>empty();
        DownloadError first = null;
        for (Route route : NetworkRoutes.routes(now.mode(), now.proxyHost(), now.proxyPort(), system)) {
            DownloadError error;
            try {
                return new Opened(open(uri, route, now), route);
            } catch (IOException | RuntimeException e) {
                error = DownloadError.of(e, route);
            }
            first = first == null ? error : first.withAlso(error);
            if (!error.worthAnotherRoute()) break;
        }
        throw new DownloadFailedException(first);
    }

    private static URLConnection open(URI uri, Route route, Settings settings) throws IOException {
        URLConnection connection = uri.toURL().openConnection(route.proxy());
        connection.setConnectTimeout(settings.connectMillis());
        connection.setReadTimeout(settings.readMillis());
        connection.setRequestProperty("User-Agent", USER_AGENT);
        if (connection instanceof HttpURLConnection http) {
            int status = http.getResponseCode();
            if (status >= 400) {
                http.disconnect();
                throw new DownloadFailedException(DownloadError.http(status, route));
            }
        }
        connection.getInputStream();
        return connection;
    }
}
