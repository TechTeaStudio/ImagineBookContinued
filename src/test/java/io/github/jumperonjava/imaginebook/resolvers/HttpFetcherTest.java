package io.github.jumperonjava.imaginebook.resolvers;

import com.sun.net.httpserver.HttpServer;
import io.github.jumperonjava.imaginebook.resolvers.DownloadError.Kind;
import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes.Mode;
import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes.Route;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Against real sockets on the loopback: a site, and an HTTP proxy that is just another server seeing the full address. */
class HttpFetcherTest {
    private static final byte[] PICTURE = {1, 2, 3};
    private HttpServer site;
    private HttpServer proxy;
    private final List<String> seenBySite = new CopyOnWriteArrayList<>();
    private final List<String> seenByProxy = new CopyOnWriteArrayList<>();
    private int proxyStatus = 200;

    @BeforeEach
    void start() throws IOException {
        site = server(seenBySite, () -> 200);
        site.createContext("/gone", exchange -> {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        site.createContext("/moved", exchange -> {
            exchange.getResponseHeaders().add("Location", "/removed.png");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        proxy = server(seenByProxy, () -> proxyStatus);
    }

    private static HttpServer server(List<String> seen, java.util.function.IntSupplier status) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            seen.add(exchange.getRequestURI().toString());
            int code = status.getAsInt();
            exchange.sendResponseHeaders(code, code == 200 ? PICTURE.length : -1);
            if (code == 200) exchange.getResponseBody().write(PICTURE);
            exchange.close();
        });
        server.start();
        return server;
    }

    @AfterEach
    void stop() {
        site.stop(0);
        proxy.stop(0);
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + site.getAddress().getPort() + path);
    }

    private Route throughProxy() {
        return Route.http("127.0.0.1", proxy.getAddress().getPort());
    }

    /** A port nobody listens on: it was free a moment ago. */
    private static int deadPort() throws IOException {
        try (var socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        }
    }

    private static HttpFetcher fetcher(Mode mode, String host, int port, Route system) {
        return new HttpFetcher(() -> new HttpFetcher.Settings(mode, host, port, 2_000, 2_000), uri -> Optional.ofNullable(system));
    }

    @Test
    void automaticUsesTheSystemProxy() throws IOException {
        try (var body = fetcher(Mode.AUTO, "", 0, throughProxy()).fetch(uri("/a.png")).body()) {
            assertArrayEquals(PICTURE, body.readAllBytes());
        }
        assertEquals(List.of(uri("/a.png").toString()), seenByProxy);
        assertTrue(seenBySite.isEmpty());
    }

    @Test
    void automaticFallsBackToTheDirectWayWhenTheProxyIsOff() throws IOException {
        var fetcher = fetcher(Mode.AUTO, "", 0, Route.http("127.0.0.1", deadPort()));
        try (var body = fetcher.fetch(uri("/a.png")).body()) {
            assertArrayEquals(PICTURE, body.readAllBytes());
        }
        assertEquals(List.of("/a.png"), seenBySite);
    }

    @Test
    void automaticGoesDirectWhenTheProxysAddressIsBlockedByTheSite() throws IOException {
        proxyStatus = 429;
        fetcher(Mode.AUTO, "", 0, throughProxy()).fetch(uri("/a.png")).body().close();
        assertEquals(List.of("/a.png"), seenBySite);
    }

    @Test
    void aChosenProxyThatIsOffIsReportedAndNotBypassed() throws IOException {
        int port = deadPort();
        var failed = assertThrows(DownloadFailedException.class, () -> fetcher(Mode.HTTP, "127.0.0.1", port, null).fetch(uri("/a.png")));
        assertEquals(Kind.PROXY_DOWN, failed.error().kind());
        assertEquals("127.0.0.1:" + port, failed.error().route().address());
        assertNull(failed.error().also());
        assertTrue(seenBySite.isEmpty());
    }

    @Test
    void whenEveryRouteFailsEachIsNamed() throws IOException {
        URI dead = URI.create("http://127.0.0.1:" + deadPort() + "/a.png");
        var failed = assertThrows(DownloadFailedException.class,
                () -> fetcher(Mode.AUTO, "", 0, Route.http("127.0.0.1", deadPort())).fetch(dead));
        assertEquals(Kind.PROXY_DOWN, failed.error().kind());
        assertEquals(Kind.REFUSED, failed.error().also().kind());
    }

    @Test
    void theAnswersStatusIsTheError() {
        var failed = assertThrows(DownloadFailedException.class, () -> fetcher(Mode.DIRECT, "", 0, null).fetch(uri("/gone")));
        assertEquals(Kind.HTTP, failed.error().kind());
        assertEquals("404", failed.error().detail());
    }

    @Test
    void imgursPictureForARemovedPictureIsAnError() {
        var failed = assertThrows(DownloadFailedException.class, () -> fetcher(Mode.DIRECT, "", 0, null).fetch(uri("/moved")));
        assertEquals(Kind.REMOVED, failed.error().kind());
    }

    @Test
    void theConnectionCheckNamesTheRouteThatWorked() throws IOException {
        assertEquals(throughProxy(), fetcher(Mode.AUTO, "", 0, throughProxy()).probe(uri("/removed.png")).route());
        assertEquals(Route.DIRECT, fetcher(Mode.DIRECT, "", 0, throughProxy()).probe(uri("/removed.png")).route());
    }
}
