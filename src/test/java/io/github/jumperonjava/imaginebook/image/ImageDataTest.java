package io.github.jumperonjava.imaginebook.image;

import io.github.jumperonjava.imaginebook.ImageSerializer;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class ImageDataTest {
    private static ImageData image(String url) {
        ImageData image = new ImageData(url, (short) 40, (short) 25, 0.5f, 1f);
        image.rotation = 90;
        return image;
    }

    @Test
    void numbersAreWrittenWithoutTrailingZeros() {
        ImageData image = new ImageData("imgur:MK3eW3A", (short) 40, (short) -25, 0.505f, 1.5f);
        image.rotation = 0;
        assertEquals("[imgur:MK3eW3A,40,-25,50.5,150,0]", image.bookString());
        image.x = 1.25f;
        image.y = 100;
        assertEquals("[imgur:MK3eW3A,1.25,100,50.5,150,0]", image.bookString());
    }

    @Test
    void linkSurvivesWritingAndReading() {
        String coded = "u:" + Base64.getUrlEncoder().withoutPadding()
                .encodeToString("https://example.com/a/photo1.50.png?v=2.00".getBytes(StandardCharsets.UTF_8));
        for (String link : List.of("https://example.com/photo1.50.png", "http://example.com/v2.00/a.10",
                "res:minecraft:textures/x1.00.png", "imgur:MK3eW3A", "clovi:post/100", coded)) {
            String written = image(link).bookString();
            assertEquals("[" + link + ",40,25,50,100,90]", written);
            List<ImageData> read = ImageSerializer.parseSafeModeImages(written);
            assertEquals(1, read.size(), link);
            assertEquals(link, read.get(0).getUrl());
            assertEquals(written, read.get(0).bookString());
            assertEquals(read.get(0), ImageSerializer.parseSafeModeImages(read.get(0).bookString()).get(0));
        }
    }

    @Test
    void aPictureWithoutALinkShowsThePlaceholder() {
        ImageData read = ImageSerializer.parseSafeModeImages("[,36,30,100,100,0]").get(0);
        assertEquals("", read.getUrl());
        assertSame(io.github.jumperonjava.imaginebook.resolvers.AsyncImageDownloader.ERROR_IMAGE, read.getImage());
    }

    @Test
    void commaInALinkIsEncodedNotDropped() {
        ImageData image = image("https://example.com/a,b.png");
        assertEquals("https://example.com/a%2Cb.png", image.getUrl());
        assertFalse(image.getUrl().contains(","));
        assertEquals(image.getUrl(), ImageSerializer.parseSafeModeImages(image.bookString()).get(0).getUrl());
    }

    @Test
    void imagesDifferingInRotationOrCaptionAreNotEqual() {
        ImageData a = image("imgur:MK3eW3A");
        ImageData same = new ImageData(a);
        assertEquals(a, same);
        assertEquals(a.hashCode(), same.hashCode());

        ImageData turned = new ImageData(a);
        turned.rotation = 180;
        assertNotEquals(a, turned);

        ImageData captioned = new ImageData(a);
        captioned.caption = "Pic";
        assertNotEquals(a, captioned);
    }
}
