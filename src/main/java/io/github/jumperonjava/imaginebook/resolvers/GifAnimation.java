package io.github.jumperonjava.imaginebook.resolvers;

import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/**
 * Animated GIFs without Minecraft: telling one from a still picture, decoding it into whole frames and
 * keeping those frames in the one cache file of its address.
 *
 * <p>The cache file of an animation is {@code "IBGIF1"}, the frame count, then for every frame its delay
 * in milliseconds, the length of its PNG and the PNG itself; the numbers are big-endian ints.
 */
public final class GifAnimation {
    public record Frame(int delayMillis, byte[] png) {
    }

    /** All frames of one animation together may hold this many pixels after scaling; so may its canvas before. */
    static final long MAX_PIXELS = 32_000_000;
    static final int DEFAULT_DELAY_MILLIS = 100;

    private static final byte[] MAGIC = "IBGIF1".getBytes(StandardCharsets.US_ASCII);

    private GifAnimation() {
    }

    /** False for anything that is not a readable GIF with more than one frame. */
    static boolean isAnimated(byte[] bytes) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) return false;
            ImageReader reader = readers.next();
            try {
                if (!"gif".equalsIgnoreCase(reader.getFormatName())) return false;
                reader.setInput(in, false, true);
                return reader.getNumImages(true) > 1;
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /**
     * Every frame as the whole picture the viewer sees at that moment, its longest side at most
     * {@code maxDimension}. The frame count and the canvas are checked before any pixel is decoded.
     */
    static List<Frame> decode(byte[] bytes, int maxDimension, int maxFrames, long maxPixels) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
            try {
                reader.setInput(in, false, false);
                int count = reader.getNumImages(true);
                if (count > maxFrames) {
                    throw new DownloadManager.OversizeException("animation of " + count + " frames exceeds the " + maxFrames + " frame limit");
                }
                Node screen = reader.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0");
                int width = number(screen, "LogicalScreenDescriptor", "logicalScreenWidth");
                int height = number(screen, "LogicalScreenDescriptor", "logicalScreenHeight");
                if (width <= 0 || height <= 0) {
                    width = reader.getWidth(0);
                    height = reader.getHeight(0);
                }
                if ((long) width * height > maxPixels) {
                    throw new DownloadManager.OversizeException("animation of " + width + "x" + height + " pixels is too large");
                }
                var canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                var frames = new ArrayList<Frame>();
                for (int i = 0; i < count; i++) {
                    BufferedImage patch = reader.read(i);
                    Node tree = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                    int x = number(tree, "ImageDescriptor", "imageLeftPosition");
                    int y = number(tree, "ImageDescriptor", "imageTopPosition");
                    String disposal = attribute(tree, "GraphicControlExtension", "disposalMethod");
                    int delay = number(tree, "GraphicControlExtension", "delayTime") * 10;

                    BufferedImage before = "restoreToPrevious".equals(disposal) ? copy(canvas) : null;
                    Graphics2D graphics = canvas.createGraphics();
                    graphics.drawImage(patch, x, y, null);
                    BufferedImage shown = DownloadManager.scaled(canvas, maxDimension);
                    if ((long) count * shown.getWidth() * shown.getHeight() > maxPixels) {
                        graphics.dispose();
                        throw new DownloadManager.OversizeException("animation of " + count + " frames of "
                                + shown.getWidth() + "x" + shown.getHeight() + " pixels is too large");
                    }
                    frames.add(new Frame(delay <= 0 ? DEFAULT_DELAY_MILLIS : delay, DownloadManager.png(shown)));
                    if ("restoreToBackgroundColor".equals(disposal)) {
                        graphics.setComposite(AlphaComposite.Clear);
                        graphics.fillRect(x, y, patch.getWidth(), patch.getHeight());
                    }
                    graphics.dispose();
                    if (before != null) canvas = before;
                }
                return frames;
            } finally {
                reader.dispose();
            }
        }
    }

    private static BufferedImage copy(BufferedImage image) {
        var copy = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        copy.setData(image.getData());
        return copy;
    }

    private static String attribute(Node root, String element, String name) {
        for (Node node = root.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (!node.getNodeName().equals(element)) continue;
            Node value = node.getAttributes().getNamedItem(name);
            return value == null ? null : value.getNodeValue();
        }
        return null;
    }

    private static int number(Node root, String element, String name) {
        String value = attribute(root, element, name);
        return value == null ? 0 : Integer.parseInt(value);
    }

    static byte[] pack(List<Frame> frames) throws IOException {
        var bytes = new ByteArrayOutputStream();
        var out = new DataOutputStream(bytes);
        out.write(MAGIC);
        out.writeInt(frames.size());
        for (Frame frame : frames) {
            out.writeInt(frame.delayMillis());
            out.writeInt(frame.png().length);
            out.write(frame.png());
        }
        return bytes.toByteArray();
    }

    static boolean isPacked(byte[] bytes) {
        return bytes.length >= MAGIC.length && Arrays.equals(bytes, 0, MAGIC.length, MAGIC, 0, MAGIC.length);
    }

    static List<Frame> unpack(byte[] bytes) throws IOException {
        var in = new DataInputStream(new ByteArrayInputStream(bytes));
        in.skipBytes(MAGIC.length);
        int count = in.readInt();
        if (count <= 0) throw new IOException("An animation without frames.");
        var frames = new ArrayList<Frame>();
        for (int i = 0; i < count; i++) {
            int delay = in.readInt();
            int length = in.readInt();
            if (delay <= 0 || length < 0 || length > in.available()) throw new IOException("A damaged animation file.");
            byte[] png = new byte[length];
            in.readFully(png);
            frames.add(new Frame(delay, png));
        }
        return frames;
    }

    /** The frame shown {@code elapsedMillis} into an endless loop: {@code starts} are the frames' start times in one pass of {@code totalMillis}. */
    public static int frameAt(int[] starts, int totalMillis, long elapsedMillis) {
        long position = Math.floorMod(elapsedMillis, (long) totalMillis);
        int frame = 0;
        while (frame + 1 < starts.length && starts[frame + 1] <= position) frame++;
        return frame;
    }
}
