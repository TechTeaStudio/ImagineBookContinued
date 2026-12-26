package io.github.jumperonjava.imaginebook;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.jumperonjava.imaginebook.resolvers.DownloadManager;
import io.github.jumperonjava.imaginebook.resolvers.HttpFetcher;
import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes;
import io.github.jumperonjava.imaginebook.resolvers.RetryPolicy;
import io.github.jumperonjava.imaginebook.util.FileReadWrite;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.function.Function;

public class Config {
    public static Config INSTANCE = new Config(Imaginebook.getConfigFile());
    private static Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file;

    public Config(Path configFile) {
        this.file = configFile;
    }

    private Data get() {
        return Data.load(file);
    }
    public void mutateData(Function<Data, Data> function) {
        var data = function.apply(get());
        FileReadWrite.write(file, JSON.toJson(data));
        cached = data;
    }

    // Read by the download threads too.
    private volatile Data cached;

    /** The settings, read from the file once; the editor asks on every drag step. */
    public Data data() {
        if (cached == null) cached = get();
        return cached;
    }

    public static class Data {
        public boolean imgurAccept = false;
        /** Write Imgur and clovi pictures as a caption with an invisible code (util.HiddenImages). Off by default. */
        public boolean hideLinks = false;
        /** Write every picture as a tag with its plain web address, which the original ImagineBook and other forks read (util.ImageWriter). Off by default. */
        public boolean compatLinks = false;
        /** Move the book's page counter and arrows off a picture that covers them (util.PageControls); off leaves them where vanilla has them. */
        public boolean moveControls = true;
        /** How pictures are fetched: AUTO (the system's proxy, then directly), DIRECT, HTTP or SOCKS (the proxy below). */
        public NetworkRoutes.Mode proxyMode = NetworkRoutes.Mode.AUTO;
        public String proxyHost = "";
        public int proxyPort = 0;
        public int connectTimeoutSeconds = 10;
        public int readTimeoutSeconds = 15;
        /** Attempts while a page stays open; opening it again starts the count anew. */
        public int retryAttempts = 5;
        /** The wait after the first failure; it doubles with each one, up to a minute. */
        public int retryDelaySeconds = 3;
        /** Pictures downloaded at the same time. */
        public int maxConcurrentDownloads = 3;
        /** Downloaded pictures kept loaded as textures; the least recently shown one is unloaded first. */
        public int maxCachedImages = 256;
        /** Largest download accepted, picture or page. */
        public long maxDownloadBytes = 8 * 1024 * 1024;
        /** Longest side of a cached picture in pixels; larger pictures are scaled down. */
        public int maxImageDimension = 1024;
        /** Most frames of an animated GIF; a longer one shows the size error picture. */
        public int maxGifFrames = 240;

        public HttpFetcher.Settings network() {
            return new HttpFetcher.Settings(proxyMode, proxyHost, proxyPort, Math.max(1, connectTimeoutSeconds) * 1000,
                    Math.max(1, readTimeoutSeconds) * 1000);
        }

        public RetryPolicy retry() {
            return new RetryPolicy(Math.max(1, retryAttempts), Math.max(1, retryDelaySeconds) * 1000L);
        }

        public DownloadManager.Limits limits() {
            return new DownloadManager.Limits(Math.max(1, maxConcurrentDownloads), Math.max(1, maxCachedImages),
                    maxDownloadBytes, Math.max(1, maxImageDimension), Math.max(1, maxGifFrames));
        }

        /** The settings in the file, or the defaults when it is missing, unreadable or not valid JSON. */
        public static Data load(Path file) {
            try {
                var data = new Gson().fromJson(FileReadWrite.read(file), Data.class);
                if (data == null) return new Data();
                // Gson leaves null for a mode it does not know and for an explicit null.
                if (data.proxyMode == null) data.proxyMode = NetworkRoutes.Mode.AUTO;
                if (data.proxyHost == null) data.proxyHost = "";
                return data;
            } catch (RuntimeException e) {
                LoggerFactory.getLogger("ImagineBook").warn("Could not read {}, using the default settings: {}", file, e.toString());
                return new Data();
            }
        }
    }

}
