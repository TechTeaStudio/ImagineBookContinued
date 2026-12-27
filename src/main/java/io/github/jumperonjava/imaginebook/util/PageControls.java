package io.github.jumperonjava.imaginebook.util;

import io.github.jumperonjava.imaginebook.image.ImageData;
import io.github.jumperonjava.imaginebook.util.ControlPanelLayout.Rect;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/**
 * Where a book's page counter ("Page 2 of 3") and its two arrows go. The game draws them over the page,
 * so a picture that fills it, a passport or a certificate, had them printed across its text. What a
 * picture covers moves off it: the counter under its page, the arrows to the sides of the book, and
 * Scribble's buttons that insert and delete a page to the sides too. Pages without such a picture keep
 * the usual places, and so does a control that finds no free room.
 */
public final class PageControls {
    public static final int ARROW_WIDTH = 23;
    public static final int ARROW_HEIGHT = 13;
    /** One of Scribble's page buttons; the two of a page stand one above the other once they have moved. */
    public static final int TOOL = 12;
    public static final int TOOL_GAP = 2;
    /** The distance between two pages open side by side. */
    private static final int PAGE_STEP = 126;
    private static final int BOOK_WIDTH = 192;
    /** The visible page inside the 192 pixel wide book texture, and the row where it ends. */
    private static final int PAGE_LEFT = 20, PAGE_RIGHT = 166, PAGE_BOTTOM = 180;
    private static final int LABEL_RIGHT = 148, LABEL_Y = 16, LABEL_HEIGHT = 8;
    private static final int BACK_X = 43, FORWARD_X = 116, ARROW_Y = 157;
    private static final int TOOLS_HEIGHT = 2 * TOOL + TOOL_GAP;
    private static final int GAP = 4;

    /** The book on the screen: the top left corner of its texture and how many pages lie open side by side. */
    public record Book(int x, int y, int pages) {
        public static Book vanilla(int screenWidth) {
            return new Book((screenWidth - BOOK_WIDTH) / 2, 2, 1);
        }

        /** The left edge of the 192 pixel wide frame a page's pictures are placed in. */
        public int page(int index) {
            return x + index * PAGE_STEP;
        }

        private int last() {
            return page(pages - 1);
        }
    }

    /** {@code centre} and {@code y} count only for a counter that moved; the usual place is the screen's own. */
    public record Label(boolean moved, int centre, int y) {}

    /** The top left corner of a page's two buttons, one above the other; counts only when they moved. */
    public record Spot(boolean moved, int x, int y) {}

    public record Placement(List<Label> labels, int backX, int forwardX, int arrowY, List<Spot> tools) {
        public Label label(int page) {
            return labels.get(page);
        }
    }

    private PageControls() {}

    public static Placement vanilla(int screenWidth) {
        return place(screenWidth, 0, 0, List.of(), List.of());
    }

    /** The vanilla book: one page, no page buttons. */
    public static Placement place(int screenWidth, int screenHeight, int labelWidth, List<Rect> pictures, List<Rect> taken) {
        return place(Book.vanilla(screenWidth), screenWidth, screenHeight, List.of(labelWidth), List.of(), pictures, taken);
    }

    /**
     * {@code labelWidths} holds the counter's width for every open page, {@code tools} the place of the
     * two page buttons of every page, empty when the screen has none, and {@code taken} every other
     * widget of the screen, shown or not.
     */
    public static Placement place(Book book, int screenWidth, int screenHeight, List<Integer> labelWidths, List<Rect> tools,
                                  List<Rect> pictures, List<Rect> taken) {
        List<Rect> busy = new ArrayList<>(taken);
        busy.addAll(pictures);

        List<Label> labels = new ArrayList<>();
        for (int page = 0; page < labelWidths.size(); page++) {
            int width = labelWidths.get(page);
            Rect usual = new Rect(book.page(page) + LABEL_RIGHT - width, book.y() + LABEL_Y, width, LABEL_HEIGHT);
            List<Rect> over = covering(pictures, usual);
            int centre = book.page(page) + (PAGE_LEFT + PAGE_RIGHT) / 2;
            int y = Math.max(book.y() + PAGE_BOTTOM, bottom(over)) + 1;
            Rect label = new Rect(centre - width / 2, y, width, LABEL_HEIGHT);
            boolean moved = !over.isEmpty() && y + LABEL_HEIGHT <= screenHeight && free(label, busy);
            labels.add(new Label(moved, centre, y));
            busy.add(moved ? label : usual);
        }

        int usualY = book.y() + ARROW_Y;
        int back = book.x() + BACK_X, forward = book.last() + FORWARD_X, arrowY = usualY;
        List<Rect> under = covering(pictures, arrow(back, usualY));
        under.addAll(covering(pictures, arrow(forward, usualY)));
        if (!under.isEmpty()) {
            int left = leftOf(book, under) - ARROW_WIDTH, right = rightOf(book, under);
            // Both at one height, the free one nearest to their usual row.
            int y = left < 0 || right + ARROW_WIDTH > screenWidth ? -1 : nearest(usualY, screenHeight - ARROW_HEIGHT,
                    row -> free(arrow(left, row), busy) && free(arrow(right, row), busy));
            if (y >= 0) {
                back = left;
                forward = right;
                arrowY = y;
            }
        }
        busy.add(arrow(back, arrowY));
        busy.add(arrow(forward, arrowY));

        List<Spot> spots = new ArrayList<>();
        for (int page = 0; page < tools.size(); page++) {
            List<Rect> over = covering(pictures, tools.get(page));
            // The left one of two pages has them on the left; a single page keeps them off the side of Scribble's own buttons.
            boolean leftSide = page == 0 && book.pages() > 1;
            boolean edge = leftSide || page == book.pages() - 1;
            int x = leftSide ? leftOf(book, over) - TOOL : rightOf(book, over);
            int y = over.isEmpty() || !edge || x < 0 || x + TOOL > screenWidth ? -1
                    : nearest(usualY - GAP - TOOLS_HEIGHT, screenHeight - TOOLS_HEIGHT, row -> free(column(x, row), busy));
            spots.add(new Spot(y >= 0, x, y));
            busy.add(y >= 0 ? column(x, y) : tools.get(page));
        }
        return new Placement(labels, back, forward, arrowY, spots);
    }

    /** The upright rectangle a picture takes on the screen, mirrored or turned as it may be. */
    public static Rect bounds(ImageData image, int bookX, int bookY) {
        double w = Math.abs(image.renderWidth()), h = Math.abs(image.renderHeight());
        double centreX = bookX + image.x() + image.renderWidth() / 2, centreY = bookY + image.y() + image.renderHeight() / 2;
        double turn = Math.toRadians(image.rotation), cos = Math.abs(Math.cos(turn)), sin = Math.abs(Math.sin(turn));
        double width = w * cos + h * sin, height = w * sin + h * cos;
        int left = (int) Math.floor(centreX - width / 2), top = (int) Math.floor(centreY - height / 2);
        return new Rect(left, top, (int) Math.ceil(centreX + width / 2) - left, (int) Math.ceil(centreY + height / 2) - top);
    }

    /** The right edge for a control left of the book and of these pictures. */
    private static int leftOf(Book book, List<Rect> pictures) {
        return Math.min(book.x() + PAGE_LEFT, pictures.stream().mapToInt(Rect::x).min().orElse(Integer.MAX_VALUE)) - GAP;
    }

    /** The left edge for a control right of the book and of these pictures. */
    private static int rightOf(Book book, List<Rect> pictures) {
        return Math.max(book.last() + PAGE_RIGHT, pictures.stream().mapToInt(r -> r.x() + r.w()).max().orElse(Integer.MIN_VALUE)) + GAP;
    }

    private static int bottom(List<Rect> pictures) {
        return pictures.stream().mapToInt(r -> r.y() + r.h()).max().orElse(Integer.MIN_VALUE);
    }

    /** The free row nearest to {@code wanted}, from the top of the screen to {@code last}; -1 when there is none. */
    private static int nearest(int wanted, int last, IntPredicate free) {
        for (int step = 0; step <= Math.max(wanted, last - wanted); step++) {
            for (int y : new int[]{wanted - step, wanted + step}) {
                if (y >= 0 && y <= last && free.test(y)) return y;
            }
        }
        return -1;
    }

    private static Rect arrow(int x, int y) {
        return new Rect(x, y, ARROW_WIDTH, ARROW_HEIGHT);
    }

    private static Rect column(int x, int y) {
        return new Rect(x, y, TOOL, TOOLS_HEIGHT);
    }

    private static List<Rect> covering(List<Rect> pictures, Rect control) {
        return new ArrayList<>(pictures.stream().filter(control::intersects).toList());
    }

    private static boolean free(Rect control, List<Rect> busy) {
        return busy.stream().noneMatch(control::intersects);
    }
}
