package io.github.jumperonjava.imaginebook;

import io.github.jumperonjava.imaginebook.image.ImageData;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ImageSerializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("ImagineBook");
    /** The legacy binary format stores positions as shorts. */
    private static final float MAX_POSITION = Short.MAX_VALUE;
    /** 0.01 %, the smallest size a tag can spell, and 100000 %. */
    private static final float MIN_FRACTION = 0.0001f;
    private static final float MAX_FRACTION = 1000;

    public static List<ImageData> deserializeImageMetadata(byte[] data) {
        var buf = ByteBuffer.wrap(data);
        var format = buf.getShort();

        var images = new ArrayList<ImageData>();
        var amount = buf.get();
        for (int i = 0; i < amount; i++) {
            var image = new ImageData();
            images.add(image);
            var urlsize = buf.get() & 0xFF;
            var urlbytes = new byte[urlsize];
            buf.get(urlbytes);
            image.setUrl(new String(urlbytes, StandardCharsets.UTF_8));
            var usedBytes = 0;
            //count from here
            image.x = buf.getShort();
            usedBytes += 2;
            image.y = buf.getShort();
            usedBytes += 2;
            image.widthFraction = buf.getFloat();
            usedBytes += 4;
            image.heightFraction = buf.getFloat();
            usedBytes += 4;
            image.rotation = ((float) buf.getShort()) / Short.MAX_VALUE * 180 + 180;
            usedBytes += 2;

            while (format > usedBytes) {
                buf.get();
                usedBytes++;
            }
        }
        return images;
    }

    /** Every picture of a page as a reader shows it: the legacy metadata line first, then tags and hidden pictures. */
    public static List<ImageData> parsePage(String page) {
        List<ImageData> images = new ArrayList<>();
        if (page.length() == Imaginebook.LENGTH) {
            try {
                String[] lines = page.split("\n");
                images.addAll(deserializeImageMetadata(Base64.getDecoder().decode(lines[lines.length - 1])));
            } catch (RuntimeException e) {
                LOGGER.warn("Invalid legacy book image metadata", e);
            }
        }
        images.addAll(parseSafeModeImages(page));
        return images;
    }

    /**
     * The pictures of a page in page order: visible tags and hidden pictures (HiddenImages) alike. The
     * index of a picture here is the index ImageTags.replace rewrites, so both walk ImageTags.find.
     */
    public static List<ImageData> parseSafeModeImages(String page) {
        List<ImageData> images = new ArrayList<>();
        List<io.github.jumperonjava.imaginebook.util.HiddenImages.Decoded> hidden =
                io.github.jumperonjava.imaginebook.util.HiddenImages.findAll(page);
        for (var span : io.github.jumperonjava.imaginebook.util.ImageTags.find(page)) {
            var match = hidden.stream().filter(d -> d.start() == span.start()).findFirst();
            if (match.isPresent()) {
                images.add(match.get().image());
                continue;
            }
            var str = page.substring(span.start(), span.end());
            var data = new ImageData();
            try {
                var elements = Arrays.stream(str
                        .replace("[", "")
                        .replace("]", "")
                        .split("[,]")).toArray(String[]::new);
                data.setUrl(elements[0]);

                images.add(data);
                var numbers = Arrays.stream(elements)
                        .skip(1)
                        .flatMap(element -> Arrays.stream(element.split(",")))
                        .flatMap(s -> Arrays.stream(s.split("(?=[+-])"))).toList().toArray(String[]::new);

                if (numbers.length >= 2) {
                    data.x = position(Float.parseFloat(numbers[0]));
                    data.y = position(Float.parseFloat(numbers[1]));
                }
                if (numbers.length == 3) {
                    data.widthFraction = fraction(Float.parseFloat(numbers[2]) / 100);
                    data.heightFraction = fraction(Float.parseFloat(numbers[2]) / 100);
                }
                if (numbers.length == 4) {
                    data.widthFraction = fraction(Float.parseFloat(numbers[2]) / 100);
                    data.heightFraction = fraction(Float.parseFloat(numbers[3]) / 100);
                }
                if (numbers.length == 5) {
                    data.widthFraction = fraction(Float.parseFloat(numbers[2]) / 100);
                    data.heightFraction = fraction(Float.parseFloat(numbers[3]) / 100);
                    data.rotation = rotation(Float.parseFloat(numbers[4]));
                }

            } catch (Exception e) {
                LOGGER.debug("Unreadable image tag {}: {}", str, e.toString());
            }
        }
        return images;
    }

    private static float position(float value) {
        if (Float.isNaN(value)) return 0;
        return Math.clamp(value, -MAX_POSITION, MAX_POSITION);
    }

    /** A negative size is a mirrored picture, so the sign stays and the magnitude is clamped. */
    private static float fraction(float value) {
        if (Float.isNaN(value)) return 1;
        float size = Math.clamp(Math.abs(value), MIN_FRACTION, MAX_FRACTION);
        return value < 0 ? -size : size;
    }

    private static float rotation(float value) {
        if (!Float.isFinite(value)) return 0;
        return Math.abs(value) > 360 ? value % 360 : value;
    }
}
