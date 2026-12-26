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

/** Applies {@link PageControls} to a vanilla book screen, the reader's or the editor's. */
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
        List<Rect> pictures = new ArrayList<>();
        if (Config.INSTANCE.data().moveControls) for (ImageData image : images) pictures.add(PageControls.bounds(image, (screen.width - 192) / 2, 2));
        List<Rect> taken = new ArrayList<>();
        if (!pictures.isEmpty()) {
            for (GuiEventListener child : screen.children()) {
                if (child != back && child != forward && child != text && child instanceof AbstractWidget widget) {
                    taken.add(new Rect(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()));
                }
            }
        }
        int width = counter == null ? 0 : screen.getFont().width(counter);
        var placed = PageControls.place(screen.width, screen.height, width, pictures, taken);
        if (back != null) back.setPosition(placed.backX(), placed.arrowY());
        if (forward != null) forward.setPosition(placed.forwardX(), placed.arrowY());
        return placed;
    }

    /** The counter for a place outside the book: the vanilla black without a shadow would be lost on the world behind. */
    public static Component outside(Component counter) {
        return counter.copy().withStyle(style -> style.withColor(0xFFFFFF).withShadowColor(0xFF3F3F3F));
    }
}
