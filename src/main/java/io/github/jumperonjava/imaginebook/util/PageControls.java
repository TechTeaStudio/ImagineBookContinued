package io.github.jumperonjava.imaginebook.util;

import io.github.jumperonjava.imaginebook.image.ImageData;
import io.github.jumperonjava.imaginebook.util.ControlPanelLayout.Rect;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a book's page counter ("Page 2 of 3") and its two arrows go. Vanilla draws them over the page,
 * so a picture that fills it, a passport or a certificate, had them printed across its text. What a
 * picture covers moves off it: the counter under the book, the arrows to its sides. Pages without such a
 * picture keep the vanilla places, and so does a control that finds no free room.
 */
public final class PageControls {
    public static final int ARROW_WIDTH = 23;
    public static final int ARROW_HEIGHT = 13;
    private static final int BOOK_WIDTH = 192;
    private static final int BOOK_TOP = 2;
    /** The visible page inside the 192 pixel wide book texture, and the row where it ends. */
    private static final int PAGE_LEFT = 20, PAGE_RIGHT = 166, PAGE_BOTTOM = 182;
    private static final int LABEL_RIGHT = 148, LABEL_Y = BOOK_TOP + 16, LABEL_HEIGHT = 8;
    private static final int BACK_X = 43, FORWARD_X = 116, ARROW_Y = BOOK_TOP + 157;
    private static final int GAP = 4;

    /** {@code labelCentre} and {@code labelY} count only when the counter moved; else vanilla draws it. */
    public record Placement(boolean labelMoved, int labelCentre, int labelY, int backX, int forwardX, int arrowY) {
    }

    private PageControls() {}

    public static Placement vanilla(int screenWidth) {
        int book = (screenWidth - BOOK_WIDTH) / 2;
        return new Placement(false, 0, 0, book + BACK_X, book + FORWARD_X, ARROW_Y);
    }

    /** {@code taken} is every other widget of the screen, shown or not. */
    public static Placement place(int screenWidth, int screenHeight, int labelWidth, List<Rect> pictures, List<Rect> taken) {
        Placement vanilla = vanilla(screenWidth);
        int book = (screenWidth - BOOK_WIDTH) / 2;

        boolean labelMoved = false;
        int centre = 0, labelY = 0;
        List<Rect> over = covering(pictures, new Rect(book + LABEL_RIGHT - labelWidth, LABEL_Y, labelWidth, LABEL_HEIGHT));
        if (!over.isEmpty()) {
            centre = book + (PAGE_LEFT + PAGE_RIGHT) / 2;
            labelY = Math.max(PAGE_BOTTOM, over.stream().mapToInt(r -> r.y() + r.h()).max().getAsInt()) + 1;
            Rect label = new Rect(centre - labelWidth / 2, labelY, labelWidth, LABEL_HEIGHT);
            labelMoved = labelY + LABEL_HEIGHT <= screenHeight && free(label, pictures, taken);
        }

        List<Rect> under = new ArrayList<>(covering(pictures, arrow(vanilla.backX(), ARROW_Y)));
        under.addAll(covering(pictures, arrow(vanilla.forwardX(), ARROW_Y)));
        int back = vanilla.backX(), forward = vanilla.forwardX(), arrowY = ARROW_Y;
        if (!under.isEmpty()) {
            int left = Math.min(book + PAGE_LEFT, under.stream().mapToInt(Rect::x).min().getAsInt()) - GAP - ARROW_WIDTH;
            int right = Math.max(book + PAGE_RIGHT, under.stream().mapToInt(r -> r.x() + r.w()).max().getAsInt()) + GAP;
            // Both at one height, the free one nearest to where vanilla has them.
            for (int step = 0; step <= ARROW_Y && back == vanilla.backX(); step++) {
                for (int y : new int[]{ARROW_Y - step, ARROW_Y + step}) {
                    if (left < 0 || right + ARROW_WIDTH > screenWidth || y < 0 || y + ARROW_HEIGHT > screenHeight) continue;
                    if (!free(arrow(left, y), pictures, taken) || !free(arrow(right, y), pictures, taken)) continue;
                    back = left;
                    forward = right;
                    arrowY = y;
                    break;
                }
            }
        }
        return new Placement(labelMoved, centre, labelY, back, forward, arrowY);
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

    private static Rect arrow(int x, int y) {
        return new Rect(x, y, ARROW_WIDTH, ARROW_HEIGHT);
    }

    private static List<Rect> covering(List<Rect> pictures, Rect control) {
        return pictures.stream().filter(control::intersects).toList();
    }

    private static boolean free(Rect control, List<Rect> pictures, List<Rect> taken) {
        return pictures.stream().noneMatch(control::intersects) && taken.stream().noneMatch(control::intersects);
    }
}
