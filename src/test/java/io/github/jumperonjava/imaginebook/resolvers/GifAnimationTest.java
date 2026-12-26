package io.github.jumperonjava.imaginebook.resolvers;

import io.github.jumperonjava.imaginebook.resolvers.DownloadManager.Limits;
import io.github.jumperonjava.imaginebook.resolvers.DownloadManager.Response;
import io.github.jumperonjava.imaginebook.resolvers.DownloadManager.State;
import io.github.jumperonjava.imaginebook.resolvers.GifAnimation.Frame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GifAnimationTest {
    private static final int RED = 0xFFFF0000;
    private static final int BLUE = 0xFF0000FF;
    private static final int GREEN = 0xFF00FF00;
    private static final long PIXELS = 1_000_000;
    private static final URI A = URI.create("https://example.com/a.gif");

    @TempDir
    Path cache;

    /** One frame of a test GIF: a solid rectangle at an offset, with its delay in 1/100 s and its disposal method. */
    private record Part(int x, int y, int width, int height, int colour, int delay, String disposal) {
    }

    private static Part full(int width, int height, int colour) {
        return new Part(0, 0, width, height, colour, 5, "none");
    }

    private static BufferedImage solid(int width, int height, int colour) {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(new java.awt.Color(colour));
        graphics.fillRect(0, 0, width, height);
        graphics.dispose();
        return image;
    }

    private static IIOMetadataNode child(IIOMetadataNode root, String name) {
        for (var node = root.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node.getNodeName().equals(name)) return (IIOMetadataNode) node;
        }
        var created = new IIOMetadataNode(name);
        root.appendChild(created);
        return created;
    }

    private static byte[] gif(Part... parts) throws IOException {
        var out = new ByteArrayOutputStream();
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            writer.prepareWriteSequence(null);
            for (Part part : parts) {
                BufferedImage image = solid(part.width(), part.height(), part.colour());
                IIOMetadata metadata = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(image), null);
                String format = metadata.getNativeMetadataFormatName();
                var root = (IIOMetadataNode) metadata.getAsTree(format);
                var descriptor = child(root, "ImageDescriptor");
                descriptor.setAttribute("imageLeftPosition", Integer.toString(part.x()));
                descriptor.setAttribute("imageTopPosition", Integer.toString(part.y()));
                descriptor.setAttribute("imageWidth", Integer.toString(part.width()));
                descriptor.setAttribute("imageHeight", Integer.toString(part.height()));
                descriptor.setAttribute("interlaceFlag", "FALSE");
                var control = child(root, "GraphicControlExtension");
                control.setAttribute("disposalMethod", part.disposal());
                control.setAttribute("userInputFlag", "FALSE");
                control.setAttribute("transparentColorFlag", "FALSE");
                control.setAttribute("delayTime", Integer.toString(part.delay()));
                control.setAttribute("transparentColorIndex", "0");
                metadata.setFromTree(format, root);
                writer.writeToSequence(new IIOImage(image, null, metadata), null);
            }
            writer.endWriteSequence();
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static byte[] still(String format) throws IOException {
        var out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(solid(4, 4, RED), format, out));
        return out.toByteArray();
    }

    private static BufferedImage picture(Frame frame) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(frame.png()));
    }

    private DownloadManager manager(Limits limits) {
        return new DownloadManager(cache, uri -> {
            throw new IOException("unused");
        }, () -> 1_000_000, RetryPolicy.DEFAULT, limits, uri -> {
        });
    }

    private State load(Limits limits, byte[] bytes) {
        var manager = new DownloadManager(cache, uri -> new Response(bytes.length, new ByteArrayInputStream(bytes)),
                () -> 1_000_000, RetryPolicy.DEFAULT, limits, uri -> {
        });
        manager.request(A);
        assertEquals(A, manager.take());
        manager.download(A);
        return manager.request(A);
    }

    @Test
    void onlyAGifWithSeveralFramesIsAnimated() throws IOException {
        assertTrue(GifAnimation.isAnimated(gif(full(4, 4, RED), full(4, 4, BLUE))));
        assertFalse(GifAnimation.isAnimated(gif(full(4, 4, RED))));
        assertFalse(GifAnimation.isAnimated(still("png")));
        assertFalse(GifAnimation.isAnimated(still("jpg")));
        assertFalse(GifAnimation.isAnimated(new byte[]{1, 2, 3}));
    }

    @Test
    void theContainerKeepsFrameCountDelaysAndPictures() throws IOException {
        var frames = List.of(new Frame(40, new byte[]{1, 2, 3}), new Frame(250, new byte[]{9}), new Frame(100, new byte[]{7, 7}));
        byte[] packed = GifAnimation.pack(frames);
        assertTrue(GifAnimation.isPacked(packed));
        List<Frame> unpacked = GifAnimation.unpack(packed);
        assertEquals(3, unpacked.size());
        for (int i = 0; i < frames.size(); i++) {
            assertEquals(frames.get(i).delayMillis(), unpacked.get(i).delayMillis());
            assertArrayEquals(frames.get(i).png(), unpacked.get(i).png());
        }
    }

    @Test
    void aPlainPictureIsNotAContainerAndACutContainerIsRefused() throws IOException {
        assertFalse(GifAnimation.isPacked(still("png")));
        assertFalse(GifAnimation.isPacked(new byte[]{'I', 'B'}));
        byte[] packed = GifAnimation.pack(List.of(new Frame(40, new byte[]{1, 2, 3}), new Frame(40, new byte[]{4, 5, 6})));
        assertThrows(IOException.class, () -> GifAnimation.unpack(Arrays.copyOf(packed, packed.length - 2)));
    }

    @Test
    void theFrameIsChosenByElapsedTimeAndLoops() {
        int[] starts = {0, 100, 150};
        int total = 450;
        assertEquals(0, GifAnimation.frameAt(starts, total, 0));
        assertEquals(0, GifAnimation.frameAt(starts, total, 99));
        assertEquals(1, GifAnimation.frameAt(starts, total, 100));
        assertEquals(1, GifAnimation.frameAt(starts, total, 149));
        assertEquals(2, GifAnimation.frameAt(starts, total, 150));
        assertEquals(2, GifAnimation.frameAt(starts, total, 449));
        assertEquals(0, GifAnimation.frameAt(starts, total, 450));
        assertEquals(1, GifAnimation.frameAt(starts, total, 450 * 7 + 120));
        assertEquals(2, GifAnimation.frameAt(starts, total, 1_765_000_000_000L - 1_765_000_000_000L % 450 + 300));
    }

    @Test
    void aPatchFrameIsDrawnOverTheFramesBeforeIt() throws IOException {
        List<Frame> frames = GifAnimation.decode(gif(full(4, 4, RED), new Part(1, 1, 2, 2, BLUE, 5, "none")), 1024, 240, PIXELS);
        assertEquals(2, frames.size());
        BufferedImage first = picture(frames.get(0));
        BufferedImage second = picture(frames.get(1));
        assertEquals(4, second.getWidth());
        assertEquals(4, second.getHeight());
        assertEquals(RED, first.getRGB(1, 1));
        assertEquals(RED, second.getRGB(0, 0));
        assertEquals(RED, second.getRGB(3, 3));
        assertEquals(BLUE, second.getRGB(1, 1));
        assertEquals(BLUE, second.getRGB(2, 2));
    }

    @Test
    void aFrameDisposedToBackgroundLeavesAHole() throws IOException {
        List<Frame> frames = GifAnimation.decode(gif(full(4, 4, RED),
                new Part(1, 1, 2, 2, BLUE, 5, "restoreToBackgroundColor"),
                new Part(3, 3, 1, 1, GREEN, 5, "none")), 1024, 240, PIXELS);
        BufferedImage third = picture(frames.get(2));
        assertEquals(BLUE, picture(frames.get(1)).getRGB(1, 1));
        assertEquals(0, third.getRGB(1, 1) >>> 24, "the patch area is transparent again");
        assertEquals(RED, third.getRGB(0, 0));
        assertEquals(GREEN, third.getRGB(3, 3));
    }

    @Test
    void aFrameDisposedToPreviousIsTakenBackOff() throws IOException {
        List<Frame> frames = GifAnimation.decode(gif(full(4, 4, RED),
                new Part(1, 1, 2, 2, BLUE, 5, "restoreToPrevious"),
                new Part(3, 3, 1, 1, GREEN, 5, "none")), 1024, 240, PIXELS);
        BufferedImage third = picture(frames.get(2));
        assertEquals(BLUE, picture(frames.get(1)).getRGB(1, 1));
        assertEquals(RED, third.getRGB(1, 1));
        assertEquals(GREEN, third.getRGB(3, 3));
    }

    @Test
    void delaysAreReadInMillisecondsAndZeroMeansATenthOfASecond() throws IOException {
        List<Frame> frames = GifAnimation.decode(gif(new Part(0, 0, 4, 4, RED, 7, "none"), new Part(0, 0, 4, 4, BLUE, 0, "none")), 1024, 240, PIXELS);
        assertEquals(70, frames.get(0).delayMillis());
        assertEquals(100, frames.get(1).delayMillis());
    }

    @Test
    void everyFrameIsScaledToTheLongestSide() throws IOException {
        List<Frame> frames = GifAnimation.decode(gif(full(200, 100, RED), new Part(50, 25, 100, 50, BLUE, 5, "none")), 50, 240, PIXELS);
        for (Frame frame : frames) {
            assertEquals(50, picture(frame).getWidth());
            assertEquals(25, picture(frame).getHeight());
        }
        assertEquals(BLUE, picture(frames.get(1)).getRGB(25, 12));
        assertEquals(RED, picture(frames.get(1)).getRGB(2, 2));
    }

    @Test
    void moreFramesThanTheBudgetIsOversize() throws IOException {
        byte[] three = gif(full(4, 4, RED), full(4, 4, BLUE), full(4, 4, GREEN));
        assertEquals(DownloadError.Kind.OVERSIZE, assertThrows(DownloadFailedException.class, () -> GifAnimation.decode(three, 1024, 2, PIXELS)).error().kind());
        assertEquals(3, GifAnimation.decode(three, 1024, 3, PIXELS).size());
    }

    @Test
    void moreDecodedPixelsThanTheBudgetIsOversize() throws IOException {
        byte[] three = gif(full(10, 10, RED), full(10, 10, BLUE), full(10, 10, GREEN));
        assertEquals(DownloadError.Kind.OVERSIZE, assertThrows(DownloadFailedException.class, () -> GifAnimation.decode(three, 1024, 240, 299)).error().kind());
        assertEquals(3, GifAnimation.decode(three, 1024, 240, 300).size());
        assertEquals(3, GifAnimation.decode(three, 5, 240, 100).size(), "the budget counts the scaled frames");
    }

    @Test
    void anAnimatedGifIsCachedAsAContainerOfWholeFrames() throws IOException {
        assertEquals(State.READY, load(new Limits(3, 256, 8 * 1024 * 1024, 1024),
                gif(full(4, 4, RED), new Part(1, 1, 2, 2, BLUE, 20, "none"))));
        byte[] cached = Files.readAllBytes(manager(new Limits(3, 256, 8 * 1024 * 1024, 1024)).file(A));
        assertTrue(GifAnimation.isPacked(cached));
        List<Frame> frames = GifAnimation.unpack(cached);
        assertEquals(2, frames.size());
        assertEquals(200, frames.get(1).delayMillis());
        assertEquals(RED, picture(frames.get(1)).getRGB(0, 0));
        assertEquals(BLUE, picture(frames.get(1)).getRGB(1, 1));
    }

    @Test
    void aSingleFrameGifIsCachedAsAPlainPicture() throws IOException {
        var limits = new Limits(3, 256, 8 * 1024 * 1024, 1024);
        assertEquals(State.READY, load(limits, gif(full(6, 4, RED))));
        byte[] cached = Files.readAllBytes(manager(limits).file(A));
        assertFalse(GifAnimation.isPacked(cached));
        assertEquals(6, ImageIO.read(new ByteArrayInputStream(cached)).getWidth());
    }

    @Test
    void anAnimatedGifOverTheFrameBudgetShowsTheSizeError() throws IOException {
        var limits = new Limits(3, 256, 8 * 1024 * 1024, 1024, 2);
        assertEquals(State.OVERSIZE, load(limits, gif(full(4, 4, RED), full(4, 4, BLUE), full(4, 4, GREEN))));
        assertFalse(Files.exists(manager(limits).file(A)));
    }
}
