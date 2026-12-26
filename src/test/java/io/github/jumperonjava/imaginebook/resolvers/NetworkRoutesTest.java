package io.github.jumperonjava.imaginebook.resolvers;

import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes.Mode;
import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes.Route;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.Proxy;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NetworkRoutesTest {
    private static final URI IMGUR = URI.create("https://i.imgur.com/a.png");
    private static final URI PLAIN = URI.create("http://example.com/a.png");
    private static final Route VPN = Route.http("127.0.0.1", 12334);

    private static Optional<Route> windows(String server) {
        return NetworkRoutes.windows(server, "", IMGUR);
    }

    @Test
    void automaticGoesThroughTheSystemProxyFirstAndDirectlySecond() throws IOException {
        assertEquals(List.of(VPN, Route.DIRECT), NetworkRoutes.routes(Mode.AUTO, "", 0, Optional.of(VPN)));
        assertEquals(List.of(Route.DIRECT), NetworkRoutes.routes(Mode.AUTO, "", 0, Optional.empty()));
    }

    @Test
    void aProxyThePlayerChoseIsNeverBypassed() throws IOException {
        assertEquals(List.of(Route.socks("10.0.0.2", 1080)), NetworkRoutes.routes(Mode.SOCKS, " 10.0.0.2 ", 1080, Optional.of(VPN)));
        assertEquals(List.of(Route.http("proxy.lan", 8080)), NetworkRoutes.routes(Mode.HTTP, "proxy.lan", 8080, Optional.empty()));
        assertThrows(DownloadFailedException.class, () -> NetworkRoutes.routes(Mode.HTTP, " ", 8080, Optional.of(VPN)));
        assertThrows(DownloadFailedException.class, () -> NetworkRoutes.routes(Mode.HTTP, "proxy.lan", 0, Optional.of(VPN)));
    }

    @Test
    void directModeIgnoresTheSystemProxy() throws IOException {
        assertEquals(List.of(Route.DIRECT), NetworkRoutes.routes(Mode.DIRECT, "proxy.lan", 8080, Optional.of(VPN)));
    }

    @Test
    void windowsWritesItsProxyInSeveralForms() {
        assertEquals(Optional.of(VPN), windows("127.0.0.1:12334"));
        assertEquals(Optional.of(VPN), windows("http://127.0.0.1:12334"));            // as Hiddify writes it
        assertEquals(Optional.of(Route.http("b", 2)), windows("http=a:1;https=b:2;socks=c:3"));
        assertEquals(Optional.of(Route.http("a", 1)), NetworkRoutes.windows("http=a:1;https=b:2", "", PLAIN));
        assertEquals(Optional.of(Route.socks("c", 3)), windows("socks=c:3"));
        assertEquals(Optional.of(Route.socks("c", 3)), windows("socks5://c:3"));
        assertEquals(Optional.empty(), windows("ftp=c:3"));
        assertEquals(Optional.empty(), windows(""));
        assertEquals(Optional.empty(), windows("nonsense"));
    }

    @Test
    void windowsExceptionsGoDirect() {
        assertEquals(Optional.empty(), NetworkRoutes.windows("a:1", "localhost;*.imgur.com", IMGUR));
        assertEquals(Optional.of(Route.http("a", 1)), NetworkRoutes.windows("a:1", "localhost;127.*;<local>", IMGUR));
        assertEquals(Optional.empty(), NetworkRoutes.windows("a:1", "<local>", URI.create("http://nas/a.png")));
    }

    @Test
    void otherSystemsNameTheirProxyInTheEnvironment() {
        assertEquals(Optional.of(VPN), NetworkRoutes.environment(Map.of("https_proxy", "http://127.0.0.1:12334/")::get, IMGUR));
        assertEquals(Optional.of(Route.socks("s", 9)), NetworkRoutes.environment(Map.of("ALL_PROXY", "socks5h://s:9")::get, IMGUR));
        assertEquals(Optional.empty(), NetworkRoutes.environment(Map.of("https_proxy", "a:1", "no_proxy", "localhost,.imgur.com")::get, IMGUR));
        assertEquals(Optional.empty(), NetworkRoutes.environment(Map.of("http_proxy", "a:1")::get, IMGUR));
    }

    @Test
    void theProxyItselfResolvesTheAddress() {
        assertEquals(Proxy.Type.HTTP, VPN.proxy().type());
        assertEquals(Proxy.Type.SOCKS, Route.socks("c", 3).proxy().type());
        assertEquals(Proxy.NO_PROXY, Route.DIRECT.proxy());
        assertEquals("127.0.0.1:12334", VPN.address());
    }
}
