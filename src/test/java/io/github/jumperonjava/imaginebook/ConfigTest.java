package io.github.jumperonjava.imaginebook;

import io.github.jumperonjava.imaginebook.resolvers.HttpFetcher;
import io.github.jumperonjava.imaginebook.resolvers.NetworkRoutes;
import io.github.jumperonjava.imaginebook.resolvers.RetryPolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigTest {
    @TempDir
    Path dir;

    private static void assertDefaults(Config.Data data) {
        assertFalse(data.imgurAccept);
        assertFalse(data.hideLinks);
        assertFalse(data.compatLinks);
        assertTrue(data.moveControls);
        assertEquals(NetworkRoutes.Mode.AUTO, data.proxyMode);
        assertEquals(new HttpFetcher.Settings(NetworkRoutes.Mode.AUTO, "", 0, 10_000, 15_000), data.network());
        assertEquals(new RetryPolicy(5, 3_000), data.retry());
        assertEquals(3, data.maxConcurrentDownloads);
        assertEquals(256, data.maxCachedImages);
        assertEquals(8 * 1024 * 1024, data.maxDownloadBytes);
        assertEquals(1024, data.maxImageDimension);
        assertEquals(240, data.maxGifFrames);
    }

    @Test
    void theGifFrameBudgetIsReadFromTheFile() throws IOException {
        Path file = dir.resolve("imaginebook.json");
        Files.writeString(file, "{\"maxGifFrames\": 60}");
        assertEquals(60, Config.Data.load(file).maxGifFrames);
    }

    @Test
    void aFileFromBeforeTheSwitchMovesTheControlsAndASwitchedOffOneStaysOff() throws IOException {
        Path file = dir.resolve("imaginebook.json");
        Files.writeString(file, "{\"hideLinks\": true}");
        assertTrue(Config.Data.load(file).moveControls);
        Files.writeString(file, "{\"moveControls\": false}");
        assertFalse(Config.Data.load(file).moveControls);
    }

    @Test
    void theNetworkSettingsAreReadFromTheFileAndAnUnknownModeIsAutomatic() throws IOException {
        Path file = dir.resolve("imaginebook.json");
        Files.writeString(file, "{\"proxyMode\": \"SOCKS\", \"proxyHost\": \"h\", \"proxyPort\": 9, \"connectTimeoutSeconds\": 0}");
        assertEquals(new HttpFetcher.Settings(NetworkRoutes.Mode.SOCKS, "h", 9, 1_000, 15_000), Config.Data.load(file).network());
        Files.writeString(file, "{\"proxyMode\": \"TOR\", \"proxyHost\": null, \"hideLinks\": true}");
        var data = Config.Data.load(file);
        assertEquals(new HttpFetcher.Settings(NetworkRoutes.Mode.AUTO, "", 0, 10_000, 15_000), data.network());
        assertTrue(data.hideLinks, "the rest of the file is kept");
    }

    @Test
    void aMissingFileGivesTheDefaults() {
        assertDefaults(Config.Data.load(dir.resolve("imaginebook.json")));
    }

    @Test
    void aCorruptFileGivesTheDefaults() throws IOException {
        Path file = dir.resolve("imaginebook.json");
        Files.writeString(file, "{\"imgurAccept\": tr");
        assertDefaults(Config.Data.load(file));
        Files.writeString(file, "{\"maxCachedImages\": \"many\"}");
        assertDefaults(Config.Data.load(file));
        Files.writeString(file, "null");
        assertDefaults(Config.Data.load(file));
    }

    @Test
    void anUnreadableFileGivesTheDefaults() {
        assertDefaults(Config.Data.load(dir));
    }

    @Test
    void aFileFromAnOlderVersionKeepsItsSettingsAndGetsTheNewDefaults() throws IOException {
        Path file = dir.resolve("imaginebook.json");
        Files.writeString(file, "{\"imgurAccept\": true, \"hideLinks\": true}");
        Config.Data data = Config.Data.load(file);
        assertTrue(data.imgurAccept);
        assertTrue(data.hideLinks);
        assertEquals(3, data.maxConcurrentDownloads);
        assertEquals(1024, data.maxImageDimension);
    }

    @Test
    void theCompatibilitySwitchIsReadFromTheFile() throws IOException {
        Path file = dir.resolve("imaginebook.json");
        Files.writeString(file, "{\"compatLinks\": true}");
        assertTrue(Config.Data.load(file).compatLinks);
        Files.writeString(file, "{\"hideLinks\": true}");
        assertFalse(Config.Data.load(file).compatLinks, "a file from before the switch");
    }

    @Test
    void theLimitsAreReadFromTheFile() throws IOException {
        Path file = dir.resolve("imaginebook.json");
        Files.writeString(file, "{\"maxConcurrentDownloads\": 5, \"maxCachedImages\": 32, \"maxDownloadBytes\": 1048576, \"maxImageDimension\": 512}");
        Config.Data data = Config.Data.load(file);
        assertEquals(5, data.maxConcurrentDownloads);
        assertEquals(32, data.maxCachedImages);
        assertEquals(1048576, data.maxDownloadBytes);
        assertEquals(512, data.maxImageDimension);
    }
}
