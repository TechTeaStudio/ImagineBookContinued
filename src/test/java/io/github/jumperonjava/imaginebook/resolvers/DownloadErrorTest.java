package io.github.jumperonjava.imaginebook.resolvers;

import io.github.jumperonjava.imaginebook.resolvers.DownloadError.Kind;
import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes.Route;
import org.junit.jupiter.api.Test;

import javax.net.ssl.SSLHandshakeException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.file.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DownloadErrorTest {
    private static final Route VPN = Route.http("127.0.0.1", 12334);

    private static Kind direct(Throwable e) {
        return DownloadError.of(e, Route.DIRECT).kind();
    }

    private static Kind proxied(Throwable e) {
        return DownloadError.of(e, VPN).kind();
    }

    @Test
    void everyWayAConnectionFailsHasItsOwnName() {
        assertEquals(Kind.REFUSED, direct(new ConnectException("Connection refused: getsockopt")));
        assertEquals(Kind.TIMEOUT, direct(new SocketTimeoutException("Connect timed out")));
        assertEquals(Kind.NO_ANSWER, direct(new SocketTimeoutException("Read timed out")));
        assertEquals(Kind.UNKNOWN_HOST, direct(new UnknownHostException("i.imgur.com")));
        assertEquals(Kind.UNREACHABLE, direct(new NoRouteToHostException("No route to host")));
        assertEquals(Kind.TLS, direct(new SSLHandshakeException("PKIX path building failed")));
        assertEquals(Kind.DISK, direct(new AccessDeniedException("cache")));
        assertEquals(Kind.OTHER, direct(new SocketException("Connection reset")));
    }

    @Test
    void aProxyThatIsOffIsNotMistakenForTheSite() {
        assertEquals(Kind.PROXY_DOWN, proxied(new ConnectException("Connection refused: getsockopt")));
        assertEquals(Kind.PROXY_DOWN, proxied(new SocketTimeoutException("Connect timed out")));
        assertEquals(Kind.PROXY_DOWN, proxied(new UnknownHostException("proxy.lan")));
        assertEquals(Kind.PROXY_REFUSED, proxied(new IOException("Unable to tunnel through proxy. Proxy returns \"HTTP/1.1 503 Service Unavailable\"")));
        assertEquals(Kind.PROXY_REFUSED, DownloadError.of(new SocketException("SOCKS server general failure"), Route.socks("c", 3)).kind());
        assertEquals(Kind.NO_ANSWER, proxied(new SocketTimeoutException("Read timed out")));
    }

    @Test
    void onlyWhatCanChangeIsTriedAgain() {
        assertFalse(DownloadError.http(404, Route.DIRECT).permanent() == false, "a missing picture stays missing");
        assertTrue(DownloadError.http(403, Route.DIRECT).permanent());
        assertFalse(DownloadError.http(429, Route.DIRECT).permanent());
        assertFalse(DownloadError.http(503, Route.DIRECT).permanent());
        assertTrue(new DownloadError(Kind.NOT_IMAGE, "", Route.DIRECT).permanent());
        assertFalse(new DownloadError(Kind.REFUSED, "", Route.DIRECT).permanent());
    }

    @Test
    void theOriginalMessageIsKeptForTheDetails() {
        assertEquals("Connection reset", DownloadError.of(new SocketException("Connection reset"), Route.DIRECT).detail());
        assertEquals("StackOverflowError", DownloadError.of(new StackOverflowError(), Route.DIRECT).detail());
    }
}
