package io.github.jumperonjava.imaginebook.util;

import io.github.jumperonjava.imaginebook.util.ControlPanelLayout.Rect;
import io.github.jumperonjava.imaginebook.util.PageControls.Book;
import io.github.jumperonjava.imaginebook.util.PageControls.Placement;
import io.github.jumperonjava.imaginebook.util.PageControls.Spot;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PageControlsTest {
    private static final int WIDTH = 480, HEIGHT = 270, LABEL = 64;
    private static final int BOOK = (WIDTH - 192) / 2;
    /** A document page as /ibook pages puts it: 19,1,148,148 with a picture of 146 x 180. */
    private static final Rect DOCUMENT = new Rect(BOOK + 19, 3, 148, 183);
    /** Done and its neighbour under the book. */
    private static final List<Rect> MENU = List.of(new Rect(WIDTH / 2 - 100, 196, 200, 20));

    private static Placement place(List<Rect> pictures, List<Rect> taken) {
        return PageControls.place(WIDTH, HEIGHT, LABEL, pictures, taken);
    }

    private static Rect label(Placement p) {
        return label(p, 0);
    }

    private static Rect label(Placement p, int page) {
        return new Rect(p.label(page).centre() - LABEL / 2, p.label(page).y(), LABEL, 8);
    }

    private static Rect back(Placement p) {
        return new Rect(p.backX(), p.arrowY(), PageControls.ARROW_WIDTH, PageControls.ARROW_HEIGHT);
    }

    private static Rect forward(Placement p) {
        return new Rect(p.forwardX(), p.arrowY(), PageControls.ARROW_WIDTH, PageControls.ARROW_HEIGHT);
    }

    @Test
    void aPageWithoutPicturesKeepsTheVanillaPlaces() {
        assertEquals(PageControls.vanilla(WIDTH), place(List.of(), MENU));
        assertEquals(PageControls.vanilla(WIDTH), place(List.of(new Rect(BOOK + 40, 60, 60, 60)), MENU), "a small picture away from them");
    }

    @Test
    void nothingLiesOnADocumentThatFillsThePage() {
        var placed = place(List.of(DOCUMENT), MENU);
        assertTrue(placed.label(0).moved());
        for (Rect control : List.of(label(placed), back(placed), forward(placed))) {
            assertFalse(control.intersects(DOCUMENT), control + " is on the picture");
            assertFalse(control.intersects(MENU.get(0)), control + " is on the button below");
            assertTrue(control.x() >= 0 && control.x() + control.w() <= WIDTH, control + " leaves the screen");
        }
        assertTrue(back(placed).x() < DOCUMENT.x() && forward(placed).x() > DOCUMENT.x(), "back is on the left, forward on the right");
    }

    @Test
    void onlyWhatIsCoveredMoves() {
        var top = place(List.of(new Rect(BOOK + 30, 5, 130, 60)), MENU);
        assertTrue(top.label(0).moved());
        assertEquals(PageControls.vanilla(WIDTH).backX(), top.backX());
        var bottom = place(List.of(new Rect(BOOK + 30, 120, 130, 60)), MENU);
        assertFalse(bottom.label(0).moved());
        assertTrue(bottom.backX() < BOOK + 20);
    }

    @Test
    void theArrowsAvoidButtonsOfOtherModsBesideTheBook() {
        List<Rect> taken = new ArrayList<>(MENU);
        for (int y = 100; y < 180; y += 20) taken.add(new Rect(BOOK + 168, y, 60, 20));       // Stendhal's page buttons
        var placed = place(List.of(DOCUMENT), taken);
        for (Rect each : taken) {
            assertFalse(back(placed).intersects(each));
            assertFalse(forward(placed).intersects(each));
        }
        assertFalse(forward(placed).intersects(DOCUMENT));
    }

    @Test
    void withoutRoomTheyStayWhereTheyCanBeClicked() {
        var narrow = PageControls.place(200, HEIGHT, LABEL, List.of(new Rect(4 + 19, 3, 148, 183)), MENU);
        assertEquals(PageControls.vanilla(200).backX(), narrow.backX());
        assertEquals(PageControls.vanilla(200).forwardX(), narrow.forwardX());
        var tall = place(List.of(new Rect(BOOK + 19, 3, 148, 200)), MENU);
        assertFalse(tall.label(0).moved(), "the picture reaches the buttons below the book");
    }

    /** Scribble with two pages open on the same screen, its menu buttons and its column of buttons at the book's left edge. */
    private static final Book TWO = new Book((WIDTH - 318) / 2, 2, 2);
    private static final List<Rect> SCRIBBLE = List.of(new Rect(WIDTH / 2 - 100, 196, 98, 20), new Rect(WIDTH / 2 + 2, 196, 98, 20),
            new Rect(TWO.x(), 18, 12, 24), new Rect(TWO.x(), 46, 12, 24), new Rect(TWO.x(), 156, 12, 12));

    private static Rect document(Book book, int page) {
        return new Rect(book.x() + page * 126 + 19, book.y() + 1, 148, 183);
    }

    private static Rect pageButtons(Book book, int page, int shift) {
        return new Rect(book.x() + page * 126 + 78 + shift, book.y() + 159, 28, 12);
    }

    private static Rect column(Spot spot) {
        return new Rect(spot.x(), spot.y(), PageControls.TOOL, 2 * PageControls.TOOL + PageControls.TOOL_GAP);
    }

    private static void apart(List<Rect> rects) {
        for (int i = 0; i < rects.size(); i++) {
            for (int j = i + 1; j < rects.size(); j++) {
                assertFalse(rects.get(i).intersects(rects.get(j)), rects.get(i) + " and " + rects.get(j));
            }
        }
    }

    @Test
    void twoOpenPagesGetACounterEachUnderTheirOwnPage() {
        var pictures = List.of(document(TWO, 0), document(TWO, 1));
        var placed = PageControls.place(TWO, WIDTH, HEIGHT, List.of(LABEL, LABEL), List.of(), pictures, SCRIBBLE);
        for (int page = 0; page < 2; page++) {
            assertTrue(placed.label(page).moved());
            assertEquals(TWO.x() + page * 126 + 93, placed.label(page).centre());
        }
        List<Rect> all = new ArrayList<>(SCRIBBLE);
        all.addAll(List.of(label(placed, 0), label(placed, 1), back(placed), forward(placed)));
        apart(all);
        for (Rect control : all.subList(SCRIBBLE.size(), all.size())) {
            for (Rect picture : pictures) assertFalse(control.intersects(picture), control + " is on a picture");
        }
        assertTrue(back(placed).x() < pictures.get(0).x());
        assertTrue(forward(placed).x() > pictures.get(1).x() + 100);
    }

    @Test
    void aPageWithoutAPictureKeepsItsCounter() {
        // Narrower than the page: a full-page one reaches three pixels into the counter of the page before it.
        Rect right = new Rect(TWO.page(1) + 40, 3, 110, 183);
        var placed = PageControls.place(TWO, WIDTH, HEIGHT, List.of(LABEL, LABEL), List.of(), List.of(right), SCRIBBLE);
        assertFalse(placed.label(0).moved());
        assertTrue(placed.label(1).moved());
        var none = PageControls.place(TWO, WIDTH, HEIGHT, List.of(LABEL, LABEL), List.of(), List.of(), SCRIBBLE);
        assertEquals(TWO.x() + 43, none.backX());
        assertEquals(TWO.x() + 2 * 126 - 10, none.forwardX());
        assertEquals(TWO.y() + 157, none.arrowY());
    }

    @Test
    void theButtonsThatInsertAndDeleteAPageLeaveThePictureToo() {
        for (Book book : List.of(TWO, new Book(BOOK, 2, 1))) {
            List<Rect> pictures = new ArrayList<>(), tools = new ArrayList<>();
            for (int page = 0; page < book.pages(); page++) {
                pictures.add(document(book, page));
                tools.add(pageButtons(book, page, book.pages() == 1 ? 0 : page == 0 ? 32 : -32));
            }
            List<Rect> taken = SCRIBBLE.stream().map(r -> r.w() == 12 ? new Rect(book.x(), r.y(), r.w(), r.h()) : r).toList();
            var placed = PageControls.place(book, WIDTH, HEIGHT, List.of(LABEL, LABEL).subList(0, book.pages()), tools, pictures, taken);
            List<Rect> all = new ArrayList<>(taken);
            all.addAll(List.of(back(placed), forward(placed)));
            for (int page = 0; page < book.pages(); page++) {
                assertTrue(placed.tools().get(page).moved());
                all.add(column(placed.tools().get(page)));
                all.add(label(placed, page));
            }
            apart(all);
            for (Rect picture : pictures) {
                for (Rect control : all.subList(taken.size(), all.size())) assertFalse(control.intersects(picture));
            }
        }
    }

    @Test
    void pageButtonsOnBarePaperStay() {
        var placed = PageControls.place(TWO, WIDTH, HEIGHT, List.of(LABEL, LABEL),
                List.of(pageButtons(TWO, 0, 32), pageButtons(TWO, 1, -32)), List.of(document(TWO, 0)), SCRIBBLE);
        assertTrue(placed.tools().get(0).moved());
        assertFalse(placed.tools().get(1).moved());
    }

    @Test
    void aBookScribbleHasCentredTakesItsControlsAlong() {
        Book low = new Book(BOOK, 60, 1);
        var placed = PageControls.place(low, WIDTH, 400, List.of(LABEL), List.of(), List.of(document(low, 0)), List.of());
        var high = PageControls.place(new Book(BOOK, 2, 1), WIDTH, 400, List.of(LABEL), List.of(), List.of(DOCUMENT), List.of());
        assertEquals(high.label(0).y() + 58, placed.label(0).y());
        assertEquals(high.arrowY() + 58, placed.arrowY());
        assertEquals(high.backX(), placed.backX());
    }
}
