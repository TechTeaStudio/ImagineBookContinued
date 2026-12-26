package io.github.jumperonjava.imaginebook.util;

import io.github.jumperonjava.imaginebook.util.ControlPanelLayout.Rect;
import io.github.jumperonjava.imaginebook.util.PageControls.Placement;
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
        return new Rect(p.labelCentre() - LABEL / 2, p.labelY(), LABEL, 8);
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
        assertTrue(placed.labelMoved());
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
        assertTrue(top.labelMoved());
        assertEquals(PageControls.vanilla(WIDTH).backX(), top.backX());
        var bottom = place(List.of(new Rect(BOOK + 30, 120, 130, 60)), MENU);
        assertFalse(bottom.labelMoved());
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
        assertFalse(tall.labelMoved(), "the picture reaches the buttons below the book");
    }
}
