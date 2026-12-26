package io.github.jumperonjava.imaginebook.resolvers;

import io.github.jumperonjava.imaginebook.resolvers.DownloadManager.Limits;
import io.github.jumperonjava.imaginebook.resolvers.DownloadManager.Response;
import io.github.jumperonjava.imaginebook.resolvers.DownloadManager.State;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DownloadManagerTest {
    private static final long SECOND = 1000;
    private static final Limits LIMITS = new Limits(3, 256, 8 * 1024 * 1024, 1024);
    private static final URI A = URI.create("https://example.com/a.png");
    private static final URI B = URI.create("https://example.com/b.png");
    private static final URI C = URI.create("https://example.com/c.png");
    private static final URI D = URI.create("https://example.com/d.png");

    @TempDir
    Path cache;

    private long now = 1_000_000;
    private final Map<URI, Response> responses = new HashMap<>();
    private final Map<URI, Integer> fetches = new HashMap<>();
    private final Map<URI, DownloadError> errors = new HashMap<>();
    private final List<URI> evicted = new ArrayList<>();

    private Response fetch(URI uri) throws IOException {
        fetches.merge(uri, 1, Integer::sum);
        Response response = responses.get(uri);
        if (errors.containsKey(uri)) throw new DownloadFailedException(errors.get(uri));
        if (response == null) throw new IOException("dead host");
        return response;
    }

    private int fetches(URI uri) {
        return fetches.getOrDefault(uri, 0);
    }

    private DownloadManager manager(Limits limits) {
        return manager(limits, RetryPolicy.DEFAULT);
    }

    private DownloadManager manager(Limits limits, RetryPolicy retry) {
        return new DownloadManager(cache, this::fetch, () -> now, retry, limits, evicted::add);
    }

    private static byte[] png(int width, int height) throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB), "png", out);
        return out.toByteArray();
    }

    private void serve(URI uri, byte[] bytes) {
        responses.put(uri, new Response(bytes.length, new ByteArrayInputStream(bytes)));
    }

    private static void load(DownloadManager manager, URI uri) {
        manager.request(uri);
        assertEquals(uri, manager.take());
        manager.download(uri);
    }

    @Test
    void aPictureRequestedOnManyFramesIsFetchedOnce() throws IOException {
        var manager = manager(LIMITS);
        serve(A, png(4, 4));
        for (int frame = 0; frame < 10; frame++) assertEquals(State.QUEUED, manager.request(A));
        assertEquals(A, manager.take());
        for (int frame = 0; frame < 10; frame++) assertEquals(State.DOWNLOADING, manager.request(A));
        assertNull(manager.take(), "a download in flight is not queued again");
        manager.download(A);
        for (int frame = 0; frame < 10; frame++) assertEquals(State.READY, manager.request(A));
        assertNull(manager.take());
        assertEquals(1, fetches(A));
    }

    @Test
    void aDeclaredOversizeIsRejectedBeforeTheBodyIsRead() {
        var manager = manager(new Limits(3, 256, 100, 1024));
        var body = new InputStream() {
            int reads;

            @Override
            public int read() {
                reads++;
                return 0;
            }
        };
        responses.put(A, new Response(101, body));
        load(manager, A);
        assertEquals(State.OVERSIZE, manager.request(A));
        assertEquals(0, body.reads);
    }

    @Test
    void anOversizeResponseIsTerminal() {
        var manager = manager(new Limits(3, 256, 100, 1024));
        responses.put(A, new Response(-1, new ByteArrayInputStream(new byte[101])));
        load(manager, A);
        assertEquals(State.OVERSIZE, manager.request(A));
        now += 60 * 60 * SECOND;
        assertEquals(State.OVERSIZE, manager.request(A));
        assertNull(manager.take());
        assertEquals(1, fetches(A));
        assertFalse(Files.exists(manager.file(A)));
    }

    @Test
    void aPictureWithTooManyPixelsIsOversizeWithoutBeingDecoded() throws IOException {
        var manager = manager(LIMITS);
        serve(A, pngHeader(30_000, 30_000));
        load(manager, A);
        assertEquals(State.OVERSIZE, manager.request(A));
    }

    /** The page is on the screen for this long: it asks for its picture on every frame, here ten a second. */
    private State watch(DownloadManager manager, URI uri, long millis) {
        State state = manager.request(uri);
        for (long shown = 0; shown < millis; shown += 100) {
            now += 100;
            state = manager.request(uri);
        }
        return state;
    }

    private void failAgain(DownloadManager manager, URI uri) {
        assertEquals(uri, manager.take());
        manager.download(uri);
    }

    @Test
    void aFailedPictureIsTriedAgainWhileThePageIsOpenThenLeftAlone() {
        var manager = manager(LIMITS, new RetryPolicy(3, 3 * SECOND));
        load(manager, A);
        assertEquals(State.FAILED, watch(manager, A, 2900));
        assertEquals(State.QUEUED, watch(manager, A, 100));
        failAgain(manager, A);
        assertEquals(State.FAILED, watch(manager, A, 5900));
        assertEquals(State.QUEUED, watch(manager, A, 100));
        failAgain(manager, A);
        assertEquals(State.FAILED, watch(manager, A, 600 * SECOND));
        assertNull(manager.take());
        assertEquals(3, fetches(A));
    }

    @Test
    void openingTheBookAgainGivesAFailedPictureNewAttempts() throws IOException {
        var manager = manager(LIMITS, new RetryPolicy(1, 3 * SECOND));
        load(manager, A);
        assertEquals(State.FAILED, watch(manager, A, 60 * SECOND));
        now += 2 * SECOND;                                       // the book is closed, nobody asks
        assertEquals(State.QUEUED, manager.request(A));
        assertEquals(0, manager.status(A).failures());
        serve(A, png(4, 4));
        failAgain(manager, A);
        assertEquals(State.READY, manager.request(A));
    }

    @Test
    void newSettingsGiveEveryFailedPictureNewAttempts() {
        var manager = manager(LIMITS, new RetryPolicy(1, 3 * SECOND));
        load(manager, A);
        manager.request(B);
        manager.configure(LIMITS, new RetryPolicy(7, SECOND));
        assertEquals(State.QUEUED, manager.request(A));
        assertEquals(7, manager.status(A).maxAttempts());
    }

    @Test
    void aFailureThatCannotChangeIsNotRepeatedWhileThePageIsOpen() {
        errors.put(A, DownloadError.http(404, NetworkRoutes.Route.DIRECT));
        var manager = manager(LIMITS);
        load(manager, A);
        assertEquals(State.FAILED, watch(manager, A, 600 * SECOND));
        assertEquals(1, fetches(A));
        assertEquals(-1, manager.status(A).retryInMillis());
    }

    @Test
    void theStatusSaysWhatFailedAndWhenTheNextAttemptIs() {
        errors.put(A, new DownloadError(DownloadError.Kind.REFUSED, "Connection refused", NetworkRoutes.Route.DIRECT));
        var manager = manager(LIMITS, new RetryPolicy(5, 3 * SECOND));
        load(manager, A);
        watch(manager, A, SECOND);
        var status = manager.status(A);
        assertEquals(DownloadError.Kind.REFUSED, status.error().kind());
        assertEquals(1, status.failures());
        assertEquals(5, status.maxAttempts());
        assertEquals(2 * SECOND, status.retryInMillis());
    }

    @Test
    void aPageWithoutAPictureAndATooLargeFileAreNamed() {
        var manager = manager(new Limits(3, 256, 100, 1024));
        serve(A, "<html>no picture</html>".getBytes(StandardCharsets.UTF_8));
        load(manager, A);
        assertEquals(DownloadError.Kind.NOT_IMAGE, manager.status(A).error().kind());
        serve(B, new byte[101]);
        load(manager, B);
        assertEquals(DownloadError.Kind.OVERSIZE, manager.status(B).error().kind());
    }

    @Test
    void addressesThatDifferOnlyInTheQueryAreCachedApart() throws IOException {
        URI one = URI.create("https://example.com/image?id=1");
        URI two = URI.create("https://example.com/image?id=2");
        assertNotEquals(DownloadManager.key(one), DownloadManager.key(two));
        assertEquals(DownloadManager.key(one), DownloadManager.key(URI.create("https://example.com/image?id=1")));

        var manager = manager(LIMITS);
        serve(one, png(3, 5));
        serve(two, png(7, 9));
        load(manager, one);
        load(manager, two);
        assertNotEquals(manager.file(one), manager.file(two));
        assertEquals(3, ImageIO.read(manager.file(one).toFile()).getWidth());
        assertEquals(7, ImageIO.read(manager.file(two).toFile()).getWidth());
    }

    @Test
    void aCachedPictureIsNotFetchedAgainAfterARestart() throws IOException {
        serve(A, png(4, 4));
        load(manager(LIMITS), A);
        responses.clear();

        var restarted = manager(LIMITS);
        assertEquals(State.READY, restarted.request(A));
        assertNull(restarted.take());
        assertEquals(1, fetches(A));
    }

    @Test
    void aFileCachedUnderTheOldNameIsStillRead() throws IOException {
        Path old = cache.resolve("example.com").resolve("/a.png".hashCode() + ".cache");
        Files.createDirectories(old.getParent());
        Files.write(old, png(4, 4));

        var manager = manager(LIMITS);
        assertEquals(State.READY, manager.request(URI.create("https://Example.com/a.png")));
        assertEquals(old, manager.file(URI.create("https://Example.com/a.png")));
        assertEquals(0, fetches.size());
    }

    @Test
    void aTruncatedDownloadIsNeverReady() throws IOException {
        var manager = manager(LIMITS);
        byte[] whole = png(64, 64);
        responses.put(A, new Response(whole.length, new ByteArrayInputStream(Arrays.copyOf(whole, whole.length / 2))));
        load(manager, A);
        assertEquals(State.FAILED, manager.request(A));
        assertFalse(Files.exists(manager.file(A)));
        try (var files = Files.list(cache)) {
            assertEquals(0, files.count(), "no partial file is left behind");
        }
        assertEquals(State.QUEUED, manager(LIMITS).request(A), "a restart does not find a picture either");
    }

    @Test
    void aConnectionThatBreaksMidwayIsNeverReady() throws IOException {
        var manager = manager(LIMITS);
        byte[] whole = png(64, 64);
        var breaking = new InputStream() {
            int position;

            @Override
            public int read() throws IOException {
                if (position >= whole.length / 2) throw new IOException("connection reset");
                return whole[position++] & 0xFF;
            }
        };
        responses.put(A, new Response(-1, breaking));
        load(manager, A);
        assertEquals(State.FAILED, manager.request(A));
        assertFalse(Files.exists(manager.file(A)));
    }

    @Test
    void noMoreThanTheConfiguredNumberDownloadAtOnce() throws IOException {
        var manager = manager(new Limits(2, 256, 8 * 1024 * 1024, 1024));
        serve(A, png(4, 4));
        manager.request(A);
        manager.request(B);
        manager.request(C);
        assertEquals(A, manager.take());
        assertEquals(B, manager.take());
        assertNull(manager.take(), "two are downloading already");
        assertEquals(State.QUEUED, manager.request(C));

        manager.download(A);
        assertEquals(C, manager.take());
        assertNull(manager.take());
    }

    @Test
    void overTheCacheCapTheLeastRecentlyUsedPictureIsEvicted() throws IOException {
        var manager = manager(new Limits(3, 2, 8 * 1024 * 1024, 1024));
        for (URI uri : List.of(A, B, C, D)) serve(uri, png(4, 4));
        load(manager, A);
        manager.request(A);
        load(manager, B);
        manager.request(B);
        assertEquals(List.of(), evicted);

        load(manager, C);
        assertEquals(State.READY, manager.request(C));
        assertEquals(List.of(A), evicted);

        manager.request(B);
        load(manager, D);
        manager.request(D);
        assertEquals(List.of(A, C), evicted, "B was used after C");

        assertEquals(State.READY, manager.request(A), "an evicted picture comes back from its file");
        assertEquals(1, fetches(A));
    }

    @Test
    void aQueuedPictureNobodyAsksForAnyMoreIsDropped() throws IOException {
        var manager = manager(LIMITS);
        serve(A, png(4, 4));
        manager.request(A);
        now += 6 * SECOND;
        assertNull(manager.take());
        assertEquals(0, fetches(A));

        assertEquals(State.QUEUED, manager.request(A), "asking again queues it again");
        assertEquals(A, manager.take());
    }

    @Test
    void aLargePictureIsCachedScaledDown() throws IOException {
        var manager = manager(LIMITS);
        serve(A, png(3000, 1500));
        load(manager, A);
        assertEquals(State.READY, manager.request(A));
        BufferedImage cached = ImageIO.read(manager.file(A).toFile());
        assertEquals(1024, cached.getWidth());
        assertEquals(512, cached.getHeight());
    }

    @Test
    void aSmallPictureKeepsItsSize() throws IOException {
        var manager = manager(LIMITS);
        serve(A, png(300, 150));
        load(manager, A);
        BufferedImage cached = ImageIO.read(manager.file(A).toFile());
        assertEquals(300, cached.getWidth());
        assertEquals(150, cached.getHeight());
    }

    @Test
    void aPageIsFollowedToItsPreviewPictureOnce() throws IOException {
        var manager = manager(LIMITS);
        URI page = URI.create("https://clovi.ru/post/12207");
        URI picture = URI.create("https://clovi.ru/media/12207.png");
        serve(page, "<html><head><meta property=\"og:image\" content=\"/media/12207.png\"></head></html>".getBytes(StandardCharsets.UTF_8));
        serve(picture, png(8, 6));
        load(manager, page);
        assertEquals(State.READY, manager.request(page));
        assertEquals(8, ImageIO.read(manager.file(page).toFile()).getWidth());
        assertEquals(1, fetches(page));
        assertEquals(1, fetches(picture));
    }

    @Test
    void aPreviewThatIsItselfAPageFails() {
        var manager = manager(LIMITS);
        URI page = URI.create("https://clovi.ru/post/1");
        URI next = URI.create("https://clovi.ru/post/2");
        serve(page, "<meta property=\"og:image\" content=\"/post/2\">".getBytes(StandardCharsets.UTF_8));
        serve(next, "<meta property=\"og:image\" content=\"/post/1\">".getBytes(StandardCharsets.UTF_8));
        load(manager, page);
        assertEquals(State.FAILED, manager.request(page));
        assertEquals(1, fetches(page));
        assertEquals(1, fetches(next));
    }

    @Test
    void aCachedFileThatCannotBeUsedIsDiscardedAndRetried() throws IOException {
        Files.write(cache.resolve(DownloadManager.key(A) + ".cache"), new byte[]{1, 2, 3});
        var manager = manager(LIMITS);
        assertEquals(State.READY, manager.request(A));
        manager.discard(A);
        assertEquals(State.FAILED, manager.request(A));
        assertFalse(Files.exists(manager.file(A)));
        now += 30 * SECOND;
        assertEquals(State.QUEUED, manager.request(A));
    }

    /** A PNG signature and header that claim a size, with no pixel data behind them. */
    private static byte[] pngHeader(int width, int height) throws IOException {
        var header = new ByteArrayOutputStream();
        var fields = new DataOutputStream(header);
        fields.writeBytes("IHDR");
        fields.writeInt(width);
        fields.writeInt(height);
        fields.write(new byte[]{8, 6, 0, 0, 0});
        var crc = new CRC32();
        crc.update(header.toByteArray());

        var out = new ByteArrayOutputStream();
        var png = new DataOutputStream(out);
        png.write(new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});
        png.writeInt(13);
        png.write(header.toByteArray());
        png.writeInt((int) crc.getValue());
        return out.toByteArray();
    }
}
