package io.github.jumperonjava.imaginebook.mixin.scribble;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jumperonjava.imaginebook.compat.ScribbleControls;
import io.github.jumperonjava.imaginebook.ui.PageControlsMover;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Scribble's page counter draws itself black, for the paper. Moved under the book (ScribbleControls) it
 * lies on the world behind, so there it is white with a shadow, also while a page number is typed into
 * it. Skipped when Scribble is not installed.
 */
@Pseudo
@Mixin(targets = "me.chrr.scribble.gui.PageNumberWidget", remap = false)
public abstract class PageNumberWidgetMixin implements ScribbleControls.Counter {
    @Unique private static final int imaginebook$WHITE = 0xFFFFFFFF;

    @Unique private boolean imaginebook$outside;

    @Override
    public void imaginebook$outside(boolean outside) {
        imaginebook$outside = outside;
    }

    @WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"))
    private void imaginebook$text(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color, boolean shadow,
                                  Operation<Void> original) {
        original.call(graphics, font, imaginebook$outside ? PageControlsMover.outside(text) : text, x, y, color, shadow);
    }

    @WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)V"))
    private void imaginebook$typed(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color, boolean shadow,
                                   Operation<Void> original) {
        original.call(graphics, font, text, x, y, imaginebook$outside ? imaginebook$WHITE : color, imaginebook$outside || shadow);
    }

    @WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
    private void imaginebook$caret(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int color,
                                   Operation<Void> original) {
        original.call(graphics, left, top, right, bottom, imaginebook$outside ? imaginebook$WHITE : color);
    }
}
