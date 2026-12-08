package io.github.jumperonjava.imaginebook.compat;

import io.github.jumperonjava.imaginebook.editor.BookImageEditor;
import me.chrr.scribble.text.StyledText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.component.WritableBookContent;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A Scribble book page for {@link BookImageEditor}. Scribble keeps a page as styled text and stores it
 * in the book as text with formatting codes. The editor reads the plain characters and a change
 * replaces only the span that differs inside the styled text, so the player's styling stays exactly
 * (the stored form cannot spell every style); the page limit still counts the formatting codes the
 * book holds. Loaded only from the
 * mixins in {@code mixin/scribble}, which apply only when Scribble is installed.
 *
 * <p>Scribble shows one or two pages side by side. Each is laid out like the vanilla 192-wide book,
 * {@link #PAGE_STEP} pixels apart, so a picture keeps the place it has in the vanilla screens.
 */
public final class ScribblePages {
    /** The distance between the two pages of an open Scribble book. */
    public static final int PAGE_STEP = 126;
    private static final int VANILLA_BOOK_WIDTH = 192;
    private static final int VANILLA_BOOK_Y = 2;

    private ScribblePages() {}

    public static BookImageEditor.Page page(Supplier<StyledText> text, Consumer<StyledText> setText) {
        return new BookImageEditor.Page() {
            @Override
            public String text() {
                return text.get().getPlainText();
            }

            @Override
            public void setText(String value) {
                setText.accept(withPlainText(text.get(), value));
            }

            @Override
            public int limit() {
                StyledText now = text.get();
                return WritableBookContent.PAGE_EDIT_LENGTH
                        - (now.getAsFormattedStringLossy().length() - now.getLength());
            }
        };
    }

    /**
     * {@code text} with its characters changed to {@code plain}: only the span that differs is replaced,
     * in the style of the text it replaces (or follows), and every other styled run stays as it is.
     */
    public static StyledText withPlainText(StyledText text, String plain) {
        String old = text.getPlainText();
        int start = 0;
        int common = Math.min(old.length(), plain.length());
        while (start < common && old.charAt(start) == plain.charAt(start)) start++;
        int tail = 0;
        while (tail < common - start
                && old.charAt(old.length() - 1 - tail) == plain.charAt(plain.length() - 1 - tail)) tail++;
        int end = old.length() - tail;
        if (start == end && plain.length() == old.length()) return text;
        Style style = styleAt(text, start < end ? start : start - 1);
        StyledText changed = new StyledText(plain.substring(start, plain.length() - tail), style);
        return text.subText(0, start).insert(start, changed)
                .insert(start + changed.getLength(), text.subText(end, old.length()));
    }

    /** The style of the character at {@code index}; of the first character when the index is before it. */
    private static Style styleAt(StyledText text, int index) {
        int[] position = {0};
        return text.visit((style, part) -> {
            position[0] += part.length();
            return position[0] > index && !part.isEmpty() ? Optional.of(style) : Optional.<Style>empty();
        }, Style.EMPTY).orElse(Style.EMPTY);
    }

    /** Where the vanilla book's left edge would be for the page in this slot (0 is the left page). */
    public static int originX(int backgroundX, int slot) {
        return backgroundX + slot * PAGE_STEP;
    }

    /** The screen middle {@link BookImageEditor} expects for hit tests on the page in this slot. */
    public static int centerX(int backgroundX, int slot) {
        return originX(backgroundX, slot) + VANILLA_BOOK_WIDTH / 2;
    }

    /** The mouse height {@link BookImageEditor} expects: it assumes the vanilla book's top edge. */
    public static double bookMouseY(double mouseY, int backgroundY) {
        return mouseY - backgroundY + VANILLA_BOOK_Y;
    }
}
