package io.github.jumperonjava.imaginebook.ui;

import io.github.jumperonjava.imaginebook.util.ControlPanelLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/**
 * The image controls' own button, shared by the vanilla and the Scribble editor: a dark panel with a
 * one pixel brass border that turns gold under the mouse or with keyboard focus. Drawn in code, so it
 * needs no texture and looks the same whatever resource pack restyles the vanilla buttons.
 */
public class ControlButton extends Button {
    private static final int FILL = 0xE61A1410;
    private static final int FILL_ACTIVE = 0xF0332618;
    private static final int BORDER = 0xFF6B5A3E;
    private static final int BORDER_ACTIVE = 0xFFE2C37A;
    private static final int SHEEN = 0x18FFFFFF;
    private static final int SHEEN_ACTIVE = 0x30FFFFFF;
    private static final int TEXT = 0xD9C9A3;
    private static final int TEXT_ACTIVE = 0xFFF1C9;
    private static final int TEXT_DISABLED = 0x7A6F5C;

    public ControlButton(ControlPanelLayout.Slot slot, Component label, String tooltipKey, OnPress onPress) {
        super(slot.x(), slot.y(), slot.w(), ControlPanelLayout.ROW, label, onPress, DEFAULT_NARRATION);
        setTooltip(tooltip(tooltipKey));
    }

    /** One of the small glyph buttons: pressing it does nothing, the wheel over it changes its value. */
    public static ControlButton scrollTarget(String glyph, ControlPanelLayout.Slot slot, String tooltipKey) {
        return new ControlButton(new ControlPanelLayout.Slot(slot.x(), slot.y(), ControlPanelLayout.ROW),
                Component.literal(glyph), tooltipKey, button -> {
        });
    }

    public static Tooltip tooltip(String key) {
        return Tooltip.create(Component.translatable(key));
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        boolean lit = active && isHoveredOrFocused();
        int x = getX();
        int y = getY();
        context.fill(x, y, x + width, y + height, lit ? FILL_ACTIVE : FILL);
        context.fill(x + 1, y + 1, x + width - 1, y + 2, lit ? SHEEN_ACTIVE : SHEEN);
        context.outline(x, y, width, height, lit ? BORDER_ACTIVE : BORDER);
        int color = !active ? TEXT_DISABLED : lit ? TEXT_ACTIVE : TEXT;
        extractScrollingStringOverContents(context.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE),
                getMessage().copy().withColor(color), 2);
    }
}
