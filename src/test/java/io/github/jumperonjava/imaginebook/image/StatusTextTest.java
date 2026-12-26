package io.github.jumperonjava.imaginebook.image;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.jumperonjava.imaginebook.image.StatusText.Line;
import io.github.jumperonjava.imaginebook.resolvers.DownloadError;
import io.github.jumperonjava.imaginebook.resolvers.DownloadError.Kind;
import io.github.jumperonjava.imaginebook.resolvers.DownloadManager.State;
import io.github.jumperonjava.imaginebook.resolvers.DownloadManager.Status;
import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes.Route;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatusTextTest {
    private static final Route VPN = Route.http("127.0.0.1", 12334);

    private static List<String> keys(List<Line> lines) {
        return lines.stream().map(Line::key).toList();
    }

    private static Status failed(DownloadError error, int failures, long retryIn) {
        return new Status(State.FAILED, failures, 5, error, retryIn);
    }

    @Test
    void bothWaysAreNamedWhenBothFailed() {
        var error = new DownloadError(Kind.PROXY_DOWN, "", VPN).withAlso(new DownloadError(Kind.REFUSED, "", Route.DIRECT));
        var lines = StatusText.lines(failed(error, 1, 2_100));
        assertEquals(List.of("imaginebook.status.title", "imaginebook.route.proxy", "imaginebook.error.proxy_down", "imaginebook.route.direct",
                "imaginebook.error.refused", "imaginebook.status.retry_in", "imaginebook.status.settings"), keys(lines));
        assertArrayEquals(new Object[]{"127.0.0.1:12334"}, lines.get(1).args());
    }

    @Test
    void theCountdownRoundsUpAndCountsTheComingAttempt() {
        var lines = StatusText.lines(failed(new DownloadError(Kind.REFUSED, "", Route.DIRECT), 2, 2_100));
        assertArrayEquals(new Object[]{3, 5, 3L}, lines.get(2).args());
    }

    @Test
    void whenNoAttemptIsLeftThePageSaysHowToTryAgain() {
        assertTrue(keys(StatusText.lines(failed(DownloadError.http(404, Route.DIRECT), 1, -1))).contains("imaginebook.status.reopen"));
        assertFalse(keys(StatusText.lines(failed(DownloadError.http(404, Route.DIRECT), 1, -1))).contains("imaginebook.status.settings"));
        var large = new Status(State.OVERSIZE, 0, 5, new DownloadError(Kind.OVERSIZE, "8 MB", Route.DIRECT), -1);
        assertTrue(keys(StatusText.lines(large)).contains("imaginebook.status.limit"));
    }

    /** A missing key would show the player a raw name instead of the reason. */
    @Test
    void everyErrorAndEveryStatusHasItsTextInEveryLanguage() throws IOException {
        try (var files = Files.list(Path.of("src/main/resources/assets/imaginebook/lang"))) {
            for (Path file : files.toList()) {
                JsonObject lang = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                for (Kind kind : Kind.values()) {
                    for (String detail : List.of("403", "404", "429", "500")) {
                        var error = new DownloadError(kind, detail, Route.DIRECT);
                        for (long retryIn : new long[]{-1, 1_000}) {
                            for (State state : List.of(State.QUEUED, State.FAILED, State.OVERSIZE)) {
                                for (String key : keys(StatusText.lines(new Status(state, 1, 5, error, retryIn)))) {
                                    assertTrue(lang.has(key), file.getFileName() + " has no " + key);
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
