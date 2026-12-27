package io.github.jumperonjava.imaginebook.compat;

import io.github.jumperonjava.imaginebook.image.ImageData;
import io.github.jumperonjava.imaginebook.ui.PageControlsMover;
import io.github.jumperonjava.imaginebook.util.ControlPanelLayout.Rect;
import io.github.jumperonjava.imaginebook.util.PageControls;
import me.chrr.scribble.gui.PageNumberWidget;
import me.chrr.scribble.screen.ScribbleBookScreen;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

/**
 * Applies {@link PageControls} to Scribble's book screens. Scribble's counters are widgets of their own,
 * one for every open page, and its editor has two buttons per page between the arrows. Loaded only from the
 * mixins in {@code mixin/scribble}, which apply only when Scribble is installed.
 */
public final class ScribbleControls {
    /** Where ScribbleBookScreen.init() puts a counter: its right edge and its row in the book texture. */
    private static final int COUNTER_RIGHT = 148, COUNTER_Y = 16;

    /** Scribble's page counter; PageNumberWidgetMixin makes it legible against the world behind the book. */
    public interface Counter {
        void imaginebook$outside(boolean outside);
    }

    /** One of the editor's page buttons with the place Scribble gave it. */
    public record PageButton(AbstractWidget widget, int x, int y) {
        public PageButton(AbstractWidget widget) {
            this(widget, widget.getX(), widget.getY());
        }
    }

    private ScribbleControls() {}

    /**
     * Moves the controls for the pages now open. {@code images} gives the pictures of an open page,
     * {@code buttons} holds the insert and delete buttons of the pages in order, two for each, or nothing
     * in the reader.
     */
    public static void move(ScribbleBookScreen<?> screen, IntFunction<List<ImageData>> images, List<PageButton> buttons) {
        if (screen.backButton == null || screen.forwardButton == null) return;
        var book = new PageControls.Book(screen.getBackgroundX(), screen.getBackgroundY(), screen.pageNumbers.size());
        List<Rect> pictures = new ArrayList<>();
        List<Integer> widths = new ArrayList<>();
        for (int page = 0; page < book.pages(); page++) {
            pictures.addAll(PageControlsMover.pictures(images.apply(page), book.page(page), book.y()));
            widths.add(screen.pageNumbers.get(page).getWidth());
        }
        List<Rect> tools = new ArrayList<>();
        for (int i = 0; i + 1 < buttons.size(); i += 2) {
            PageButton first = buttons.get(i), second = buttons.get(i + 1);
            tools.add(new Rect(first.x(), first.y(), second.x() + second.widget().getWidth() - first.x(), first.widget().getHeight()));
        }
        List<GuiEventListener> moved = new ArrayList<>(screen.pageNumbers);
        moved.addAll(screen.textAreas);
        moved.add(screen.backButton);
        moved.add(screen.forwardButton);
        for (PageButton button : buttons) moved.add(button.widget());

        var placed = PageControls.place(book, screen.width, screen.height, widths, tools, pictures,
                PageControlsMover.others(screen, pictures, moved));
        screen.backButton.setPosition(placed.backX(), placed.arrowY());
        screen.forwardButton.setPosition(placed.forwardX(), placed.arrowY());
        for (int page = 0; page < book.pages(); page++) {
            PageNumberWidget counter = screen.pageNumbers.get(page);
            var label = placed.label(page);
            if (label.moved()) counter.setPosition(label.centre() - counter.getWidth() / 2, label.y());
            else counter.setPosition(book.page(page) + COUNTER_RIGHT - counter.getWidth(), book.y() + COUNTER_Y);
            ((Counter) counter).imaginebook$outside(label.moved());
        }
        for (int page = 0; page < tools.size(); page++) {
            var spot = placed.tools().get(page);
            for (int i = 0; i < 2; i++) {
                PageButton button = buttons.get(2 * page + i);
                if (spot.moved()) button.widget().setPosition(spot.x(), spot.y() + i * (PageControls.TOOL + PageControls.TOOL_GAP));
                else button.widget().setPosition(button.x(), button.y());
            }
        }
    }
}
