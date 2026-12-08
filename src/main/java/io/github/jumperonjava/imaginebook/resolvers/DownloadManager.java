package io.github.jumperonjava.imaginebook.resolvers;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Decides what happens to every picture address: one state per address, the cache file name, when a
 * failure may be retried and how many downloads and loaded pictures are allowed at once. It knows
 * nothing about Minecraft or HTTP: {@link AsyncImageDownloader} supplies the connection and the textures.
 *
 * <p>An address is absent until the page asks for it, then QUEUED, DOWNLOADING while a worker holds it,
 * and READY, FAILED or OVERSIZE when the worker is done. FAILED goes back to QUEUED when
 * {@link RetryPolicy} allows; OVERSIZE never does. READY means a complete file is in the cache.
 */
public final class DownloadManager {
    public enum State {QUEUED, DOWNLOADING, READY, FAILED, OVERSIZE}

    public interface Fetcher {
        Response fetch(URI uri) throws IOException;
    }

    /** The body of an answer and its declared length, -1 when the server did not say. */
    public record Response(long contentLength, InputStream body) {
    }

    public record Limits(int maxConcurrentDownloads, int maxCachedImages, long maxDownloadBytes, int maxImageDimension, int maxGifFrames) {
        public Limits(int maxConcurrentDownloads, int maxCachedImages, long maxDownloadBytes, int maxImageDimension) {
            this(maxConcurrentDownloads, maxCachedImages, maxDownloadBytes, maxImageDimension, 240);
        }
    }

    static final class OversizeException extends IOException {
        OversizeException(String message) {
            super(message);
        }
    }

    /** A queued download is dropped when no page has asked for it for this long: the book was closed. */
    static final long STALE_MILLIS = 5_000;
    /** A picture claiming more pixels than this is refused before it is decoded. */
    static final long MAX_SOURCE_PIXELS = 64_000_000;

    private static final Logger LOGGER = LoggerFactory.getLogger("ImagineBook");

    private static final class Entry {
        State state;
        int failures;
        long lastFailure;
        long lastRequested;
        /** Place in the queue while QUEUED, recency of use while READY. */
        long order;
    }

    private final Map<URI, Entry> entries = new ConcurrentHashMap<>();
    private final Path cacheDir;
    private final Fetcher fetcher;
    private final LongSupplier clock;
    private final RetryPolicy retry;
    private final Limits limits;
    private final Consumer<URI> evicted;
    private long counter;

    /** {@code evicted} is told, inside {@link #request}, which loaded picture to let go of. */
    public DownloadManager(Path cacheDir, Fetcher fetcher, LongSupplier clock, RetryPolicy retry, Limits limits, Consumer<URI> evicted) {
        this.cacheDir = cacheDir;
        this.fetcher = fetcher;
        this.clock = clock;
        this.retry = retry;
        this.limits = limits;
        this.evicted = evicted;
    }

    /** SHA-1 of the whole address, so a query string or a port gives another file. */
    public static String key(URI uri) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(uri.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * The cache file of an address. Files written by earlier versions are named after the host and the hash of the
     * path; such a file is still used for an address without a query, the only kind it names unambiguously.
     */
    public Path file(URI uri) {
        Path file = newFile(uri);
        if (uri.getQuery() == null && uri.getHost() != null && uri.getPath() != null && !Files.exists(file)) {
            Path old = cacheDir.resolve(uri.getHost().toLowerCase()).resolve(uri.getPath().hashCode() + ".cache");
            if (Files.exists(old)) return old;
        }
        return file;
    }

    private Path newFile(URI uri) {
        return cacheDir.resolve(key(uri) + ".cache");
    }

    /** Called for every picture on every frame it is drawn. */
    public synchronized State request(URI uri) {
        long now = clock.getAsLong();
        Entry entry = entries.computeIfAbsent(uri, added -> {
            Entry fresh = new Entry();
            fresh.state = Files.exists(file(added)) ? State.READY : State.QUEUED;
            fresh.order = ++counter;
            return fresh;
        });
        entry.lastRequested = now;
        if (entry.state == State.FAILED && retry.mayRetry(entry.failures, entry.lastFailure, now)) {
            entry.state = State.QUEUED;
            entry.order = ++counter;
        }
        if (entry.state == State.READY) {
            entry.order = ++counter;
            evictLeastRecentlyUsed();
        }
        return entry.state;
    }

    public synchronized int failures(URI uri) {
        Entry entry = entries.get(uri);
        return entry == null ? 0 : entry.failures;
    }

    /** The next address for a worker, now DOWNLOADING, or null when nothing waits or the limit is reached. */
    public synchronized URI take() {
        long now = clock.getAsLong();
        int downloading = 0;
        URI next = null;
        long nextOrder = 0;
        for (Iterator<Map.Entry<URI, Entry>> all = entries.entrySet().iterator(); all.hasNext(); ) {
            Map.Entry<URI, Entry> each = all.next();
            Entry entry = each.getValue();
            if (entry.state == State.DOWNLOADING) downloading++;
            if (entry.state != State.QUEUED) continue;
            if (now - entry.lastRequested > STALE_MILLIS) {
                if (entry.failures == 0) all.remove();
                else entry.state = State.FAILED;
                continue;
            }
            if (next == null || entry.order < nextOrder) {
                next = each.getKey();
                nextOrder = entry.order;
            }
        }
        if (next == null || downloading >= limits.maxConcurrentDownloads()) return null;
        entries.get(next).state = State.DOWNLOADING;
        return next;
    }

    /** Runs on a worker for an address handed out by {@link #take}; the address stays DOWNLOADING until this returns. */
    public void download(URI uri) {
        Path part = cacheDir.resolve(key(uri) + ".part");
        State result;
        try {
            byte[] bytes = fetch(uri);
            // A page instead of a picture (a clovi.ru post, an Imgur page): follow its preview picture,
            // once, under the same limits. The result is cached under the page's address.
            if (!PagePreview.looksLikeImage(bytes)) {
                var page = PagePreview.find(new String(bytes, StandardCharsets.UTF_8), uri);
                if (page.isPresent()) bytes = fetch(page.get());
            }
            byte[] cached = GifAnimation.isAnimated(bytes)
                    ? GifAnimation.pack(GifAnimation.decode(bytes, limits.maxImageDimension(), limits.maxGifFrames(), GifAnimation.MAX_PIXELS))
                    : toCachedPng(bytes, limits.maxImageDimension());
            Files.createDirectories(cacheDir);
            Files.write(part, cached);
            Files.move(part, newFile(uri), StandardCopyOption.ATOMIC_MOVE);
            result = State.READY;
        } catch (OversizeException e) {
            LOGGER.warn("Image refused ({}): {}", uri, e.getMessage());
            result = State.OVERSIZE;
        } catch (Throwable e) {
            LOGGER.warn("Image download failed ({}): {}", uri, e.toString());
            result = State.FAILED;
        }
        if (result != State.READY) {
            try {
                Files.deleteIfExists(part);
            } catch (IOException e) {
                LOGGER.error("Failed to clean up incomplete file: {}", part);
            }
        }
        finish(uri, result);
    }

    private synchronized void finish(URI uri, State result) {
        Entry entry = entries.get(uri);
        if (result == State.FAILED) {
            entry.failures++;
            entry.lastFailure = clock.getAsLong();
        }
        entry.state = result;
        entry.order = ++counter;
    }

    /** A READY file that could not be loaded as a texture: delete it and treat it as a failed download. */
    public synchronized void discard(URI uri) {
        Entry entry = entries.get(uri);
        if (entry == null || entry.state != State.READY) return;
        try {
            Files.deleteIfExists(file(uri));
        } catch (IOException e) {
            LOGGER.error("Failed to delete unusable file for {}", uri);
        }
        entry.failures++;
        entry.lastFailure = clock.getAsLong();
        entry.state = State.FAILED;
    }

    private void evictLeastRecentlyUsed() {
        while (true) {
            int ready = 0;
            URI oldest = null;
            long oldestOrder = 0;
            for (Map.Entry<URI, Entry> each : entries.entrySet()) {
                Entry entry = each.getValue();
                if (entry.state != State.READY) continue;
                ready++;
                if (oldest == null || entry.order < oldestOrder) {
                    oldest = each.getKey();
                    oldestOrder = entry.order;
                }
            }
            if (ready <= limits.maxCachedImages()) return;
            entries.remove(oldest);
            evicted.accept(oldest);
        }
    }

    private byte[] fetch(URI uri) throws IOException {
        long max = limits.maxDownloadBytes();
        Response response = fetcher.fetch(uri);
        try (InputStream in = response.body()) {
            if (response.contentLength() > max) {
                throw new OversizeException("declared size " + response.contentLength() + " exceeds the " + max + " byte limit");
            }
            var out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            long total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > max) throw new OversizeException("size exceeds the " + max + " byte limit");
                out.write(buffer, 0, read);
            }
            if (total < response.contentLength()) {
                throw new IOException("incomplete: " + total + " of " + response.contentLength() + " bytes");
            }
            return out.toByteArray();
        }
    }

    /** The picture as PNG, its longest side at most {@code maxDimension}. Its size is read before any pixel. */
    static byte[] toCachedPng(byte[] bytes, int maxDimension) throws IOException {
        BufferedImage image;
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw new IOException("The input stream does not contain a valid image.");
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if ((long) width * height > MAX_SOURCE_PIXELS) {
                    throw new OversizeException("picture of " + width + "x" + height + " pixels is too large");
                }
                ImageReadParam param = reader.getDefaultReadParam();
                int step = Math.max(1, Math.max(width, height) / maxDimension);
                param.setSourceSubsampling(step, step, 0, 0);
                image = reader.read(0, param);
            } finally {
                reader.dispose();
            }
        }
        return png(scaled(image, maxDimension));
    }

    /** The picture itself when its longest side fits {@code maxDimension}, else a smaller copy. */
    static BufferedImage scaled(BufferedImage image, int maxDimension) {
        int longest = Math.max(image.getWidth(), image.getHeight());
        if (longest <= maxDimension) return image;
        int width = Math.max(1, Math.round((float) image.getWidth() * maxDimension / longest));
        int height = Math.max(1, Math.round((float) image.getHeight() * maxDimension / longest));
        var scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = scaled.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(image, 0, 0, width, height, null);
        graphics.dispose();
        return scaled;
    }

    static byte[] png(BufferedImage image) throws IOException {
        var png = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", png)) throw new IOException("Failed to write the image in PNG format.");
        return png.toByteArray();
    }
}
