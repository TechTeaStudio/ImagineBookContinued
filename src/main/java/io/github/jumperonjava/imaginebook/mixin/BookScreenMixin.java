package io.github.jumperonjava.imaginebook.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jumperonjava.imaginebook.ImageSerializer;
import io.github.jumperonjava.imaginebook.image.ImageData;
import io.github.jumperonjava.imaginebook.ui.PageControlsMover;
import io.github.jumperonjava.imaginebook.util.ImageTags;
import io.github.jumperonjava.imaginebook.util.PageControls;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(BookViewScreen.class)
public abstract class BookScreenMixin extends Screen {
    @Shadow private int currentPage;
    @Shadow private PageButton forwardButton;
    @Shadow private PageButton backButton;
    @Unique private final List<List<ImageData>> imaginebook$pages = new ArrayList<>();
    @Unique private PageControls.Placement imaginebook$controls;

    @Shadow private Component getPageNumberMessage() { throw new AssertionError(); }

    protected BookScreenMixin(Component title) { super(title); }

    @Inject(method = "<init>(Lnet/minecraft/client/gui/screens/inventory/BookViewScreen$BookAccess;Z)V", at = @At("TAIL"))
    private void imaginebook$construct(BookViewScreen.BookAccess access, boolean sound, CallbackInfo ci) {
        imaginebook$parse(access);
    }

    @Inject(method = "setBookAccess", at = @At("TAIL"))
    private void imaginebook$setAccess(BookViewScreen.BookAccess access, CallbackInfo ci) {
        imaginebook$parse(access);
    }

    @Unique
    private void imaginebook$parse(BookViewScreen.BookAccess access) {
        imaginebook$pages.clear();
        for (Component text : access.pages()) {
            imaginebook$pages.add(ImageSerializer.parsePage(text.getString()));
        }
    }

    // The reader shows the page without its image tags; the book itself keeps them. visitText fetches the
    // page, splits it into lines and caches them, so clicks on text styles match what is shown.
    @ModifyExpressionValue(method = "visitText", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/BookViewScreen$BookAccess;getPage(I)Lnet/minecraft/network/chat/Component;"))
    private Component imaginebook$hideTags(Component page) {
        return ImageTags.strip(page);
    }

    // The counter is drawn over the page; where a picture lies there it goes under the book instead.
    @WrapOperation(method = "visitText", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/ActiveTextCollector;accept(Lnet/minecraft/client/gui/TextAlignment;IILnet/minecraft/network/chat/Component;)V"))
    private void imaginebook$moveCounter(ActiveTextCollector text, TextAlignment alignment, int x, int y, Component counter,
                                         Operation<Void> original) {
        var placed = imaginebook$controls;
        if (placed == null || !placed.label(0).moved()) {
            original.call(text, alignment, x, y, counter);
        } else {
            original.call(text, TextAlignment.CENTER, placed.label(0).centre(), placed.label(0).y(), PageControlsMover.outside(counter));
        }
    }

    // Vanilla draws text and controls above these images, after extracting the background.
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void imaginebook$render(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        List<ImageData> images = currentPage < 0 || currentPage >= imaginebook$pages.size() ? List.of() : imaginebook$pages.get(currentPage);
        imaginebook$controls = PageControlsMover.move(this, images, getPageNumberMessage(), backButton, forwardButton, null);
        for (ImageData image : images.reversed()) {
            image.renderImage(graphics, (width - 192) / 2, 2);
        }
    }
}
