package io.github.jumperonjava.imaginebook.image;

import io.github.jumperonjava.imaginebook.resolvers.DownloadManager.Status;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * Stands in a page for a picture that did not load and says why ({@link StatusText}). It takes the
 * picture's place and size but writes at the normal text size; where the text does not fit, the old error
 * picture is drawn and the text appears under the mouse.
 */
public final class StatusDrawable implements BookDrawable {
    private static final int PADDING = 6;
    private static final int FILL = 0xE8201814;
    private static final int BORDER = 0xFFB5533F;
    private static final int TITLE = 0xFFFF9C82;
    private static final int TEXT = 0xFFEADCBE;
    private static final int HINT = 0xFFB3A588;

    private final Status status;
    private final BookDrawable small;

    public StatusDrawable(Status status, BookDrawable small) {
        this.status = status;
        this.small = small;
    }

    @Override
    public Image.ImageSize getSize() {
        return small.getSize();
    }

    @Override
    public void render(GuiGraphicsExtractor context) {
        small.render(context);
    }

    private record Row(FormattedCharSequence text, int color) {
    }

    private static List<Row> rows(Font font, List<StatusText.Line> lines, int width) {
        List<Row> rows = new ArrayList<>();
        for (StatusText.Line line : lines) {
            int color = switch (line.role()) {
                case TITLE -> TITLE;
                case REASON -> TEXT;
                case HINT -> HINT;
            };
            for (FormattedCharSequence part : font.split(component(line), width)) rows.add(new Row(part, color));
        }
        return rows;
    }

    private static Component component(StatusText.Line line) {
        return Component.translatable(line.key(), line.args());
    }

    /** Draws into the rectangle the picture would take; false when it is too small for the text. */
    public boolean renderBox(GuiGraphicsExtractor context, float x, float y, float width, float height) {
        Font font = Minecraft.getInstance().font;
        int left = Math.round(Math.min(x, x + width)), top = Math.round(Math.min(y, y + height));
        int w = Math.round(Math.abs(width)), h = Math.round(Math.abs(height));
        List<StatusText.Line> lines = StatusText.lines(status);
        int inner = Math.max(1, w - 2 * PADDING), step = font.lineHeight + 1, most = (h - 2 * PADDING) / step;
        List<Row> rows = rows(font, lines, inner);
        // The last line, where to look for the settings, is the one to give up first.
        if (rows.size() > most) rows = rows(font, lines.subList(0, lines.size() - 1), inner);
        if (w < 90 || rows.size() > most) {
            tooltip(context, lines, left, top, w, h);
            return false;
        }
        context.fill(left, top, left + w, top + h, FILL);
        context.outline(left, top, w, h, BORDER);
        int line = top + (h - rows.size() * step) / 2;
        for (Row row : rows) {
            context.text(font, row.text(), left + (w - font.width(row.text())) / 2, line, row.color(), false);
            line += step;
        }
        return true;
    }

    private static void tooltip(GuiGraphicsExtractor context, List<StatusText.Line> lines, int left, int top, int w, int h) {
        Minecraft minecraft = Minecraft.getInstance();
        int mouseX = (int) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow());
        int mouseY = (int) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow());
        if (mouseX < left || mouseY < top || mouseX >= left + w || mouseY >= top + h) return;
        context.setComponentTooltipForNextFrame(minecraft.font, lines.stream().map(StatusDrawable::component).toList(), mouseX, mouseY);
    }
}
