package io.github.jumperonjava.imaginebook.resolvers;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * By which way a picture may be fetched: directly or through a proxy. Pure: it reads the settings and
 * the text in which Windows or the environment names a proxy; {@link SystemProxy} supplies that text.
 */
public final class NetworkRoutes {
    /** AUTO: the system's proxy first, then directly. A proxy the player names (HTTP, SOCKS) is never bypassed. */
    public enum Mode {AUTO, DIRECT, HTTP, SOCKS}

    /** {@code type} is DIRECT, HTTP or SOCKS; a direct route has no host. */
    public record Route(Proxy.Type type, String host, int port) {
        public static final Route DIRECT = new Route(Proxy.Type.DIRECT, "", 0);

        public static Route http(String host, int port) {
            return new Route(Proxy.Type.HTTP, host, port);
        }

        public static Route socks(String host, int port) {
            return new Route(Proxy.Type.SOCKS, host, port);
        }

        public boolean direct() {
            return type == Proxy.Type.DIRECT;
        }

        public Proxy proxy() {
            return direct() ? Proxy.NO_PROXY : new Proxy(type, new InetSocketAddress(host, port));
        }

        public String address() {
            return direct() ? "" : host + ":" + port;
        }
    }

    private NetworkRoutes() {}

    public static boolean validProxy(String host, int port) {
        return host != null && !host.isBlank() && port > 0 && port <= 65535;
    }

    /** The ways to try, in order. */
    public static List<Route> routes(Mode mode, String host, int port, Optional<Route> system) throws DownloadFailedException {
        if (mode == Mode.DIRECT) return List.of(Route.DIRECT);
        if (mode == Mode.HTTP || mode == Mode.SOCKS) {
            if (!validProxy(host, port)) {
                throw new DownloadFailedException(new DownloadError(DownloadError.Kind.PROXY_UNSET, "", Route.DIRECT));
            }
            return List.of(mode == Mode.HTTP ? Route.http(host.strip(), port) : Route.socks(host.strip(), port));
        }
        List<Route> routes = new ArrayList<>();
        system.filter(route -> !route.direct()).ifPresent(routes::add);
        routes.add(Route.DIRECT);
        return routes;
    }

    /**
     * The proxy in Windows' internet settings for an address. {@code server} is {@code host:port} for
     * everything, or {@code http=..;https=..;socks=..}; either may carry a scheme, as Hiddify writes it.
     * {@code override} lists the addresses that go directly, with {@code *} and {@code <local>}.
     */
    public static Optional<Route> windows(String server, String override, URI uri) {
        if (server == null || server.isBlank() || bypassed(override, ";", uri)) return Optional.empty();
        String common = null, own = null, socks = null;
        for (String part : server.split("[;\\s]+")) {
            int equals = part.indexOf('=');
            if (equals < 0) {
                common = part;
                continue;
            }
            String scheme = part.substring(0, equals).toLowerCase(Locale.ROOT), address = part.substring(equals + 1);
            if (scheme.equals(uri.getScheme())) own = address;
            else if (scheme.equals("socks")) socks = "socks://" + address;
        }
        return parse(own != null ? own : common != null ? common : socks);
    }

    /** The proxy in the environment, as Linux and macOS programs read it. */
    public static Optional<Route> environment(UnaryOperator<String> variable, URI uri) {
        if (bypassed(either(variable, "no_proxy"), ",", uri)) return Optional.empty();
        String own = either(variable, uri.getScheme() + "_proxy");
        return parse(own != null ? own : either(variable, "all_proxy"));
    }

    private static String either(UnaryOperator<String> variable, String name) {
        String value = variable.apply(name);
        return value != null ? value : variable.apply(name.toUpperCase(Locale.ROOT));
    }

    private static Optional<Route> parse(String address) {
        if (address == null) return Optional.empty();
        String rest = address.strip();
        boolean socks = false;
        int scheme = rest.indexOf("://");
        if (scheme >= 0) {
            socks = rest.substring(0, scheme).toLowerCase(Locale.ROOT).startsWith("socks");
            rest = rest.substring(scheme + 3);
        }
        rest = rest.substring(rest.lastIndexOf('@') + 1).replaceAll("/.*$", "");
        int colon = rest.lastIndexOf(':');
        if (colon <= 0) return Optional.empty();
        try {
            String host = rest.substring(0, colon);
            int port = Integer.parseInt(rest.substring(colon + 1));
            if (!validProxy(host, port)) return Optional.empty();
            return Optional.of(socks ? Route.socks(host, port) : Route.http(host, port));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private static boolean bypassed(String list, String separator, URI uri) {
        String host = uri.getHost();
        if (list == null || host == null) return false;
        for (String each : list.split(separator)) {
            String pattern = each.strip().toLowerCase(Locale.ROOT);
            if (pattern.isEmpty()) continue;
            if (pattern.equals("<local>")) {
                if (!host.contains(".")) return true;
                continue;
            }
            if (pattern.startsWith(".")) pattern = "*" + pattern;
            String regex = ("\\Q" + pattern + "\\E").replace("*", "\\E.*\\Q");
            if (host.toLowerCase(Locale.ROOT).matches(regex)) return true;
        }
        return false;
    }
}
