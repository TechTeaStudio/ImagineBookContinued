package io.github.jumperonjava.imaginebook.image;

import io.github.jumperonjava.imaginebook.resolvers.DownloadError;
import io.github.jumperonjava.imaginebook.resolvers.DownloadManager.State;
import io.github.jumperonjava.imaginebook.resolvers.DownloadManager.Status;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What a page says about a picture that did not load, as translation keys. Pure; drawn by {@link StatusDrawable}. */
public final class StatusText {
    public enum Role {TITLE, REASON, HINT}

    public record Line(Role role, String key, Object... args) {
    }

    private StatusText() {}

    public static List<Line> lines(Status status) {
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(Role.TITLE, "imaginebook.status.title"));
        DownloadError error = status.error();
        if (error != null) {
            lines.addAll(reasons(error));
        }
        lines.add(next(status));
        if (error != null && network(error)) lines.add(new Line(Role.HINT, "imaginebook.status.settings"));
        return lines;
    }

    /** The error of every way that was tried, each with the way itself when there were several or a proxy was used. */
    public static List<Line> reasons(DownloadError error) {
        List<Line> lines = new ArrayList<>();
        for (DownloadError each = error; each != null; each = each.also()) {
            boolean severalWays = error.also() != null;
            if (!each.route().direct()) {
                lines.add(new Line(Role.HINT, "imaginebook.route.proxy", each.route().address()));
            } else if (severalWays) {
                lines.add(new Line(Role.HINT, "imaginebook.route.direct"));
            }
            lines.add(new Line(Role.REASON, key(each), each.detail()));
        }
        return lines;
    }

    private static String key(DownloadError error) {
        String name = "imaginebook.error." + error.kind().name().toLowerCase(Locale.ROOT);
        if (error.kind() != DownloadError.Kind.HTTP) return name;
        return switch (error.detail()) {
            case "403", "404", "429" -> name + "." + error.detail();
            default -> name;
        };
    }

    private static Line next(Status status) {
        if (status.state() == State.QUEUED || status.state() == State.DOWNLOADING) {
            return new Line(Role.HINT, "imaginebook.status.retrying", status.failures() + 1, status.maxAttempts());
        }
        if (status.retryInMillis() >= 0) {
            long seconds = Math.max(1, (status.retryInMillis() + 999) / 1000);
            return new Line(Role.HINT, "imaginebook.status.retry_in", status.failures() + 1, status.maxAttempts(), seconds);
        }
        return new Line(Role.HINT, status.state() == State.OVERSIZE ? "imaginebook.status.limit" : "imaginebook.status.reopen");
    }

    /** The settings screen can help. */
    private static boolean network(DownloadError error) {
        return switch (error.kind()) {
            case TIMEOUT, REFUSED, UNKNOWN_HOST, UNREACHABLE, TLS, PROXY_DOWN, PROXY_REFUSED, PROXY_UNSET, NO_ANSWER -> true;
            default -> false;
        };
    }
}
