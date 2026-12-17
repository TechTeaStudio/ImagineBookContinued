package io.github.jumperonjava.imaginebook.editor;

import io.github.jumperonjava.imaginebook.ImageSerializer;
import io.github.jumperonjava.imaginebook.image.ImageData;
import io.github.jumperonjava.imaginebook.util.HiddenImages;
import io.github.jumperonjava.imaginebook.util.ImageWriter;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookImageEditorTest {
    private static final int LIMIT = 1024;
    private static final int CENTER = 200;
    private static final int BOOK_X = CENTER - 96;
    private static final int BOOK_Y = 2;
    private static final String ONE = "[imgur:MK3eW3A,10,20,50,50,0]";
    private static final String TWO = "[imgur:AbCdE12,100,120,25,25,0]";

    private String text = "";
    private int writes;
    private double nativeSize = 100;

    private BookImageEditor editor() {
        return new BookImageEditor(BookImageEditor.Page.of(() -> text, value -> {
            text = value;
            writes++;
        }, LIMIT), ImageData::bookString, image -> nativeSize, image -> nativeSize);
    }

    private static ImageData picture() {
        return new ImageData("imgur:MK3eW3A", (short) 10, (short) 20, 1, 1);
    }

    private List<ImageData> onPage() {
        return ImageSerializer.parseSafeModeImages(text);
    }

    @Test
    void picturesAreParsedOncePerPageText() {
        text = "intro " + ONE;
        BookImageEditor editor = editor();
        List<ImageData> first = editor.images();
        assertEquals(1, first.size());
        assertSame(first, editor.images());

        text = "intro " + ONE + TWO;
        assertEquals(2, editor.images().size());
    }

    @Test
    void addAppendsThePictureAndSelectsIt() {
        text = "hello " + ONE;
        BookImageEditor editor = editor();
        assertTrue(editor.add(picture()));
        assertEquals("hello " + ONE + "[imgur:MK3eW3A,10,20,100,100,0]", text);
        assertEquals(1, editor.selectedIndex());
        assertNull(editor.errorKey());
    }

    @Test
    void addOnAFullPageKeepsTheTextAndReportsIt() {
        text = "x".repeat(LIMIT - 10);
        String before = text;
        BookImageEditor editor = editor();
        assertFalse(editor.add(picture()));
        assertEquals(before, text);
        assertEquals(0, writes);
        assertEquals(-1, editor.selectedIndex());
        assertEquals(BookImageEditor.PAGE_FULL, editor.errorKey());
    }

    @Test
    void aChangeThatWouldOverflowThePageIsRefused() {
        String tag = "[imgur:MK3eW3A,9,20,50,50,0]";
        text = "x".repeat(LIMIT - tag.length()) + tag;
        String before = text;
        BookImageEditor editor = editor();
        assertTrue(editor.selectAt(BOOK_X + 12, BOOK_Y + 25, CENTER));

        editor.drag(1, 0);
        assertEquals(before, text, "x 9 -> 10 makes the tag one character longer than the page allows");
        assertEquals(BookImageEditor.PAGE_FULL, editor.errorKey());
        assertEquals(1, onPage().size());

        editor.drag(-2, 0);
        assertEquals(7f, onPage().get(0).x);
        assertNull(editor.errorKey(), "the next successful edit clears the message");
    }

    @Test
    void aPageAlreadyOverTheLimitCanStillShrink() {
        text = "x".repeat(LIMIT) + "[imgur:MK3eW3A,100,20,50,50,0]";
        BookImageEditor editor = editor();
        editor.select(0);
        assertTrue(editor.setX(5));
        assertEquals(5f, onPage().get(0).x);
        assertTrue(editor.remove());
        assertEquals("x".repeat(LIMIT), text);
    }

    @Test
    void selectAtPicksThePictureUnderTheMouseAndClearsOnEmptySpace() {
        text = ONE + TWO;
        BookImageEditor editor = editor();
        assertTrue(editor.selectAt(BOOK_X + 110, BOOK_Y + 130, CENTER));
        assertEquals(1, editor.selectedIndex());
        assertTrue(editor.dragging());

        assertFalse(editor.selectAt(BOOK_X + 90, BOOK_Y + 5, CENTER));
        assertEquals(-1, editor.selectedIndex());
        assertNull(editor.selected());
        assertFalse(editor.dragging());
    }

    @Test
    void pageChangeDropsSelectionAndDrag() {
        text = ONE;
        BookImageEditor editor = editor();
        assertTrue(editor.selectAt(BOOK_X + 12, BOOK_Y + 25, CENTER));

        text = TWO + ONE;
        editor.pageChanged();
        assertEquals(-1, editor.selectedIndex());
        assertFalse(editor.dragging());

        String before = text;
        editor.drag(30, 30);
        assertEquals(before, text, "a drag started on the previous page must not move a picture here");
    }

    @Test
    void dragMovesByWholePixelsAndKeepsTheRemainder() {
        text = ONE;
        BookImageEditor editor = editor();
        editor.selectAt(BOOK_X + 12, BOOK_Y + 25, CENTER);
        editor.drag(0.6, 0);
        assertEquals(10f, onPage().get(0).x);
        editor.drag(0.6, 2);
        assertEquals(11f, onPage().get(0).x);
        assertEquals(22f, onPage().get(0).y);
        editor.endDrag();
        editor.drag(5, 5);
        assertEquals(11f, onPage().get(0).x);
        assertEquals(0, editor.selectedIndex(), "releasing the mouse keeps the picture selected");
    }

    @Test
    void scrollStepGrowsFiveTimesPerModifier() {
        assertEquals(1, BookImageEditor.scrollStep(0.25, false, false, false));
        assertEquals(-1, BookImageEditor.scrollStep(-3, false, false, false));
        assertEquals(5, BookImageEditor.scrollStep(1, true, false, false));
        assertEquals(25, BookImageEditor.scrollStep(1, true, true, false));
        assertEquals(-125, BookImageEditor.scrollStep(-1, true, true, true));
    }

    @Test
    void rotationScrollsByFifteenAndNinetyDegrees() {
        text = ONE;
        BookImageEditor editor = editor();
        editor.select(0);

        editor.nudge(BookImageEditor.Field.ROTATION, 25);
        assertEquals(15f, onPage().get(0).rotation);
        editor.nudge(BookImageEditor.Field.ROTATION, 125);
        assertEquals(105f, onPage().get(0).rotation);
        editor.nudge(BookImageEditor.Field.ROTATION, -25);
        assertEquals(90f, onPage().get(0).rotation);
        editor.nudge(BookImageEditor.Field.ROTATION, -125);
        assertEquals(0f, onPage().get(0).rotation);
        editor.nudge(BookImageEditor.Field.ROTATION, 5);
        assertEquals(5f, onPage().get(0).rotation);
        editor.nudge(BookImageEditor.Field.ROTATION, -1);
        assertEquals(4f, onPage().get(0).rotation);
    }

    @Test
    void positionAndSizeScrollByTheStep() {
        text = ONE;
        nativeSize = 200;
        BookImageEditor editor = editor();
        editor.select(0);
        editor.nudge(BookImageEditor.Field.X, 5);
        editor.nudge(BookImageEditor.Field.Y, -1);
        editor.nudge(BookImageEditor.Field.WIDTH, 25);
        editor.nudge(BookImageEditor.Field.HEIGHT, -5);
        ImageData image = onPage().get(0);
        assertEquals(15f, image.x);
        assertEquals(19f, image.y);
        assertEquals(0.625f, image.widthFraction, 0.0001f);
        assertEquals(0.475f, image.heightFraction, 0.0001f);
    }

    @Test
    void scrollOverAPictureScalesIt() {
        text = ONE;
        BookImageEditor editor = editor();
        editor.scaleAt(BOOK_X + 12, BOOK_Y + 25, CENTER, 5, false, false);
        assertEquals(0.525f, onPage().get(0).widthFraction, 0.0001f);
        assertEquals(0.525f, onPage().get(0).heightFraction, 0.0001f);

        editor.scaleAt(BOOK_X + 12, BOOK_Y + 25, CENTER, 5, true, false);
        assertEquals(0.535f, onPage().get(0).widthFraction, 0.0001f);
        assertEquals(0.525f, onPage().get(0).heightFraction, 0.0001f, "Shift scales the width only");

        String before = text;
        editor.scaleAt(BOOK_X + 150, BOOK_Y + 150, CENTER, 5, false, false);
        assertEquals(before, text, "nothing under the mouse, nothing scaled");
    }

    @Test
    void scrollingAZeroSizePictureKeepsItReadable() {
        text = ONE;
        nativeSize = 0;
        BookImageEditor editor = editor();
        editor.select(0);
        editor.startDrag(0);
        editor.scaleAt(0, 0, CENTER, 1, false, false);
        editor.nudge(BookImageEditor.Field.WIDTH, 1);
        editor.nudge(BookImageEditor.Field.HEIGHT, -1);

        assertEquals(1, onPage().size(), text);
        assertTrue(Float.isFinite(onPage().get(0).widthFraction), text);
        assertTrue(Float.isFinite(onPage().get(0).heightFraction), text);
    }

    @Test
    void scrollingAHiddenPictureOfZeroWidthKeepsItReadable() {
        ImageData flat = new ImageData("imgur:MK3eW3A", (short) 10, (short) 20, 0, 0);
        text = HiddenImages.encode(flat, "Pic").orElseThrow();
        BookImageEditor editor = editor();
        assertEquals(0f, editor.images().get(0).widthFraction);
        editor.startDrag(0);
        editor.scaleAt(0, 0, CENTER, 1, false, false);

        assertEquals(1, onPage().size(), text);
        assertTrue(Float.isFinite(onPage().get(0).widthFraction), text);
    }

    @Test
    void linkIsStoredAsACodeAndResetsTheSize() {
        text = ONE;
        BookImageEditor editor = editor();
        editor.select(0);
        assertTrue(editor.setLink("https://i.imgur.com/AbCdE12.png"));
        ImageData image = onPage().get(0);
        assertEquals("imgur:AbCdE12", image.getUrl());
        assertEquals(1f, image.widthFraction);
        assertEquals(1f, image.heightFraction);
        assertEquals(10f, image.x);
    }

    @Test
    void sameLinkChangesNothing() {
        text = ONE;
        BookImageEditor editor = editor();
        editor.select(0);
        assertFalse(editor.setLink("https://i.imgur.com/MK3eW3A.png"));
        assertFalse(editor.setLink(" https://imgur.com/MK3eW3A "), "another spelling of the same picture");
        assertEquals(ONE, text);
        assertEquals(0, writes);
        assertEquals(0.5f, onPage().get(0).widthFraction);
    }

    @Test
    void tooLongLinkIsReportedAndNeverStored() {
        text = ONE;
        BookImageEditor editor = editor();
        editor.select(0);
        assertFalse(editor.setLink("https://example.com/" + "a".repeat(240)));
        assertEquals(ONE, text);
        assertEquals(BookImageEditor.URL_TOO_LONG, editor.errorKey());

        assertTrue(editor.setLink("https://i.imgur.com/AbCdE12.png"));
        assertNull(editor.errorKey());
    }

    @Test
    void linkWithoutASelectedPictureIsIgnored() {
        text = ONE;
        BookImageEditor editor = editor();
        assertFalse(editor.setLink("https://i.imgur.com/AbCdE12.png"));
        assertEquals(ONE, text);
    }

    @Test
    void fieldValuesAreWrittenToTheSelectedPicture() {
        text = "a [1] b " + ONE + TWO;
        BookImageEditor editor = editor();
        editor.select(1);
        editor.setX(-7);
        editor.setY(33);
        editor.setWidthPercent(80);
        editor.setHeightPercent(120);
        editor.setRotation(450);
        ImageData image = onPage().get(1);
        assertEquals(-7f, image.x);
        assertEquals(33f, image.y);
        assertEquals(0.8f, image.widthFraction, 0.0001f);
        assertEquals(1.2f, image.heightFraction, 0.0001f);
        assertEquals(90f, image.rotation);
        assertTrue(text.startsWith("a [1] b " + ONE), "only the selected picture is rewritten");
    }

    @Test
    void removeDeletesTheSelectedPictureAndDeselects() {
        text = "a " + ONE + " b " + TWO;
        BookImageEditor editor = editor();
        editor.select(0);
        assertTrue(editor.remove());
        assertEquals("a  b " + TWO, text);
        assertEquals(-1, editor.selectedIndex());
        assertFalse(editor.remove());
    }

    @Test
    void selectionFollowsThePicturesLeftOnThePage() {
        text = ONE + TWO;
        BookImageEditor editor = editor();
        editor.select(1);
        text = ONE;
        assertEquals(0, editor.selectedIndex());
        text = "no pictures";
        assertEquals(-1, editor.selectedIndex());
        assertNull(editor.selected());
    }

    @Test
    void errorStaysUntilAnEditOrATextChange() {
        text = ONE;
        BookImageEditor editor = editor();
        editor.fail("imaginebook.error.paste_too_large", 100);
        assertEquals("imaginebook.error.paste_too_large", editor.errorKey());
        assertEquals(100, editor.errorArgs()[0]);
        editor.images();
        assertNotNull(editor.errorKey(), "a redraw does not clear it");

        text = ONE + "typed";
        editor.images();
        assertNull(editor.errorKey());
    }

    @Test
    void writerDecidesHowAPictureIsWritten() {
        text = ONE;
        BookImageEditor editor = new BookImageEditor(BookImageEditor.Page.of(() -> text, value -> text = value, LIMIT),
                image -> HiddenImages.write(image, true, "Pic"), image -> 100, image -> 100);
        editor.select(0);
        assertTrue(editor.setX(40));
        assertTrue(text.startsWith("Pic" + HiddenImages.MARKER), text);
        assertEquals(40f, onPage().get(0).x);
    }

    private BookImageEditor compatibleEditor() {
        return new BookImageEditor(BookImageEditor.Page.of(() -> text, value -> text = value, LIMIT),
                image -> ImageWriter.write(image, true, true, "Pic"), image -> 100, image -> 100);
    }

    @Test
    void compatibleEditorWritesAnEnteredLinkAsAPlainAddress() {
        text = "[,36,30,100,100,0]";
        BookImageEditor editor = compatibleEditor();
        editor.select(0);
        assertTrue(editor.setLink("https://imgur.com/MK3eW3A"));
        assertEquals("[https://i.imgur.com/MK3eW3A.png,36,30,100,100,0]", text);
        assertFalse(editor.setLink("https://i.imgur.com/MK3eW3A.png"), "the link it shows is not a new link");
        assertEquals("[https://i.imgur.com/MK3eW3A.png,36,30,100,100,0]", text);
    }

    @Test
    void compatibleEditorConvertsACodedPictureWhenItIsMoved() {
        text = "intro " + ONE + TWO;
        BookImageEditor editor = compatibleEditor();
        editor.startDrag(0);
        editor.drag(5, 0);
        assertEquals("intro [https://i.imgur.com/MK3eW3A.png,15,20,50,50,0]" + TWO, text, "only the touched picture");
    }

    @Test
    void compatibleEditorConvertsAHiddenPictureWhenItIsResized() {
        text = "intro " + HiddenImages.encode(picture(), "My cat").orElseThrow() + " outro";
        BookImageEditor editor = compatibleEditor();
        editor.select(0);
        assertTrue(editor.setWidthPercent(50));
        assertEquals("intro [https://i.imgur.com/MK3eW3A.png,10,20,50,100,0] outro", text);
    }

    @Test
    void aNewPictureWithoutALinkIsSelectedAndReadBack() {
        text = "See [1] and [120,64,-300]";
        BookImageEditor editor = editor();

        assertTrue(editor.add(new ImageData("", (short) 36, (short) 30, 1, 1)));

        assertEquals(0, editor.selectedIndex());
        assertNotNull(editor.selected());
        assertEquals("", editor.selected().getUrl());
        assertEquals(1, onPage().size());
        assertEquals(36f, onPage().get(0).x);
        assertEquals(30f, onPage().get(0).y);
    }

    @Test
    void aLinkTurnsANewPictureIntoACodedTag() {
        text = "See [1] ";
        BookImageEditor editor = editor();
        editor.add(new ImageData("", (short) 36, (short) 30, 1, 1));

        assertTrue(editor.setLink("https://i.imgur.com/AbCdE12.png"));

        assertEquals("See [1] [imgur:AbCdE12,36,30,100,100,0]", text);
        assertEquals(0, editor.selectedIndex());
    }

    @Test
    void aNewPictureWithoutALinkCanBeMovedAndRemoved() {
        text = "note ";
        BookImageEditor editor = editor();
        editor.add(new ImageData("", (short) 36, (short) 30, 1, 1));

        assertTrue(editor.setX(50));
        assertEquals(50f, onPage().get(0).x);
        assertTrue(editor.remove());
        assertEquals("note ", text);
    }
}
