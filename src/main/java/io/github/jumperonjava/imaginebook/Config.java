package io.github.jumperonjava.imaginebook;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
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

    private Data cached;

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

        /** The settings in the file, or the defaults when it is missing, unreadable or not valid JSON. */
        public static Data load(Path file) {
            try {
                var data = new Gson().fromJson(FileReadWrite.read(file), Data.class);
                return data == null ? new Data() : data;
            } catch (RuntimeException e) {
                LoggerFactory.getLogger("ImagineBook").warn("Could not read {}, using the default settings: {}", file, e.toString());
                return new Data();
            }
        }
    }

}
