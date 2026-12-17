package io.github.jumperonjava.imaginebook.util;

import io.github.jumperonjava.imaginebook.ImageSerializer;
import io.github.jumperonjava.imaginebook.image.ImageData;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageWriterTest {
    /** The tag pattern of the original ImagineBook, which knows nothing about link codes. */
    private static final Pattern ORIGINAL_MOD = Pattern.compile("\\[[^,\\[\\]\\r\\n]*(?:,[+-]?\\d+(?:\\.\\d+)?){2,5}\\]");
    private static final String EXAMPLE = "u:aHR0cHM6Ly9leGFtcGxlLmNvbS9hLnBuZw";

    private static ImageData image(String link) {
        ImageData image = new ImageData(link, (short) 10, (short) 20, 0.5f, 0.5f);
        image.rotation = 90;
        return image;
    }

    private static String compatible(String link) {
        return ImageWriter.write(image(link), false, true, "Pic");
    }

    @Test
    void compatibleTagsCarryThePlainAddress() {
        assertEquals("[https://i.imgur.com/MK3eW3A.png,10,20,50,50,90]", compatible("imgur:MK3eW3A"));
        assertEquals("[https://clovi.ru/f/AbCd1234,10,20,50,50,90]", compatible("clovi:AbCd1234"));
        assertEquals("[https://example.com/a.png,10,20,50,50,90]", compatible(EXAMPLE));
        assertEquals("[https://example.com/b.png,10,20,50,50,90]", compatible("https://example.com/b.png"));
    }

    @Test
    void compatibleWinsOverHideLink() {
        assertEquals("[https://i.imgur.com/MK3eW3A.png,10,20,50,50,90]",
                ImageWriter.write(image("imgur:MK3eW3A"), true, true, "Pic"));
    }

    @Test
    void aHiddenPictureBecomesAPlainTagWhenEdited() {
        String hidden = HiddenImages.encode(image("imgur:MK3eW3A"), "My cat").orElseThrow();
        ImageData read = ImageSerializer.parseSafeModeImages(hidden).get(0);
        assertEquals("[https://i.imgur.com/MK3eW3A.png,10,20,50,50,90]", ImageWriter.write(read, true, true, "Pic"));
    }

    @Test
    void withoutCompatibilityCodesAndHiddenPicturesStay() {
        assertEquals("[imgur:MK3eW3A,10,20,50,50,90]", ImageWriter.write(image("imgur:MK3eW3A"), false, false, "Pic"));
        assertEquals("[" + EXAMPLE + ",10,20,50,50,90]", ImageWriter.write(image(EXAMPLE), true, false, "Pic"));

        String hidden = ImageWriter.write(image("imgur:MK3eW3A"), true, false, "Pic");
        assertTrue(hidden.startsWith("Pic" + HiddenImages.MARKER), hidden);
        assertEquals("imgur:MK3eW3A", ImageSerializer.parseSafeModeImages(hidden).get(0).getUrl());
    }

    @Test
    void aPictureWithoutALinkStaysAnEmptyTag() {
        assertEquals("[,10,20,50,50,90]", compatible(""));
        assertEquals("", ImageWriter.write(new DeletedImageData(), false, true, "Pic"));
    }

    @Test
    void aPostPageIsWrittenAsItsPageAddress() {
        assertEquals("[https://clovi.ru/post/12345,10,20,50,50,90]", compatible("clovi:post/12345"));
    }

    @Test
    void aCodeThatDoesNotDecodeIsKept() {
        assertEquals("[imgur:no,10,20,50,50,90]", compatible("imgur:no"));
        assertEquals("[u:***,10,20,50,50,90]", compatible("u:***"));
    }

    @Test
    void anAddressATagCannotHoldKeepsItsCode() {
        String brackets = LinkCodes.encode("https://example.com/a[1].png");
        assertEquals("[" + brackets + ",10,20,50,50,90]", compatible(brackets));
        String spaced = LinkCodes.encode("https://example.com/a b.png");
        assertEquals("[" + spaced + ",10,20,50,50,90]", compatible(spaced));
    }

    /** What TheEvilM's 26.3 port (upstream 26.3-port, 1.3.2) reads from a tag: link, x, y, width %, height %. */
    @Test
    void theEvilPortReadsEveryPageThePagesCommandWrites() {
        List<PageCommand.Request> all = PageCommand.parseAll("ibook pages 19 1 148 148"
                + " https://i.imgur.com/j5QQUvx.png https://i.imgur.com/1W4vwax.png https://i.imgur.com/gUt2zjs.png");
        List<String> ids = List.of("j5QQUvx", "1W4vwax", "gUt2zjs");
        for (int i = 0; i < 3; i++) {
            String tag = ImageWriter.write(all.get(i).image(), false, true, "Pic");
            Matcher evil = ORIGINAL_MOD.matcher(tag);
            assertTrue(evil.matches(), tag);
            String[] parts = tag.substring(1, tag.length() - 1).split(",");
            assertEquals("https://i.imgur.com/" + ids.get(i) + ".png", parts[0]);
            assertEquals(List.of("19", "1", "148", "148", "0"), List.of(parts).subList(1, 6));
        }
    }

    @Test
    void theOriginalModReadsCompatibleTags() {
        String withComma = LinkCodes.encode("https://example.com/a,b.png");
        for (String link : List.of("imgur:MK3eW3A", "clovi:AbCd1234", "clovi:post/12345", EXAMPLE, withComma)) {
            String tag = compatible(link);
            Matcher original = ORIGINAL_MOD.matcher(tag);
            assertTrue(original.matches(), tag);
            String[] parts = tag.substring(1, tag.length() - 1).split(",");
            assertEquals(6, parts.length, tag);
            assertTrue(parts[0].startsWith("https://"), tag);

            ImageData ours = ImageSerializer.parseSafeModeImages(tag).get(0);
            assertEquals(parts[0], ours.getUrl());
            assertEquals(10f, ours.x);
            assertEquals(90f, ours.rotation);
        }
        assertFalse(ORIGINAL_MOD.matcher(compatible(withComma)).results().count() != 1);
        assertEquals("[https://example.com/a%2Cb.png,10,20,50,50,90]", compatible(withComma));
    }
}
