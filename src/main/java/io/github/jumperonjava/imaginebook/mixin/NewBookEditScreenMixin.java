package io.github.jumperonjava.imaginebook.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jumperonjava.imaginebook.Config;
import io.github.jumperonjava.imaginebook.compat.BookEditScreenHooks;
import io.github.jumperonjava.imaginebook.editor.BookImageEditor;
import io.github.jumperonjava.imaginebook.image.ImageData;
import io.github.jumperonjava.imaginebook.resolvers.AsyncImageDownloader;
import io.github.jumperonjava.imaginebook.ui.ControlButton;
import io.github.jumperonjava.imaginebook.ui.PageControlsMover;
import io.github.jumperonjava.imaginebook.util.BookPaste;
import io.github.jumperonjava.imaginebook.util.ControlPanelLayout;
import io.github.jumperonjava.imaginebook.util.ImageFit;
import io.github.jumperonjava.imaginebook.util.ImageWriter;
import io.github.jumperonjava.imaginebook.util.LinkCodes;
import io.github.jumperonjava.imaginebook.util.PageControls;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.component.WritableBookContent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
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
 * The vanilla book editor as a thin adapter over {@link BookImageEditor}: this class owns the widgets,
 * the drawing and the mouse and key events; which pictures a page has, which one is selected and every
 * change to them is decided there.
 */
@Mixin(BookEditScreen.class)
public abstract class NewBookEditScreenMixin extends Screen implements BookEditScreenHooks {

    @Shadow
    private int currentPage;

    @Shadow
    @Final
    private List<String> pages;

    @Shadow
    private MultiLineEditBox page;

    @Shadow
    private Component numberOfPages;

    // Stendhal builds the screen itself and assigns these too; null until then.
    @Shadow
    private PageButton forwardButton;

    @Shadow
    private PageButton backButton;

    @Shadow
    private void updatePageContent() { throw new AssertionError(); }

    @Shadow
    private void updateButtonVisibility() { throw new AssertionError(); }

    @Unique private BookImageEditor imaginebook$editor;
    @Unique private int imaginebook$shownPage = -1;
    @Unique private PageControls.Placement imaginebook$controls;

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

    // Set while the fields are filled from the selected picture: EditBox.setValue always calls the
    // responder, which rounded 37.5 % to 38 % and rewrote the page on a mere selection.
    @Unique private boolean imaginebook$updatingFields;
    @Unique private boolean imaginebook$linkFocused;

    // The picture whose link was just entered: fitted into the page once it has loaded (ImageFit).
    @Unique private int imaginebook$fitImage = -1;
    @Unique private int imaginebook$fitPage = -1;

    protected NewBookEditScreenMixin(Component title) {
        super(title);
    }

    @Unique
    private BookImageEditor imaginebook$editor() {
        if (imaginebook$editor == null) {
            imaginebook$editor = new BookImageEditor(
                    BookImageEditor.Page.of(() -> imaginebook$pageText(), text -> imaginebook$setPageText(text),
                            WritableBookContent.PAGE_EDIT_LENGTH),
                    image -> imaginebook$write(image),
                    image -> image.getImage().getSize().getWidth(),
                    image -> image.getImage().getSize().getHeight());
        }
        return imaginebook$editor;
    }

    @Unique
    private String imaginebook$pageText() {
        if (currentPage < 0 || currentPage >= pages.size()) {
            return "";
        }
        return pages.get(currentPage);
    }

    @Unique
    private void imaginebook$setPageText(String content) {
        pages.set(currentPage, content);
        this.page.setValue(content, true);
    }

    /** How a picture goes into the page: the hidden form when the toggle is on and the source fits. */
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

    /** A page turn, whoever made it (vanilla buttons, keys, Stendhal, a paste), drops selection and drag. */
    @Unique
    private void imaginebook$syncPage() {
        if (imaginebook$shownPage == currentPage) return;
        imaginebook$shownPage = currentPage;
        imaginebook$editor().pageChanged();
        imaginebook$dropControlFocus();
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

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void imaginebook$keyPressed(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        // The link is applied when it is finished (Enter, a paste, leaving the field), not on every
        // character: each character used to reset the size and start a download.
        if (imaginebook$urlField != null && imaginebook$urlField.isFocused()) {
            if (event.isConfirmation()) {
                imaginebook$commitLink();
                cir.setReturnValue(true);
            } else if (event.isPaste()) {
                imaginebook$urlField.keyPressed(event);
                imaginebook$commitLink();
                cir.setReturnValue(true);
            }
            return;
        }
        if (!event.isPaste() || !page.isFocused()) return;
        String clipboard = minecraft.keyboardHandler.getClipboard();
        if (clipboard.isEmpty()) return;
        clipboard = StringUtil.filterText(clipboard.replace("\r\n", "\n").replace('\r', '\n'), true);
        var textField = ((MultiLineEditBoxAccessor) page).imaginebook$textField();
        var access = (MultilineTextFieldAccessor) textField;
        int selectionStart = Math.min(textField.cursor(), access.imaginebook$selectionAnchor());
        int selectionEnd = Math.max(textField.cursor(), access.imaginebook$selectionAnchor());
        var planned = BookPaste.plan(page.getValue(), selectionStart, selectionEnd,
                clipboard, WritableBookContent.MAX_PAGES - pages.size() + 1,
                WritableBookContent.PAGE_EDIT_LENGTH, text ->
                        font.getSplitter().splitLines(text, access.imaginebook$width(), Style.EMPTY).size()
                                + (StringUtil.endsWithNewLine(text) ? 1 : 0) <= 14);
        cir.setReturnValue(true);
        if (planned.isEmpty()) {
            imaginebook$editor().fail("imaginebook.error.paste_too_large", WritableBookContent.MAX_PAGES);
            return;
        }
        var result = planned.get();
        pages.remove(currentPage);
        pages.addAll(currentPage, result.pages());
        currentPage += result.cursorPage();
        imaginebook$shownPage = currentPage;
        imaginebook$editor().pageChanged();
        updatePageContent();
        updateButtonVisibility();
        textField.setSelecting(false);
        textField.seekCursor(Whence.ABSOLUTE, result.cursorOffset());
        imaginebook$editor().clearError();
    }

    @Unique
    private void imaginebook$commitLink() {
        if (imaginebook$urlField == null) return;
        var editor = imaginebook$editor();
        if (editor.setLink(imaginebook$urlField.getValue())) {
            imaginebook$fitImage = editor.selectedIndex();
            imaginebook$fitPage = currentPage;
            imaginebook$updateFields();
        }
    }

    @Unique
    private void imaginebook$fitLoaded() {
        if (imaginebook$fitImage < 0) return;
        var editor = imaginebook$editor();
        ImageData image = imaginebook$fitPage == currentPage ? editor.image(imaginebook$fitImage) : null;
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
        editor.mutate(index, data -> {
            data.widthFraction = fraction;
            data.heightFraction = fraction;
            return data;
        });
        if (editor.selectedIndex() == index) imaginebook$updateFields();
    }

    /** Runs after whoever built the screen (vanilla or Stendhal); see {@link BookEditScreenHooks}. */
    @Override
    public void imaginebook$afterInit() {
        var editor = imaginebook$editor();
        // Where the controls go, and why they left the bottom edge: ControlPanelLayout.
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
            // Starts at the page's text area instead of the book's top-left edge; fitted once its picture loads.
            if (editor.add(new ImageData("", (short) ImageFit.PAGE_X, (short) ImageFit.PAGE_Y, 1, 1))) {
                imaginebook$updateFields();
            }
        }));

        imaginebook$removeButton = addRenderableWidget(new ControlButton(slots.remove(),
                Component.translatable("imaginebook.gui.remove"), "imaginebook.gui.remove.tooltip", (b) -> {
            if (editor.remove()) setFocused(null);
        }));

        imaginebook$xPosButton = imaginebook$scrollButton("⇄", slots.xButton(), "imaginebook.gui.x.tooltip");
        imaginebook$xPosField = imaginebook$numberField(slots.xField(), "imaginebook.gui.x.tooltip", editor::setX);
        imaginebook$yPosButton = imaginebook$scrollButton("⇅", slots.yButton(), "imaginebook.gui.y.tooltip");
        imaginebook$yPosField = imaginebook$numberField(slots.yField(), "imaginebook.gui.y.tooltip", editor::setY);
        imaginebook$widthButton = imaginebook$scrollButton("⇔", slots.widthButton(), "imaginebook.gui.width.tooltip");
        imaginebook$widthField = imaginebook$numberField(slots.widthField(), "imaginebook.gui.width.tooltip", editor::setWidthPercent);
        imaginebook$heightButton = imaginebook$scrollButton("⇕", slots.heightButton(), "imaginebook.gui.height.tooltip");
        imaginebook$heightField = imaginebook$numberField(slots.heightField(), "imaginebook.gui.height.tooltip", editor::setHeightPercent);
        imaginebook$spinButton = imaginebook$scrollButton("↻", slots.spinButton(), "imaginebook.gui.rotation.tooltip");
        imaginebook$spinField = imaginebook$numberField(slots.spinField(), "imaginebook.gui.rotation.tooltip", editor::setRotation);

        // Global switch, saved in imaginebook.json; pressing it rewrites the selected picture at once.
        imaginebook$hideButton = addRenderableWidget(new ControlButton(slots.hide(), imaginebook$hideLabel(),
                "imaginebook.gui.hide.tooltip", (b) -> {
            Config.INSTANCE.mutateData(d -> {
                d.hideLinks = !d.hideLinks;
                return d;
            });
            b.setMessage(imaginebook$hideLabel());
            editor.mutateSelected(d -> d);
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
            editor.mutateSelected(d -> d);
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
            if (child != page && child.isMouseOver(mouseX, mouseY)) return true;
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
            if (imaginebook$editor().selectAt(click.x(), click.y(), width / 2)) {
                imaginebook$updateFields();
                return true;
            }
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
        editor.scaleAt(mouseX, mouseY, width / 2, step, shift, alt);
        imaginebook$updateFields();
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, step);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void imaginebook$render(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        imaginebook$syncPage();
        var editor = imaginebook$editor();
        // The widgets exist only after imaginebook$afterInit(); never assume they do (Stendhal crash).
        if (imaginebook$removeButton != null) {
            boolean linkFocused = imaginebook$urlField.isFocused();
            if (imaginebook$linkFocused && !linkFocused) imaginebook$commitLink();
            imaginebook$linkFocused = linkFocused;
        }
        imaginebook$fitLoaded();
        if (imaginebook$removeButton != null) {
            imaginebook$showControls(editor.selected() != null);
        }
        int bookX = (width - 192) / 2;
        List<ImageData> images = editor.images();
        imaginebook$controls = PageControlsMover.move(this, images, numberOfPages, backButton, forwardButton, page);
        for (ImageData image : images.reversed()) {
            image.renderImage(context, bookX, 2);
        }
        ImageData hovered = editor.image(editor.indexAt(mouseX, mouseY, width / 2));
        if (hovered != null) {
            context.fill((int) (bookX + hovered.x()), (int) (2 + hovered.y()),
                    (int) (bookX + hovered.x() + hovered.renderWidth()),
                    (int) (2 + hovered.y() + hovered.renderHeight()), 0x0fffffff);
        }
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

    // At the tail, so the message is drawn above the widgets instead of under them.
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void imaginebook$renderError(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        var editor = imaginebook$editor();
        if (editor.errorKey() != null) {
            context.centeredText(font, Component.translatable(editor.errorKey(), editor.errorArgs()),
                    width / 2, height - 64, 0xffff6464);
        }
    }
}
