package io.github.jumperonjava.imaginebook.util;

import io.github.jumperonjava.imaginebook.image.ImageData;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The client command that puts a picture on a page of the book and quill in hand, so pages can be
 * filled from chat (and from mods that paste chat lines, like Tupenter) instead of the editor:
 *
 * <pre>/imaginebook page &lt;page&gt; &lt;link&gt; [x y width% height% [rotation]]
 * /imaginebook pages &lt;x&gt; &lt;y&gt; &lt;width%&gt; &lt;height%&gt; &lt;link&gt; [link ...]</pre>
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
    public static final String USAGE = "/imaginebook page <page> <link> [x y width% height% [rotation]]"
            + " | /imaginebook pages <x> <y> <width%> <height%> <link> [link ...]";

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

    /**
     * Every picture the command asks for: one for {@code page}, or one per link for
     * {@code pages <x> <y> <width%> <height%> <link> [link ...]}, which fills pages 1, 2, 3... in order.
     * All of them go into the book as one edit: a server may drop a second edit that comes soon after
     * the first, so several {@code page} commands in a row can lose a page.
     */
    public static List<Request> parseAll(String command) {
        String[] a = command.strip().split("\\s+");
        if (a.length < 2 || !a[1].equalsIgnoreCase("pages")) return List.of(parse(command));
        if (a.length < 7) throw new IllegalArgumentException("usage");
        int count = a.length - 6;
        if (count > MAX_PAGES) throw new IllegalArgumentException("page");
        float x = number(a[2]), y = number(a[3]), w = number(a[4]) / 100f, h = number(a[5]) / 100f;
        List<Request> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ImageData image = new ImageData(LinkCodes.encode(LinkCodes.directImgurLink(a[6 + i])), (short) 0, (short) 0, w, h);
            image.x = x;
            image.y = y;
            out.add(new Request(i + 1, image));
        }
        return out;
    }

    /** The book's pages after every request, each written by {@code write}; the rest stay as they were. */
    public static List<String> setPages(List<String> pages, List<Request> requests, java.util.function.Function<Request, String> write) {
        List<String> out = pages;
        for (Request r : requests) out = setPage(out, r.page(), write.apply(r));
        return out;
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
