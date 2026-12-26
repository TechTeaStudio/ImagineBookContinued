package io.github.jumperonjava.imaginebook.resolvers;

import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes.Route;

import javax.net.ssl.SSLException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.file.FileSystemException;
import java.util.Locale;

/**
 * Why a picture did not load, in a form the book can show: what happened, on which way, and what the
 * other way said when both were tried. {@code detail} is the status code, the size limit or the
 * original message.
 */
public record DownloadError(Kind kind, String detail, Route route, DownloadError also) {
    public enum Kind {
        /** The connection itself, on a direct way. */
        TIMEOUT, REFUSED, UNKNOWN_HOST, UNREACHABLE, TLS,
        /** The proxy does not answer, will not pass the request on, or is not filled in. */
        PROXY_DOWN, PROXY_REFUSED, PROXY_UNSET,
        /** The site was reached but gave no picture. */
        NO_ANSWER, HTTP, REMOVED, NOT_IMAGE, BROKEN, OVERSIZE,
        BAD_LINK, DISK, OTHER
    }

    public DownloadError(Kind kind, String detail, Route route) {
        this(kind, detail, route, null);
    }

    public static DownloadError http(int status, Route route) {
        return new DownloadError(Kind.HTTP, String.valueOf(status), route);
    }

    public DownloadError withAlso(DownloadError other) {
        return new DownloadError(kind, detail, route, other);
    }

    public static DownloadError of(Throwable e, Route route) {
        if (e instanceof DownloadFailedException known) return known.error();
        String message = e.getMessage() == null || e.getMessage().isBlank() ? e.getClass().getSimpleName() : e.getMessage();
        return new DownloadError(kind(e, message.toLowerCase(Locale.ROOT), !route.direct()), message, route);
    }

    private static Kind kind(Throwable e, String message, boolean proxied) {
        if (proxied && (message.contains("tunnel") || message.contains("socks"))) return Kind.PROXY_REFUSED;
        if (e instanceof SocketTimeoutException && !message.contains("connect")) return Kind.NO_ANSWER;
        // Through a proxy the only connection this side makes is the one to the proxy.
        if (e instanceof SocketTimeoutException) return proxied ? Kind.PROXY_DOWN : Kind.TIMEOUT;
        if (e instanceof NoRouteToHostException) return proxied ? Kind.PROXY_DOWN : Kind.UNREACHABLE;
        if (e instanceof ConnectException) return proxied ? Kind.PROXY_DOWN : Kind.REFUSED;
        if (e instanceof UnknownHostException) return proxied ? Kind.PROXY_DOWN : Kind.UNKNOWN_HOST;
        if (e instanceof SSLException) return Kind.TLS;
        if (e instanceof FileSystemException) return Kind.DISK;
        return Kind.OTHER;
    }

    /** Trying again by itself is pointless: the link, the file or the settings have to change first. */
    public boolean permanent() {
        return switch (kind) {
            case NOT_IMAGE, OVERSIZE, REMOVED, BAD_LINK, PROXY_UNSET -> true;
            case HTTP -> detail.startsWith("4") && !detail.equals("408") && !detail.equals("429");
            default -> false;
        };
    }

    /** Another way to the same address may do better: the connection failed, or the site turns this one away. */
    boolean worthAnotherRoute() {
        return switch (kind) {
            case TIMEOUT, REFUSED, UNKNOWN_HOST, UNREACHABLE, TLS, PROXY_DOWN, PROXY_REFUSED, NO_ANSWER, OTHER -> true;
            case HTTP -> detail.equals("403") || detail.equals("429") || detail.equals("451") || detail.startsWith("5");
            default -> false;
        };
    }

    /** One line for the log. */
    public String describe() {
        return kind + (detail.isBlank() ? "" : " (" + detail + ")") + (route.direct() ? " directly" : " through " + route.address())
                + (also == null ? "" : "; " + also.describe());
    }
}
