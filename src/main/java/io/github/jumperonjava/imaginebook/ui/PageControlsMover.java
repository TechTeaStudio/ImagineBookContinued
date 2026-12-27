package io.github.jumperonjava.imaginebook.ui;

import io.github.jumperonjava.imaginebook.Config;
import io.github.jumperonjava.imaginebook.image.ImageData;
import io.github.jumperonjava.imaginebook.util.ControlPanelLayout.Rect;
import io.github.jumperonjava.imaginebook.util.PageControls;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Applies {@link PageControls} to a vanilla book screen, the reader's or the editor's. Scribble's are in {@code compat.ScribbleControls}. */
public final class PageControlsMover {
    private PageControlsMover() {}

    /**
     * Moves the arrows for the page now shown and returns the placement, for the counter.
     * {@code text} is the editor's page field, which lies under everything; null in the reader. The
     * arrows are null until the screen is built. With the setting off everything keeps, or gets back, its
     * vanilla place.
     */
    public static PageControls.Placement move(Screen screen, List<ImageData> images, Component counter,
                                              AbstractWidget back, AbstractWidget forward, AbstractWidget text) {
        var book = PageControls.Book.vanilla(screen.width);
        List<Rect> pictures = pictures(images, book.x(), book.y());
        List<GuiEventListener> moved = new ArrayList<>();
        moved.add(back);
        moved.add(forward);
        moved.add(text);
        int width = counter == null ? 0 : screen.getFont().width(counter);
        var placed = PageControls.place(screen.width, screen.height, width, pictures, others(screen, pictures, moved));
        if (back != null) back.setPosition(placed.backX(), placed.arrowY());
        if (forward != null) forward.setPosition(placed.forwardX(), placed.arrowY());
        return placed;
    }

    /** What the pictures of a page cover; nothing when the player keeps the controls in their usual places. */
    public static List<Rect> pictures(List<ImageData> images, int bookX, int bookY) {
        List<Rect> pictures = new ArrayList<>();
        if (Config.INSTANCE.data().moveControls) {
            for (ImageData image : images) pictures.add(PageControls.bounds(image, bookX, bookY));
        }
        return pictures;
    }

    /** Every widget of the screen but the ones that are being moved, shown or not. */
    public static List<Rect> others(Screen screen, List<Rect> pictures, List<? extends GuiEventListener> moved) {
        List<Rect> taken = new ArrayList<>();
        if (pictures.isEmpty()) return taken;
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget && moved.stream().noneMatch(each -> each == child)) {
                taken.add(new Rect(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()));
            }
        }
        return taken;
    }

    /** The counter for a place outside the book: the vanilla black without a shadow would be lost on the world behind. */
    public static Component outside(Component counter) {
        return counter.copy().withStyle(style -> style.withColor(0xFFFFFF).withShadowColor(0xFF3F3F3F));
    }
}
