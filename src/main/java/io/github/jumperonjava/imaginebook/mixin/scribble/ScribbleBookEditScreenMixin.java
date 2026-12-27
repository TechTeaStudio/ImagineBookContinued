package io.github.jumperonjava.imaginebook.mixin.scribble;

import io.github.jumperonjava.imaginebook.Config;
import io.github.jumperonjava.imaginebook.compat.ScribbleControls;
import io.github.jumperonjava.imaginebook.compat.ScribblePages;
import io.github.jumperonjava.imaginebook.editor.BookImageEditor;
import io.github.jumperonjava.imaginebook.image.ImageData;
import io.github.jumperonjava.imaginebook.resolvers.AsyncImageDownloader;
import io.github.jumperonjava.imaginebook.ui.ControlButton;
import io.github.jumperonjava.imaginebook.util.ControlPanelLayout;
import io.github.jumperonjava.imaginebook.util.ImageFit;
import io.github.jumperonjava.imaginebook.util.ImageWriter;
import io.github.jumperonjava.imaginebook.util.LinkCodes;
import me.chrr.scribble.gui.edit.RichEditBox;
import me.chrr.scribble.screen.ScribbleBookScreen;
import me.chrr.scribble.text.StyledText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Scribble's book editor as a thin adapter over {@link BookImageEditor}, the way
 * {@code NewBookEditScreenMixin} is one for the vanilla editor that Scribble replaces. Scribble shows
 * one or two pages at once, so there is an editor per visible page; the controls work on one of them,
 * the page whose picture was clicked or else the page the player is typing in. Skipped when Scribble
 * is not installed.
 */
@Pseudo
@Mixin(targets = "me.chrr.scribble.screen.ScribbleBookEditScreen", remap = false)
public abstract class ScribbleBookEditScreenMixin extends ScribbleBookScreen<StyledText> {

    @Shadow
    private RichEditBox lastFocusedEditBox;

    @Unique private final List<BookImageEditor> imaginebook$editors = new ArrayList<>();
    @Unique private int imaginebook$slot;
    @Unique private int imaginebook$shownPage = -1;

    @Unique private EditBox imaginebook$urlField;
    @Unique private EditBox imaginebook$xPosField;
    @Unique private EditBox imaginebook$widthField;
    @Unique private EditBox imaginebook$yPosField;
    @Unique private EditBox imaginebook$heightField;
    @Unique private EditBox imaginebook$spinField;

    @Unique private Button imaginebook$xPosButton;
    @Unique private Button imaginebook$yPosButton;
    @Unique private Button imaginebook$widthButton;
    @Unique private Button imaginebook$heightButton;
    @Unique private Button imaginebook$spinButton;

    @Unique private Button imaginebook$removeButton;
    @Unique private Button imaginebook$addButton;
    @Unique private Button imaginebook$hideButton;
    @Unique private Button imaginebook$compatButton;

    /** Scribble's insert and delete buttons, two for every open page; it keeps no list of the delete ones. */
    @Unique private final List<ScribbleControls.PageButton> imaginebook$pageButtons = new ArrayList<>();

    @Unique private boolean imaginebook$updatingFields;
    @Unique private boolean imaginebook$linkFocused;
    @Unique private int imaginebook$widgetsBefore;

    // The picture whose link was just entered: fitted into the page once it has loaded (ImageFit).
    @Unique private int imaginebook$fitImage = -1;
    @Unique private int imaginebook$fitPage = -1;

    protected ScribbleBookEditScreenMixin(Component title) {
        super(title);
    }

    /** The text box of a visible page; null for the right-hand slot past the last page of the book. */
    @Unique
    private RichEditBox imaginebook$box(int slot) {
        if (slot < 0 || slot >= textAreas.size()) return null;
        return textAreas.get(slot) instanceof RichEditBox box && box.visible ? box : null;
    }

    @Unique
    private BookImageEditor imaginebook$editor(int slot) {
        while (imaginebook$editors.size() <= slot) {
            int index = imaginebook$editors.size();
            imaginebook$editors.add(new BookImageEditor(
                    ScribblePages.page(() -> imaginebook$pageText(index), text -> imaginebook$setPageText(index, text)),
                    image -> imaginebook$write(image),
                    image -> image.getImage().getSize().getWidth(),
                    image -> image.getImage().getSize().getHeight()));
        }
        return imaginebook$editors.get(slot);
    }

    /** The editor of the page the controls work on. */
    @Unique
    private BookImageEditor imaginebook$editor() {
        return imaginebook$editor(imaginebook$slot);
    }

    @Unique
    private StyledText imaginebook$pageText(int slot) {
        RichEditBox box = imaginebook$box(slot);
        return box == null ? StyledText.EMPTY : box.getRichTextField().getRichText();
    }

    // RichEditBox.setText tells Scribble's own listener, which stores the page and marks the book changed.
    @Unique
    private void imaginebook$setPageText(int slot, StyledText text) {
        RichEditBox box = imaginebook$box(slot);
        if (box != null) box.setText(text);
    }

    @Unique
    private String imaginebook$write(ImageData image) {
        var settings = Config.INSTANCE.data();
        return ImageWriter.write(image, settings.hideLinks, settings.compatLinks, I18n.get("imaginebook.hidden.caption"));
    }

    @Unique
    private static Component imaginebook$hideLabel() {
        return Component.translatable(Config.INSTANCE.data().hideLinks ? "imaginebook.gui.hide.on" : "imaginebook.gui.hide.off");
    }

    @Unique
    private static Component imaginebook$compatLabel() {
        return Component.translatable(Config.INSTANCE.data().compatLinks ? "imaginebook.gui.compat.on" : "imaginebook.gui.compat.off");
    }

    @Unique
    private int imaginebook$centerX(int slot) {
        return ScribblePages.centerX(getBackgroundX(), slot);
    }

    @Unique
    private double imaginebook$bookY(double mouseY) {
        return ScribblePages.bookMouseY(mouseY, getBackgroundY());
    }

    /** A page turn drops selection and drag; with nothing selected the controls follow the typing cursor. */
    @Unique
    private void imaginebook$syncPage() {
        if (imaginebook$shownPage != currentPage) {
            imaginebook$shownPage = currentPage;
            for (BookImageEditor editor : imaginebook$editors) {
                editor.pageChanged();
            }
            imaginebook$dropControlFocus();
        }
        if (imaginebook$slot >= pagesToShow) {
            imaginebook$editor().deselect();
            imaginebook$slot = 0;
        }
        if (imaginebook$editor().selected() == null) {
            int typing = textAreas.indexOf(lastFocusedEditBox);
            if (typing >= 0) imaginebook$slot = typing;
        }
    }

    @Unique
    private void imaginebook$dropControlFocus() {
        if (imaginebook$urlField == null) return;
        var focused = getFocused();
        for (var field : List.of(imaginebook$urlField, imaginebook$xPosField, imaginebook$yPosField,
                imaginebook$widthField, imaginebook$heightField, imaginebook$spinField)) {
            if (field == focused) {
                setFocused(null);
                return;
            }
        }
    }

    // The link is applied when it is finished (Enter, a paste, leaving the field), not on every character.
    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void imaginebook$keyPressed(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (imaginebook$urlField == null || !imaginebook$urlField.isFocused()) return;
        if (event.isConfirmation()) {
            imaginebook$commitLink();
            cir.setReturnValue(true);
        } else if (event.isPaste()) {
            imaginebook$urlField.keyPressed(event);
            imaginebook$commitLink();
            cir.setReturnValue(true);
        }
    }

    @Unique
    private void imaginebook$commitLink() {
        if (imaginebook$urlField == null) return;
        var editor = imaginebook$editor();
        if (editor.setLink(imaginebook$urlField.getValue())) {
            imaginebook$fitImage = editor.selectedIndex();
            imaginebook$fitPage = currentPage + imaginebook$slot;
            imaginebook$updateFields();
        }
    }

    @Unique
    private void imaginebook$fitLoaded() {
        if (imaginebook$fitImage < 0) return;
        int slot = imaginebook$fitPage - currentPage;
        ImageData image = slot >= 0 && slot < pagesToShow ? imaginebook$editor(slot).image(imaginebook$fitImage) : null;
        if (image == null) {
            imaginebook$fitImage = -1;
            return;
        }
        var drawable = image.getImage();
        // A placeholder (downloading, failed, too big, bad link) is not the picture yet: keep waiting.
        if (AsyncImageDownloader.isPlaceholder(drawable)) return;
        int index = imaginebook$fitImage;
        imaginebook$fitImage = -1;
        float fraction = ImageFit.percent(drawable.getSize().getWidth(), drawable.getSize().getHeight()) / 100f;
        imaginebook$editor(slot).mutate(index, data -> {
            data.widthFraction = fraction;
            data.heightFraction = fraction;
            return data;
        });
        if (slot == imaginebook$slot && imaginebook$editor().selectedIndex() == index) imaginebook$updateFields();
    }

    @Inject(method = "initPageButtons", at = @At("HEAD"))
    private void imaginebook$beforePageButtons(int y, CallbackInfo ci) {
        imaginebook$pageButtons.clear();
        imaginebook$widgetsBefore = children().size();
    }

    @Inject(method = "initPageButtons", at = @At("TAIL"))
    private void imaginebook$afterPageButtons(int y, CallbackInfo ci) {
        for (var child : children().subList(imaginebook$widgetsBefore, children().size())) {
            if (child instanceof AbstractWidget widget) imaginebook$pageButtons.add(new ScribbleControls.PageButton(widget));
        }
    }

    // Scribble builds its whole screen in init(), also on resize, so every widget to keep clear of exists here.
    @Inject(method = "init()V", at = @At("TAIL"))
    private void imaginebook$afterInit(CallbackInfo ci) {
        List<ControlPanelLayout.Rect> taken = new ArrayList<>();
        for (var child : children()) {
            if (child instanceof AbstractWidget widget) {
                taken.add(new ControlPanelLayout.Rect(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()));
            }
        }
        var slots = ControlPanelLayout.layout(taken, width, height);
        int row = ControlPanelLayout.ROW;

        // No responder: the link is applied by imaginebook$commitLink() once it is finished.
        imaginebook$urlField = addRenderableWidget(new EditBox(minecraft.font, slots.url().x(), slots.url().y(),
                slots.url().w(), row, Component.translatable("imaginebook.gui.urlhere")));
        imaginebook$urlField.setMaxLength(256);
        imaginebook$urlField.setTooltip(ControlButton.tooltip("imaginebook.gui.url.tooltip"));
        imaginebook$linkFocused = false;

        imaginebook$addButton = addRenderableWidget(new ControlButton(slots.add(),
                Component.translatable("imaginebook.gui.add"), "imaginebook.gui.add.tooltip", (b) -> {
            if (imaginebook$editor().add(new ImageData("", (short) ImageFit.PAGE_X, (short) ImageFit.PAGE_Y, 1, 1))) {
                imaginebook$updateFields();
            }
        }));

        imaginebook$removeButton = addRenderableWidget(new ControlButton(slots.remove(),
                Component.translatable("imaginebook.gui.remove"), "imaginebook.gui.remove.tooltip", (b) -> {
            if (imaginebook$editor().remove()) setFocused(null);
        }));

        imaginebook$xPosButton = imaginebook$scrollButton("⇄", slots.xButton(), "imaginebook.gui.x.tooltip");
        imaginebook$xPosField = imaginebook$numberField(slots.xField(), "imaginebook.gui.x.tooltip", value -> imaginebook$editor().setX(value));
        imaginebook$yPosButton = imaginebook$scrollButton("⇅", slots.yButton(), "imaginebook.gui.y.tooltip");
        imaginebook$yPosField = imaginebook$numberField(slots.yField(), "imaginebook.gui.y.tooltip", value -> imaginebook$editor().setY(value));
        imaginebook$widthButton = imaginebook$scrollButton("⇔", slots.widthButton(), "imaginebook.gui.width.tooltip");
        imaginebook$widthField = imaginebook$numberField(slots.widthField(), "imaginebook.gui.width.tooltip", value -> imaginebook$editor().setWidthPercent(value));
        imaginebook$heightButton = imaginebook$scrollButton("⇕", slots.heightButton(), "imaginebook.gui.height.tooltip");
        imaginebook$heightField = imaginebook$numberField(slots.heightField(), "imaginebook.gui.height.tooltip", value -> imaginebook$editor().setHeightPercent(value));
        imaginebook$spinButton = imaginebook$scrollButton("↻", slots.spinButton(), "imaginebook.gui.rotation.tooltip");
        imaginebook$spinField = imaginebook$numberField(slots.spinField(), "imaginebook.gui.rotation.tooltip", value -> imaginebook$editor().setRotation(value));

        // Global switch, saved in imaginebook.json; pressing it rewrites the selected picture at once.
        imaginebook$hideButton = addRenderableWidget(new ControlButton(slots.hide(), imaginebook$hideLabel(),
                "imaginebook.gui.hide.tooltip", (b) -> {
            Config.INSTANCE.mutateData(d -> {
                d.hideLinks = !d.hideLinks;
                return d;
            });
            b.setMessage(imaginebook$hideLabel());
            imaginebook$editor().mutateSelected(d -> d);
        }));
        imaginebook$hideButton.active = !Config.INSTANCE.data().compatLinks;

        // Global switch too; while it is on every picture is written as a plain tag, so Hide link is greyed.
        imaginebook$compatButton = addRenderableWidget(new ControlButton(slots.compat(), imaginebook$compatLabel(),
                "imaginebook.gui.compat.tooltip", (b) -> {
            Config.INSTANCE.mutateData(d -> {
                d.compatLinks = !d.compatLinks;
                return d;
            });
            b.setMessage(imaginebook$compatLabel());
            imaginebook$hideButton.active = !Config.INSTANCE.data().compatLinks;
            imaginebook$editor().mutateSelected(d -> d);
            imaginebook$updateFields();
        }));

        imaginebook$showControls(false);
        imaginebook$updateFields();
    }

    @Unique
    private Button imaginebook$scrollButton(String label, ControlPanelLayout.Slot slot, String tooltipKey) {
        return addRenderableWidget(ControlButton.scrollTarget(label, slot, tooltipKey));
    }

    @Unique
    private EditBox imaginebook$numberField(ControlPanelLayout.Slot slot, String tooltipKey, Consumer<Float> setter) {
        EditBox field = addRenderableWidget(new EditBox(minecraft.font, slot.x(), slot.y(), slot.w(),
                ControlPanelLayout.ROW, Component.empty()));
        field.setTooltip(ControlButton.tooltip(tooltipKey));
        field.setResponder(value -> {
            if (imaginebook$updatingFields) return;
            try {
                float number = Float.parseFloat(value);
                if (String.valueOf(Math.round(number)).equals("0")) {
                    setter.accept(0f);
                } else if (!field.getValue().equals(String.valueOf(Math.round(number)))) {
                    field.setValue(String.valueOf(Math.round(number)));
                } else {
                    setter.accept(number);
                }
            } catch (NumberFormatException e) {

            }
        });
        return field;
    }

    @Unique
    private void imaginebook$showControls(boolean editing) {
        imaginebook$removeButton.visible = editing;
        for (var field : List.of(imaginebook$urlField, imaginebook$xPosField, imaginebook$yPosField,
                imaginebook$widthField, imaginebook$heightField, imaginebook$spinField)) {
            field.setVisible(editing);
        }
        for (var button : List.of(imaginebook$xPosButton, imaginebook$yPosButton, imaginebook$widthButton,
                imaginebook$heightButton, imaginebook$spinButton, imaginebook$hideButton, imaginebook$compatButton)) {
            button.visible = editing;
        }
    }

    @Unique
    private void imaginebook$updateFields() {
        ImageData image = imaginebook$editor().selected();
        if (image == null || imaginebook$urlField == null)
            return;
        imaginebook$updatingFields = true;
        try {
            imaginebook$urlField.setValue(LinkCodes.decode(image.getUrl()));
            imaginebook$xPosField.setValue(String.valueOf((int) image.x()));
            imaginebook$yPosField.setValue(String.valueOf((int) image.y()));
            imaginebook$widthField.setValue(ImageData.number(image.widthFraction() * 100));
            imaginebook$heightField.setValue(ImageData.number(image.heightFraction() * 100));
            imaginebook$spinField.setValue(ImageData.number(image.rotation));
        } finally {
            imaginebook$updatingFields = false;
        }
    }

    /** A widget other than the page text, which covers the pictures, is under the mouse. */
    @Unique
    private boolean imaginebook$overWidget(double mouseX, double mouseY) {
        for (var child : children()) {
            if (!textAreas.contains(child) && child.isMouseOver(mouseX, mouseY)) return true;
        }
        return false;
    }

    @Unique
    private BookImageEditor.Field imaginebook$controlUnder(double mouseX, double mouseY) {
        if (imaginebook$xPosButton.isMouseOver(mouseX, mouseY) || imaginebook$xPosField.isMouseOver(mouseX, mouseY))
            return BookImageEditor.Field.X;
        if (imaginebook$yPosButton.isMouseOver(mouseX, mouseY) || imaginebook$yPosField.isMouseOver(mouseX, mouseY))
            return BookImageEditor.Field.Y;
        if (imaginebook$widthButton.isMouseOver(mouseX, mouseY) || imaginebook$widthField.isMouseOver(mouseX, mouseY))
            return BookImageEditor.Field.WIDTH;
        if (imaginebook$heightButton.isMouseOver(mouseX, mouseY) || imaginebook$heightField.isMouseOver(mouseX, mouseY))
            return BookImageEditor.Field.HEIGHT;
        if (imaginebook$spinButton.isMouseOver(mouseX, mouseY) || imaginebook$spinField.isMouseOver(mouseX, mouseY))
            return BookImageEditor.Field.ROTATION;
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        imaginebook$syncPage();
        if (imaginebook$urlField != null && imaginebook$urlField.isFocused()
                && !imaginebook$urlField.isMouseOver(click.x(), click.y())) {
            imaginebook$commitLink();
        }
        // Buttons and fields win over a picture lying across them, and only the left button picks one.
        if (click.button() == 0 && !imaginebook$overWidget(click.x(), click.y())) {
            double bookY = imaginebook$bookY(click.y());
            for (int slot = 0; slot < pagesToShow; slot++) {
                if (imaginebook$editor(slot).indexAt(click.x(), bookY, imaginebook$centerX(slot)) == -1) continue;
                if (slot != imaginebook$slot) {
                    imaginebook$editor().deselect();
                    imaginebook$slot = slot;
                }
                imaginebook$editor().selectAt(click.x(), bookY, imaginebook$centerX(slot));
                imaginebook$updateFields();
                return true;
            }
            imaginebook$editor().deselect();
            setFocused(null);
        }
        boolean handled = super.mouseClicked(click, doubled);
        imaginebook$syncPage();
        return handled;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
        if (click.button() != 0)
            return false;
        imaginebook$syncPage();
        var editor = imaginebook$editor();
        if (editor.dragging()) {
            editor.drag(deltaX, deltaY);
            imaginebook$updateFields();
            return true;
        }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        var editor = imaginebook$editor();
        if (editor.dragging()) {
            imaginebook$updateFields();
            editor.endDrag();
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        imaginebook$syncPage();
        var editor = imaginebook$editor();
        boolean shift = minecraft.hasShiftDown();
        boolean alt = minecraft.hasAltDown();
        double step = BookImageEditor.scrollStep(verticalAmount, minecraft.hasControlDown(), shift, alt);
        if (editor.selected() != null && imaginebook$xPosButton != null) {
            var control = imaginebook$controlUnder(mouseX, mouseY);
            if (control != null) {
                editor.nudge(control, step);
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                imaginebook$updateFields();
                return true;
            }
        }
        for (int slot = 0; slot < pagesToShow; slot++) {
            imaginebook$editor(slot).scaleAt(mouseX, imaginebook$bookY(mouseY), imaginebook$centerX(slot), step, shift, alt);
        }
        imaginebook$updateFields();
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, step);
    }

    // Scribble draws its widgets, the page text among them, in super: pictures go under, the message above.
    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        imaginebook$syncPage();
        var editor = imaginebook$editor();
        if (imaginebook$removeButton != null) {
            boolean linkFocused = imaginebook$urlField.isFocused();
            if (imaginebook$linkFocused && !linkFocused) imaginebook$commitLink();
            imaginebook$linkFocused = linkFocused;
        }
        imaginebook$fitLoaded();
        if (imaginebook$removeButton != null) {
            imaginebook$showControls(editor.selected() != null);
        }
        ScribbleControls.move(this, slot -> imaginebook$editor(slot).images(), imaginebook$pageButtons);
        int bookY = getBackgroundY();
        for (int slot = 0; slot < pagesToShow; slot++) {
            int bookX = ScribblePages.originX(getBackgroundX(), slot);
            var page = imaginebook$editor(slot);
            for (ImageData image : page.images().reversed()) {
                image.renderImage(context, bookX, bookY);
            }
            ImageData hovered = page.image(page.indexAt(mouseX, imaginebook$bookY(mouseY), imaginebook$centerX(slot)));
            if (hovered != null) {
                context.fill((int) (bookX + hovered.x()), (int) (bookY + hovered.y()),
                        (int) (bookX + hovered.x() + hovered.renderWidth()),
                        (int) (bookY + hovered.y() + hovered.renderHeight()), 0x0fffffff);
            }
        }
        super.extractRenderState(context, mouseX, mouseY, delta);
        if (editor.errorKey() != null) {
            context.centeredText(font, Component.translatable(editor.errorKey(), editor.errorArgs()),
                    width / 2, height - 64, 0xffff6464);
        }
    }
}
