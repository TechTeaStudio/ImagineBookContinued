package io.github.jumperonjava.imaginebook.resolvers;

import io.github.jumperonjava.imaginebook.Config;
import io.github.jumperonjava.imaginebook.Imaginebook;
import io.github.jumperonjava.imaginebook.image.AnimatedImage;
import io.github.jumperonjava.imaginebook.image.BookDrawable;
import io.github.jumperonjava.imaginebook.image.Image;
import io.github.jumperonjava.imaginebook.image.StatusDrawable;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Minecraft and HTTP side of picture downloads: opens connections, runs the worker threads and
 * registers textures. Every decision is {@link DownloadManager}'s.
 */
public class AsyncImageDownloader {
    public static BookDrawable ERROR_IMAGE = new Image(Identifier.fromNamespaceAndPath("imaginebook", "textures/not_loaded.png"), new Image.ImageSize(128, 128));
    public static BookDrawable SIZE_ERROR = new Image(Identifier.fromNamespaceAndPath("imaginebook", "textures/size_error.png"), new Image.ImageSize(128, 128));
    public static BookDrawable DOWNLOADING_IMAGE = new Image(Identifier.fromNamespaceAndPath("imaginebook", "textures/downloading.png"), new Image.ImageSize(128, 128));
    public static BookDrawable URI_INVALID_ERROR = new Image(Identifier.fromNamespaceAndPath("imaginebook", "textures/invalid_url.png"), new Image.ImageSize(128, 128));

    //here is why it is not URI but string
    //https://www.reddit.com/r/java/comments/qi8yu8/hint_to_myself_and_other_poor_souls_dont_use/
    public Map<String, BookDrawable> downloadedImages = new HashMap<>();

    private DownloadManager manager;
    private int workers;

    /** Built on the first request, not with the class: the settings file is read here. */
    private DownloadManager manager() {
        if (manager == null) {
            var config = Config.INSTANCE.data();
            var fetcher = new HttpFetcher(() -> Config.INSTANCE.data().network(), SystemProxy::find);
            manager = new DownloadManager(Imaginebook.getCachePath(), fetcher, System::currentTimeMillis,
                    config.retry(), config.limits(), this::unload);
            startWorkers();
        }
        return manager;
    }

    /** One thread per allowed download; the manager keeps the ones too many idle after the limit is lowered. */
    private void startWorkers() {
        DownloadManager served = manager;
        for (; workers < Config.INSTANCE.data().limits().maxConcurrentDownloads(); workers++) {
            Thread worker = new Thread(() -> downloadThread(served), "ImagineBook image downloader " + (workers + 1));
            worker.setDaemon(true);
            worker.start();
        }
    }

    /** After the settings changed: they apply at once, and every picture that failed is tried again. */
    public void applySettings() {
        if (manager == null) return;
        var config = Config.INSTANCE.data();
        manager.configure(config.limits(), config.retry());
        startWorkers();
    }

    /** Downloading, failed, refused or a bad link: something stands in for the picture. */
    public static boolean isPlaceholder(BookDrawable drawable) {
        return drawable instanceof StatusDrawable || drawable == ERROR_IMAGE || drawable == DOWNLOADING_IMAGE
                || drawable == SIZE_ERROR || drawable == URI_INVALID_ERROR;
    }

    private static BookDrawable badLink(String link) {
        var error = new DownloadError(DownloadError.Kind.BAD_LINK, link, NetworkRoutes.Route.DIRECT);
        return new StatusDrawable(new DownloadManager.Status(DownloadManager.State.FAILED, 1, 1, error, -1), URI_INVALID_ERROR);
    }

    private static Identifier identifier(URI uri) {
        return Identifier.fromNamespaceAndPath(Imaginebook.MOD_ID, "cache/" + DownloadManager.key(uri));
    }

    private static void downloadThread(DownloadManager manager) {
        while (true) {
            try {
                URI uri = manager.take();
                if (uri == null) {
                    Thread.sleep(50);
                    continue;
                }
                manager.download(uri);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Throwable e) {
                Imaginebook.LOGGER.error("Image downloader failed: {}", e.toString());
            }
        }
    }

    private void unload(URI uri) {
        BookDrawable image = downloadedImages.remove(uri.toString());
        if (image instanceof AnimatedImage animated) {
            animated.getIdentifiers().forEach(Minecraft.getInstance().getTextureManager()::release);
        } else if (image != null) {
            Minecraft.getInstance().getTextureManager().release(identifier(uri));
        }
    }

    private static BookDrawable load(byte[] file, URI uri) throws IOException {
        if (!GifAnimation.isPacked(file)) return register(new ByteArrayInputStream(file), identifier(uri));
        List<GifAnimation.Frame> frames = GifAnimation.unpack(file);
        var identifiers = new ArrayList<Identifier>();
        int[] delays = new int[frames.size()];
        try {
            Image.ImageSize size = null;
            for (int i = 0; i < frames.size(); i++) {
                Identifier frame = identifier(uri).withSuffix("/frame_" + i);
                size = register(new ByteArrayInputStream(frames.get(i).png()), frame).getSize();
                identifiers.add(frame);
                delays[i] = frames.get(i).delayMillis();
            }
            return new AnimatedImage(identifiers, delays, size);
        } catch (RuntimeException e) {
            identifiers.forEach(Minecraft.getInstance().getTextureManager()::release);
            throw e;
        }
    }

    public BookDrawable requestTexture(String URIStr) {

        URI URI = null;
        try {
            URI = new URL(URIStr).toURI();
        } catch (MalformedURLException | URISyntaxException e) {
            return badLink(URIStr);
        }

        var manager = manager();
        switch (manager.request(URI)) {
            case READY:
                BookDrawable image = downloadedImages.get(URI.toString());
                if (image == null) {
                    try {
                        image = load(Files.readAllBytes(manager.file(URI)), URI);
                    } catch (IOException | RuntimeException e) {
                        Imaginebook.LOGGER.warn("Cached image could not be loaded ({}): {}", URI, e.toString());
                        manager.discard(URI);
                        return ERROR_IMAGE;
                    }
                    downloadedImages.put(URI.toString(), image);
                }
                return image;
            default:
                var status = manager.status(URI);
                if (status.failures() == 0 && status.state() != DownloadManager.State.OVERSIZE) return DOWNLOADING_IMAGE;
                return new StatusDrawable(status, status.state() == DownloadManager.State.OVERSIZE ? SIZE_ERROR : ERROR_IMAGE);
        }
    }

    public static BookDrawable register(InputStream texture, Identifier identifier) {
        NativeImage nativeImage = toNativeImage(texture);

        var backedTestTexture = new DynamicTexture(identifier::toString, nativeImage);

        Minecraft.getInstance().getTextureManager().register(identifier, backedTestTexture);
        return new Image(identifier, new Image.ImageSize(nativeImage.getWidth(), nativeImage.getHeight()));
    }

    public static NativeImage toNativeImage(InputStream file) {
        try {
            NativeImage nativeImage = NativeImage.read((file));
            (file).close();
            return nativeImage;
        } catch (Exception e) {
            throw new RuntimeException(String.format("problem registring texture"));
        }
    }

}
