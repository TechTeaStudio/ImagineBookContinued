package io.github.jumperonjava.imaginebook.compat;

import io.github.jumperonjava.imaginebook.ImageSerializer;
import io.github.jumperonjava.imaginebook.editor.BookImageEditor;
import io.github.jumperonjava.imaginebook.image.ImageData;
import io.github.jumperonjava.imaginebook.util.HiddenImages;
import io.github.jumperonjava.imaginebook.util.ImageFit;
import me.chrr.scribble.text.StyledText;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The picture editor on a Scribble page, against the real Scribble classes. */
class ScribblePagesTest {
    private static final int BACKGROUND_X = 40;
    private static final int BACKGROUND_Y = 17;

    private StyledText page = StyledText.EMPTY;

    private BookImageEditor editor() {
        return new BookImageEditor(ScribblePages.page(() -> page, value -> page = value),
                ImageData::bookString, image -> 100, image -> 100);
    }

    private static StyledText boldThenRed() {
        return new StyledText("Bold ", Style.EMPTY.withBold(true))
                .insert(5, new StyledText("red", Style.EMPTY.withColor(ChatFormatting.RED)));
    }

    private static final Style HEX = Style.EMPTY.withColor(TextColor.fromRgb(0x123456)).withItalic(true);
    private static final Style TAG_STYLE = Style.EMPTY.withBold(true);
    private static final Style TAIL = Style.EMPTY.withColor(TextColor.fromRgb(0xABCDEF)).withUnderlined(true)
            .withStrikethrough(true);

    /** Runs the stored form cannot spell (colours outside the sixteen codes) around a picture. */
    private static StyledText styledAround(String tag) {
        StyledText text = new StyledText("Hex ", HEX);
        text = text.insert(text.getLength(), new StyledText(tag, TAG_STYLE));
        return text.insert(text.getLength(), new StyledText(" tail", TAIL));
    }

    private static List<Style> styles(StyledText text) {
        List<Style> styles = new ArrayList<>();
        text.visit((style, part) -> {
            for (int i = 0; i < part.length(); i++) styles.add(style);
            return Optional.empty();
        }, Style.EMPTY);
        return styles;
    }

    private static void assertSameStyledText(StyledText expected, StyledText actual) {
        assertEquals(expected.getPlainText(), actual.getPlainText());
        assertEquals(styles(expected), styles(actual));
    }

    @Test
    void movingAPictureLeavesEveryOtherRunExactlyAsItWas() {
        page = styledAround("[imgur:MK3eW3A,10,20,100,100,0]");
        BookImageEditor editor = editor();
        editor.select(0);

        assertTrue(editor.setX(9));
        assertTrue(editor.setY(120));
        editor.startDrag(0);
        editor.drag(3, -2);

        assertSameStyledText(styledAround("[imgur:MK3eW3A,12,118,100,100,0]"), page);
    }

    @Test
    void addingAndRemovingAPictureLeavesEveryRunExactlyAsItWas() {
        StyledText before = styledAround("[imgur:MK3eW3A,10,20,100,100,0]");
        page = before;
        BookImageEditor editor = editor();

        assertTrue(editor.add(new ImageData("imgur:AbCdE12", (short) 36, (short) 30, 1, 1)));
        assertEquals(before.getPlainText() + "[imgur:AbCdE12,36,30,100,100,0]", page.getPlainText());
        assertSameStyledText(before, page.subText(0, before.getLength()));
        assertEquals(1, editor.selectedIndex());

        assertTrue(editor.remove());
        assertSameStyledText(before, page);

        editor.select(0);
        assertTrue(editor.remove());
        assertSameStyledText(styledAround(""), page);
    }

    @Test
    void aLinkForANewPictureKeepsTheStyling() {
        page = styledAround("");
        BookImageEditor editor = editor();

        assertTrue(editor.add(new ImageData("", (short) 36, (short) 30, 1, 1)));
        assertTrue(editor.setLink("https://i.imgur.com/AbCdE12.png"));

        assertEquals("Hex  tail[imgur:AbCdE12,36,30,100,100,0]", page.getPlainText());
        assertSameStyledText(styledAround(""), page.subText(0, 9));
    }

    @Test
    void addingAndMovingAPictureKeepsThePlayersStyling() {
        page = boldThenRed();
        BookImageEditor editor = editor();

        assertTrue(editor.add(new ImageData("imgur:MK3eW3A", (short) 10, (short) 20, 1, 1)));
        assertTrue(editor.setX(50));

        assertEquals("Bold red[imgur:MK3eW3A,50,20,100,100,0]", page.getPlainText());
        assertTrue(page.getCommonStyle(0, 5).isBold());
        assertFalse(page.getCommonStyle(5, 8).isBold());
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.RED), page.getCommonStyle(5, 8).getColor());
        List<ImageData> images = ImageSerializer.parseSafeModeImages(page.getPlainText());
        assertEquals(1, images.size());
        assertEquals(50f, images.get(0).x);
        assertEquals(20f, images.get(0).y);
    }

    @Test
    void removingAPictureLeavesTheStyledTextAlone() {
        page = boldThenRed();
        String before = page.getAsFormattedStringLossy();
        BookImageEditor editor = editor();
        editor.add(new ImageData("imgur:MK3eW3A", (short) 10, (short) 20, 1, 1));

        assertTrue(editor.remove());

        assertEquals(before, page.getAsFormattedStringLossy());
    }

    @Test
    void aHiddenPictureSurvivesTheStyledPage() {
        page = boldThenRed();
        BookImageEditor editor = new BookImageEditor(ScribblePages.page(() -> page, value -> page = value),
                image -> HiddenImages.write(image, true, "picture"), image -> 100, image -> 100);

        assertTrue(editor.add(new ImageData("imgur:MK3eW3A", (short) 10, (short) 20, 1, 1)));

        assertFalse(page.getPlainText().contains("imgur"));
        ImageData read = editor().image(0);
        assertEquals("imgur:MK3eW3A", read.getUrl());
        assertEquals(10f, read.x);
    }

    @Test
    void thePageLimitCountsTheFormattingCodesTheBookStores() {
        page = new StyledText("x".repeat(1000), Style.EMPTY.withBold(true));
        BookImageEditor editor = editor();

        assertFalse(editor.add(new ImageData("imgur:MK3eW3A", (short) 10, (short) 20, 1, 1)));

        assertEquals(BookImageEditor.PAGE_FULL, editor.errorKey());
        assertEquals("x".repeat(1000), page.getPlainText());
    }

    @Test
    void aTagAtTheVanillaTextCornerLandsOnEachScribbleTextArea() {
        // ScribbleBookScreen.init: createTextArea(getBackgroundX() + 36 + slot * 126, getBackgroundY() + 30, ...)
        assertEquals(BACKGROUND_X + 36, ScribblePages.originX(BACKGROUND_X, 0) + ImageFit.PAGE_X);
        assertEquals(BACKGROUND_X + 36 + 126, ScribblePages.originX(BACKGROUND_X, 1) + ImageFit.PAGE_X);
    }

    @Test
    void aPictureIsHitWhereItIsDrawnOnItsOwnPageOnly() {
        page = new StyledText("[imgur:MK3eW3A,36,30,50,50,0]", Style.EMPTY);
        BookImageEditor editor = editor();
        int drawnX = ScribblePages.originX(BACKGROUND_X, 1) + 36;
        int drawnY = BACKGROUND_Y + 30;
        double bookY = ScribblePages.bookMouseY(drawnY + 1, BACKGROUND_Y);

        assertEquals(0, editor.indexAt(drawnX + 1, bookY, ScribblePages.centerX(BACKGROUND_X, 1)));
        assertEquals(0, editor.indexAt(drawnX + 49, ScribblePages.bookMouseY(drawnY + 49, BACKGROUND_Y),
                ScribblePages.centerX(BACKGROUND_X, 1)));
        assertEquals(-1, editor.indexAt(drawnX + 51, bookY, ScribblePages.centerX(BACKGROUND_X, 1)));
        assertEquals(-1, editor.indexAt(drawnX + 1, ScribblePages.bookMouseY(drawnY - 1, BACKGROUND_Y),
                ScribblePages.centerX(BACKGROUND_X, 1)));
        assertEquals(-1, editor.indexAt(drawnX + 1, bookY, ScribblePages.centerX(BACKGROUND_X, 0)));
    }
}
