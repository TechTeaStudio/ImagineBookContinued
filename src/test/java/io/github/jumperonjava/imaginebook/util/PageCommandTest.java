package io.github.jumperonjava.imaginebook.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PageCommandTest {
    private static String tag(PageCommand.Request request) {
        return ImageWriter.write(request.image(), false, false, "Picture");
    }

    @Test
    void handlesOnlyItsOwnCommands() {
        assertTrue(PageCommand.handles("imaginebook page 1 https://imgur.com/j5QQUvx"));
        assertTrue(PageCommand.handles("ibook page 1 https://imgur.com/j5QQUvx"));
        assertTrue(PageCommand.handles("ImagineBook page 1 x"));
        assertFalse(PageCommand.handles("ib page 1 x"));               // a server may own /ib
        assertFalse(PageCommand.handles("tp 1 2 3"));
        assertFalse(PageCommand.handles("imaginebooks page 1 x"));
        assertFalse(PageCommand.handles(""));
    }

    @Test
    void pageWithPlacementWritesTheTagTheEditorWould() {
        PageCommand.Request r = PageCommand.parse("imaginebook page 3 https://imgur.com/gUt2zjs 19 1 148 148");
        assertEquals(3, r.page());
        assertEquals("[imgur:gUt2zjs,19,1,148,148,0]", tag(r));
    }

    @Test
    void rotationIsOptionalAndKept() {
        PageCommand.Request r = PageCommand.parse("ibook page 1 https://i.imgur.com/j5QQUvx.png 19 1 148 148 90");
        assertEquals("[imgur:j5QQUvx,19,1,148,148,90]", tag(r));
    }

    @Test
    void withoutPlacementThePictureFillsTheTextArea() {
        PageCommand.Request r = PageCommand.parse("imaginebook page 2 https://imgur.com/j5QQUvx");
        assertEquals("[imgur:j5QQUvx," + ImageFit.PAGE_X + "," + ImageFit.PAGE_Y + ",100,100,0]", tag(r));
    }

    @Test
    void otherLinksAreCodedLikeInTheEditor() {
        PageCommand.Request r = PageCommand.parse("imaginebook page 1 https://example.com/a.png 0 0 50 50");
        assertTrue(tag(r).startsWith("[u:"), tag(r));
    }

    @Test
    void badInputIsRefusedWithAReason() {
        assertThrows(IllegalArgumentException.class, () -> PageCommand.parse("imaginebook page"));
        assertThrows(IllegalArgumentException.class, () -> PageCommand.parse("imaginebook page 1"));
        assertThrows(IllegalArgumentException.class, () -> PageCommand.parse("imaginebook page x https://imgur.com/j5QQUvx"));
        assertThrows(IllegalArgumentException.class, () -> PageCommand.parse("imaginebook page 0 https://imgur.com/j5QQUvx"));
        assertThrows(IllegalArgumentException.class, () -> PageCommand.parse("imaginebook page 101 https://imgur.com/j5QQUvx"));
        assertThrows(IllegalArgumentException.class, () -> PageCommand.parse("imaginebook page 1 https://imgur.com/j5QQUvx 19 1"));
        assertThrows(IllegalArgumentException.class, () -> PageCommand.parse("imaginebook page 1 https://imgur.com/j5QQUvx a b c d"));
        assertThrows(IllegalArgumentException.class, () -> PageCommand.parse("imaginebook fly 1 https://imgur.com/j5QQUvx"));
    }

    @Test
    void pagesPutsOnePictureOnEachPageFromTheFirstInOneGo() {
        List<PageCommand.Request> all = PageCommand.parseAll(
                "ibook pages 19 1 148 148 https://i.imgur.com/j5QQUvx.png https://i.imgur.com/1W4vwax.png https://i.imgur.com/gUt2zjs.png");
        assertEquals(3, all.size());
        assertEquals(List.of(1, 2, 3), all.stream().map(PageCommand.Request::page).toList());
        assertEquals("[imgur:1W4vwax,19,1,148,148,0]", tag(all.get(1)));
    }

    @Test
    void pageIsAlsoAListOfOne() {
        List<PageCommand.Request> all = PageCommand.parseAll("imaginebook page 3 https://imgur.com/gUt2zjs 19 1 148 148");
        assertEquals(1, all.size());
        assertEquals(3, all.get(0).page());
    }

    @Test
    void pagesRefusesWhatItCannotPlace() {
        assertThrows(IllegalArgumentException.class, () -> PageCommand.parseAll("ibook pages 19 1 148 148"));
        assertThrows(IllegalArgumentException.class, () -> PageCommand.parseAll("ibook pages 19 1 148 https://i.imgur.com/j5QQUvx.png"));
        String many = "ibook pages 0 0 100 100" + " https://i.imgur.com/j5QQUvx.png".repeat(101);
        assertThrows(IllegalArgumentException.class, () -> PageCommand.parseAll(many));
    }

    @Test
    void settingSeveralPagesIsOneNewBook() {
        List<PageCommand.Request> all = PageCommand.parseAll(
                "ibook pages 19 1 148 148 https://i.imgur.com/j5QQUvx.png https://i.imgur.com/1W4vwax.png");
        assertEquals(List.of("A", "B", "old 3"),
                PageCommand.setPages(List.of("x", "y", "old 3"), all, r -> r.page() == 1 ? "A" : "B"));
    }

    @Test
    void settingAPageKeepsTheOthersAndFillsTheGapWithEmptyPages() {
        assertEquals(List.of("", "", "C"), PageCommand.setPage(List.of(), 3, "C"));
        assertEquals(List.of("a", "B", "c"), PageCommand.setPage(List.of("a", "b", "c"), 2, "B"));
        assertEquals(List.of("a", "", "C"), PageCommand.setPage(List.of("a"), 3, "C"));
    }

    @Test
    void settingAPageRefusesWhatTheGameWouldNotAccept() {
        assertThrows(IllegalArgumentException.class, () -> PageCommand.setPage(List.of(), 101, "x"));
        assertThrows(IllegalArgumentException.class, () -> PageCommand.setPage(List.of(), 1, "x".repeat(1025)));
    }
}
