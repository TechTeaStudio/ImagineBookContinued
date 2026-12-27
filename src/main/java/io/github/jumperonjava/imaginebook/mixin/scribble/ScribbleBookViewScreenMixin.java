package io.github.jumperonjava.imaginebook.mixin.scribble;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.jumperonjava.imaginebook.ImageSerializer;
import io.github.jumperonjava.imaginebook.compat.ScribbleControls;
import io.github.jumperonjava.imaginebook.compat.ScribblePages;
import io.github.jumperonjava.imaginebook.image.ImageData;
import io.github.jumperonjava.imaginebook.util.ImageTags;
import me.chrr.scribble.screen.ScribbleBookScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

/**
 * The pictures of a book in Scribble's reader, which replaces the vanilla one that {@code BookScreenMixin}
 * patches. Skipped when Scribble is not installed.
 */
@Pseudo
@Mixin(targets = "me.chrr.scribble.screen.ScribbleBookViewScreen", remap = false)
public abstract class ScribbleBookViewScreenMixin extends ScribbleBookScreen<Component> {
    @Shadow protected BookViewScreen.BookAccess book;

    // A lectern swaps the book while the screen is open, so the pages are parsed again for a new one.
    @Unique private BookViewScreen.BookAccess imaginebook$parsedBook;
    @Unique private final List<List<ImageData>> imaginebook$pages = new ArrayList<>();

    protected ScribbleBookViewScreenMixin(Component title) { super(title); }

    @Unique
    private List<List<ImageData>> imaginebook$pages() {
        if (imaginebook$parsedBook != book) {
            imaginebook$parsedBook = book;
            imaginebook$pages.clear();
            for (Component text : book.pages()) {
                imaginebook$pages.add(ImageSerializer.parsePage(text.getString()));
            }
        }
        return imaginebook$pages;
    }

    // The reader shows the page without its image tags; the book itself keeps them.
    @ModifyReturnValue(method = "getPage(I)Lnet/minecraft/network/chat/Component;", at = @At("RETURN"))
    private Component imaginebook$hideTags(Component page) {
        return ImageTags.strip(page);
    }

    // Scribble draws the page text as widgets, in super, above these images.
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        List<List<ImageData>> pages = imaginebook$pages();
        ScribbleControls.move(this, slot -> currentPage + slot < 0 || currentPage + slot >= pages.size() ? List.of()
                : pages.get(currentPage + slot), List.of());
        for (int slot = 0; slot < pagesToShow; slot++) {
            int page = currentPage + slot;
            if (page < 0 || page >= pages.size()) continue;
            for (ImageData image : pages.get(page).reversed()) {
                image.renderImage(graphics, ScribblePages.originX(getBackgroundX(), slot), getBackgroundY());
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }
}
