package io.github.jumperonjava.imaginebook.util;

import io.github.jumperonjava.imaginebook.image.ImageData;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The client command that puts a picture on a page of the book and quill in hand, so pages can be
 * filled from chat (and from mods that paste chat lines, like Tupenter) instead of the editor:
 *
 * <pre>/imaginebook page &lt;page&gt; &lt;link&gt; [x y width% height% [rotation]]</pre>
 *
 * {@code /ibook} is the short form. The page's text becomes the picture, written exactly as the editor
 * writes it (link code, compatible mode). Without a placement the picture fills the text area, as a
 * new picture in the editor does. Pure: parsing and page arithmetic only; the game side is
 * {@code compat.BookCommand}.
 */
public final class PageCommand {
    public static final int MAX_PAGES = 100;
    public static final int MAX_PAGE_LENGTH = 1024;
    private static final List<String> NAMES = List.of("imaginebook", "ibook");
    public static final String USAGE = "/imaginebook page <page> <link> [x y width% height% [rotation]]";

    public record Request(int page, ImageData image) {}

    private PageCommand() {}

    /** True for a command line (without the slash) that this command owns. */
    public static boolean handles(String command) {
        String first = command.strip().split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        return NAMES.contains(first);
    }

    public static Request parse(String command) {
        String[] a = command.strip().split("\\s+");
        if (a.length < 4 || !a[1].equalsIgnoreCase("page")) throw new IllegalArgumentException("usage");
        int page = integer(a[2]);
        if (page < 1 || page > MAX_PAGES) throw new IllegalArgumentException("page");
        String link = a[3];
        ImageData image = new ImageData(LinkCodes.encode(LinkCodes.directImgurLink(link)),
                (short) ImageFit.PAGE_X, (short) ImageFit.PAGE_Y, 1, 1);
        int rest = a.length - 4;
        if (rest != 0 && rest != 4 && rest != 5) throw new IllegalArgumentException("usage");
        if (rest >= 4) {
            image.x = number(a[4]);
            image.y = number(a[5]);
            image.widthFraction = number(a[6]) / 100f;
            image.heightFraction = number(a[7]) / 100f;
        }
        if (rest == 5) image.rotation = number(a[8]);
        return new Request(page, image);
    }

    /** The book's pages with page {@code page} (from 1) set to {@code text}; missing pages come in empty. */
    public static List<String> setPage(List<String> pages, int page, String text) {
        if (page < 1 || page > MAX_PAGES) throw new IllegalArgumentException("page");
        if (text.length() > MAX_PAGE_LENGTH) throw new IllegalArgumentException("length");
        List<String> out = new ArrayList<>(pages);
        while (out.size() < page) out.add("");
        out.set(page - 1, text);
        return out;
    }

    private static int integer(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("usage");
        }
    }

    private static float number(String s) {
        try {
            float f = Float.parseFloat(s);
            if (!Float.isFinite(f)) throw new IllegalArgumentException("usage");
            return f;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("usage");
        }
    }
}
