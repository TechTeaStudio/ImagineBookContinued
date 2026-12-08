package io.github.jumperonjava.imaginebook;

import io.github.jumperonjava.imaginebook.image.ImageData;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageSerializerTest {
    private static final String HUGE = "9".repeat(60);

    private static ImageData only(String page) {
        List<ImageData> images = ImageSerializer.parseSafeModeImages(page);
        assertEquals(1, images.size());
        return images.get(0);
    }

    private static void assertSane(ImageData image) {
        assertTrue(Float.isFinite(image.x) && Math.abs(image.x) <= 32767, "x " + image.x);
        assertTrue(Float.isFinite(image.y) && Math.abs(image.y) <= 32767, "y " + image.y);
        assertTrue(Float.isFinite(image.widthFraction) && Math.abs(image.widthFraction) > 0 && Math.abs(image.widthFraction) <= 1000, "width " + image.widthFraction);
        assertTrue(Float.isFinite(image.heightFraction) && Math.abs(image.heightFraction) > 0 && Math.abs(image.heightFraction) <= 1000, "height " + image.heightFraction);
        assertTrue(Float.isFinite(image.rotation) && Math.abs(image.rotation) <= 360, "rotation " + image.rotation);
    }

    @Test
    void aBookPageGivesItsTaggedPictures() {
        List<ImageData> images = ImageSerializer.parsePage("Dear diary [imgur:MK3eW3A,40,25,50,75,90] the end");
        assertEquals(1, images.size());
        assertEquals("imgur:MK3eW3A", images.get(0).getUrl());
        assertEquals(40f, images.get(0).x);
        assertTrue(ImageSerializer.parsePage("Dear diary").isEmpty());
    }

    @Test
    void aFullLengthPageThatIsNotLegacyMetadataStillGivesItsTags() {
        String tag = "[imgur:MK3eW3A,40,25,50,75,90]";
        String page = "x".repeat(Imaginebook.LENGTH - tag.length() - 5) + tag + "\nnot!";
        assertEquals(Imaginebook.LENGTH, page.length());
        assertEquals(1, ImageSerializer.parsePage(page).size());
    }

    @Test
    void bracketedNumbersAreNotPictures() {
        assertTrue(ImageSerializer.parseSafeModeImages("[1,2,3] [120,64,-300] [note] [1] [,1]").isEmpty());
    }

    @Test
    void aPictureWithoutALinkYetIsRead() {
        ImageData image = only("[,36,30,100,100,0]");
        assertEquals("", image.getUrl());
        assertEquals(36f, image.x);
        assertEquals(30f, image.y);
        assertEquals(1f, image.widthFraction);
    }

    @Test
    void ordinaryTagIsReadAsWritten() {
        ImageData image = only("[imgur:MK3eW3A,40,-25.5,50,75,90]");
        assertEquals("imgur:MK3eW3A", image.getUrl());
        assertEquals(40f, image.x);
        assertEquals(-25.5f, image.y);
        assertEquals(0.5f, image.widthFraction);
        assertEquals(0.75f, image.heightFraction);
        assertEquals(90f, image.rotation);
    }

    @Test
    void mirroredAndTinyPicturesKeepTheirSize() {
        ImageData image = only("[imgur:MK3eW3A,1,2,-100,0.5,0]");
        assertEquals(-1f, image.widthFraction);
        assertEquals(0.005f, image.heightFraction);
    }

    @Test
    void zeroSizeBecomesASmallPositiveOne() {
        ImageData image = only("[imgur:MK3eW3A,1,2,0,0,0]");
        assertTrue(image.widthFraction > 0 && image.widthFraction < 0.001f);
        assertTrue(image.heightFraction > 0 && image.heightFraction < 0.001f);
    }

    @Test
    void hugeNumbersAreClamped() {
        ImageData image = only("[imgur:MK3eW3A," + HUGE + ",-" + HUGE + "," + HUGE + ",-" + HUGE + "," + HUGE + "]");
        assertSane(image);
        assertEquals(32767f, image.x);
        assertEquals(-32767f, image.y);
        assertEquals(1000f, image.widthFraction);
        assertEquals(-1000f, image.heightFraction);
        assertEquals(0f, image.rotation);
    }

    @Test
    void rotationBeyondAFullTurnIsReduced() {
        assertEquals(90f, only("[imgur:MK3eW3A,1,2,100,100,810]").rotation);
        assertEquals(359f, only("[imgur:MK3eW3A,1,2,100,100,359]").rotation);
    }

    @Test
    void malformedTagsDoNotThrow() {
        for (String page : List.of("[imgur:MK3eW3A,NaN,2]", "[imgur:MK3eW3A,Infinity,2,3]", "[imgur:MK3eW3A,1,2,,]",
                "[imgur:MK3eW3A,1e5,2]", "[imgur:,1,2]", "[u:,+,-]", "[imgur:MK3eW3A,1,2")) {
            List<ImageData> images = assertDoesNotThrow(() -> ImageSerializer.parseSafeModeImages(page), page);
            images.forEach(ImageSerializerTest::assertSane);
        }
    }
}
