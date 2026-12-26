package io.github.jumperonjava.imaginebook.resolvers;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;
import io.github.jumperonjava.imaginebook.Imaginebook;
import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes.Route;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.URI;
import java.util.Optional;

/**
 * The proxy browsers use on this computer. Java looks at it only when the game is started with
 * {@code -Djava.net.useSystemProxies=true}, so the Windows setting is read here directly; it is read for
 * every download, because VPN clients switch it on and off.
 */
public final class SystemProxy {
    private static final String KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings";

    private SystemProxy() {}

    public static Optional<Route> find(URI uri) {
        Optional<Route> java = fromJava(uri);
        if (java.isPresent()) return java;
        if (Platform.isWindows()) return fromWindows(uri);
        return NetworkRoutes.environment(System::getenv, uri);
    }

    /** A proxy given to the game itself with -Dhttps.proxyHost or -Djava.net.useSystemProxies. */
    private static Optional<Route> fromJava(URI uri) {
        try {
            for (Proxy proxy : ProxySelector.getDefault().select(uri)) {
                if (proxy.type() != Proxy.Type.DIRECT && proxy.address() instanceof InetSocketAddress address) {
                    return Optional.of(new Route(proxy.type(), address.getHostString(), address.getPort()));
                }
            }
        } catch (RuntimeException e) {
            Imaginebook.LOGGER.debug("No proxy from Java: {}", e.toString());
        }
        return Optional.empty();
    }

    private static Optional<Route> fromWindows(URI uri) {
        try {
            if (!Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, KEY, "ProxyEnable")
                    || Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER, KEY, "ProxyEnable") == 0) {
                return Optional.empty();
            }
            return NetworkRoutes.windows(text("ProxyServer"), text("ProxyOverride"), uri);
        } catch (RuntimeException | LinkageError e) {
            Imaginebook.LOGGER.debug("Windows proxy settings could not be read: {}", e.toString());
            return Optional.empty();
        }
    }

    private static String text(String name) {
        return Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, KEY, name)
                ? Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, KEY, name) : "";
    }
}
