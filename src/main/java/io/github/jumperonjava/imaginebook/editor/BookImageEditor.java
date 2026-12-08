package io.github.jumperonjava.imaginebook.editor;

import io.github.jumperonjava.imaginebook.ImageSerializer;
import io.github.jumperonjava.imaginebook.image.ImageData;
import io.github.jumperonjava.imaginebook.util.ImageTags;
import io.github.jumperonjava.imaginebook.util.LinkCodes;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.function.UnaryOperator;

/**
 * The picture editing of one book page, without a screen: which pictures the page text holds, which one
 * is selected or dragged, and every change to them, written back as page text. A screen (the vanilla
 * book editor mixin, or another mod's editor) hands in the page through {@link Page} and draws what this
 * class reports. A change that would push the page past its limit is refused and reported instead of
 * being cut off by the text box, which used to leave half a tag behind.
 */
public final class BookImageEditor {
    public static final String PAGE_FULL = "imaginebook.error.page_full";
    public static final String URL_TOO_LONG = "imaginebook.error.url_too_long";
    public static final int MAX_LINK = 255;

    /** The current page of the book being edited. */
    public interface Page {
        String text();

        void setText(String text);

        int limit();

        static Page of(Supplier<String> text, Consumer<String> setText, int limit) {
            return new Page() {
                @Override
                public String text() {
                    return text.get();
                }

                @Override
                public void setText(String value) {
                    setText.accept(value);
                }

                @Override
                public int limit() {
                    return limit;
                }
            };
        }
    }

    public enum Field { X, Y, WIDTH, HEIGHT, ROTATION }

    private final Page page;
    private final Function<ImageData, String> writer;
    private final ToDoubleFunction<ImageData> nativeWidth;
    private final ToDoubleFunction<ImageData> nativeHeight;

    private String parsedText;
    private List<ImageData> images = List.of();
    private int selected = -1;
    private int dragged = -1;
    private double dragX;
    private double dragY;
    private String errorKey;
    private Object[] errorArgs = new Object[0];

    /**
     * @param writer       how a picture is written into the page (visible tag or hidden form)
     * @param nativeWidth  the width of a picture at 100 %, in book pixels
     * @param nativeHeight the height of a picture at 100 %, in book pixels
     */
    public BookImageEditor(Page page, Function<ImageData, String> writer,
                           ToDoubleFunction<ImageData> nativeWidth, ToDoubleFunction<ImageData> nativeHeight) {
        this.page = page;
        this.writer = writer;
        this.nativeWidth = nativeWidth;
        this.nativeHeight = nativeHeight;
    }

    /** The pictures of the current page in page order, parsed again only when its text has changed. */
    public List<ImageData> images() {
        String text = page.text();
        if (!text.equals(parsedText)) {
            if (parsedText != null) clearError();
            parsedText = text;
            images = List.copyOf(ImageSerializer.parseSafeModeImages(text));
            selected = Math.min(selected, images.size() - 1);
            dragged = Math.min(dragged, images.size() - 1);
        }
        return images;
    }

    public ImageData image(int index) {
        List<ImageData> current = images();
        return index < 0 || index >= current.size() ? null : current.get(index);
    }

    public int selectedIndex() {
        images();
        return selected;
    }

    public ImageData selected() {
        return image(selected);
    }

    public void select(int index) {
        selected = image(index) == null ? -1 : index;
    }

    public void deselect() {
        selected = -1;
        endDrag();
    }

    /** The first picture under the mouse, -1 when there is none; {@code centerX} is the middle of the screen. */
    public int indexAt(double mouseX, double mouseY, int centerX) {
        List<ImageData> current = images();
        for (int i = 0; i < current.size(); i++) {
            ImageData image = current.get(i);
            if (ImageData.isMouseOverImage(image, renderWidth(image), renderHeight(image), mouseX, mouseY, centerX)) {
                return i;
            }
        }
        return -1;
    }

    /** Selects the picture under the mouse and starts dragging it; a click on empty space deselects. */
    public boolean selectAt(double mouseX, double mouseY, int centerX) {
        int hit = indexAt(mouseX, mouseY, centerX);
        if (hit == -1) {
            deselect();
            return false;
        }
        selected = hit;
        startDrag(hit);
        return true;
    }

    public void startDrag(int index) {
        dragged = image(index) == null ? -1 : index;
        dragX = 0;
        dragY = 0;
    }

    public boolean dragging() {
        images();
        return dragged != -1;
    }

    public void drag(double deltaX, double deltaY) {
        if (!dragging()) return;
        dragX += deltaX;
        dragY += deltaY;
        int moveX = (int) dragX;
        int moveY = (int) dragY;
        dragX -= moveX;
        dragY -= moveY;
        if (moveX == 0 && moveY == 0) return;
        mutate(dragged, image -> {
            image.x += moveX;
            image.y += moveY;
            return image;
        });
    }

    public void endDrag() {
        dragged = -1;
        dragX = 0;
        dragY = 0;
    }

    /** The book shows another page now: nothing on it is selected or dragged. */
    public void pageChanged() {
        deselect();
    }

    public boolean add(ImageData image) {
        if (!write(page.text() + writer.apply(image))) return false;
        selected = images().size() - 1;
        return true;
    }

    public boolean remove() {
        if (selected() == null) return false;
        if (!write(ImageTags.replace(page.text(), selected, ""))) return false;
        deselect();
        return true;
    }

    public boolean mutate(int index, UnaryOperator<ImageData> change) {
        ImageData current = image(index);
        if (current == null) return false;
        ImageData changed = change.apply(new ImageData(current));
        // Only image tags count, exactly as in the picture list; counting every [..] rewrote "[1]" instead (1.3.1.0).
        return write(ImageTags.replace(page.text(), index, writer.apply(changed)));
    }

    public boolean mutateSelected(UnaryOperator<ImageData> change) {
        return mutate(selectedIndex(), change);
    }

    /**
     * A link the player has finished entering. Nothing happens when it is the picture's link already;
     * a new link puts the picture back to full size, to be fitted once it has loaded.
     */
    public boolean setLink(String link) {
        ImageData current = selected();
        if (current == null) return false;
        if (link.equals(LinkCodes.decode(current.getUrl()))) return false;
        if (link.length() > MAX_LINK) {
            fail(URL_TOO_LONG);
            return false;
        }
        ImageData linked = new ImageData(current);
        linked.setUrl(LinkCodes.encode(LinkCodes.directImgurLink(link)));
        if (linked.getUrl().equals(current.getUrl())) return false;
        linked.widthFraction = 1;
        linked.heightFraction = 1;
        return mutate(selected, image -> linked);
    }

    public boolean setX(float x) {
        return mutateSelected(image -> {
            image.x = x;
            return image;
        });
    }

    public boolean setY(float y) {
        return mutateSelected(image -> {
            image.y = y;
            return image;
        });
    }

    public boolean setWidthPercent(float percent) {
        return mutateSelected(image -> {
            image.widthFraction = (float) Math.round(percent) / 100;
            return image;
        });
    }

    public boolean setHeightPercent(float percent) {
        return mutateSelected(image -> {
            image.heightFraction = (float) Math.round(percent) / 100;
            return image;
        });
    }

    public boolean setRotation(float degrees) {
        return mutateSelected(image -> {
            image.rotation = 0;
            image.rotate(degrees);
            return image;
        });
    }

    /** One wheel notch, five times larger for each of Ctrl, Shift and Alt held. */
    public static double scrollStep(double wheel, boolean control, boolean shift, boolean alt) {
        double step = Math.signum(wheel);
        if (control) step *= 5;
        if (shift) step *= 5;
        if (alt) step *= 5;
        return step;
    }

    /** Rotation turns by 15 degrees with two modifiers and by 90 with three, instead of 25 and 125. */
    public static double rotationStep(double step) {
        double size = Math.abs(step);
        if (size == 25) return Math.signum(step) * 15;
        if (size == 125) return Math.signum(step) * 90;
        return step;
    }

    /** The wheel over one of the selected picture's controls. */
    public boolean nudge(Field field, double step) {
        return mutateSelected(image -> {
            switch (field) {
                case X -> image.x += (float) step;
                case Y -> image.y += (float) step;
                case WIDTH -> {
                    double size = nativeWidth.applyAsDouble(image);
                    if (size > 0) image.widthFraction += (float) (step / size);
                }
                case HEIGHT -> {
                    double size = nativeHeight.applyAsDouble(image);
                    if (size > 0) image.heightFraction += (float) (step / size);
                }
                case ROTATION -> image.rotate((float) rotationStep(step));
            }
            return image;
        });
    }

    /**
     * The wheel over a picture (or while one is dragged) scales it; Shift scales the width only, Alt the
     * height only. A picture too small for a percentage step to show grows by one pixel instead.
     */
    public boolean scaleAt(double mouseX, double mouseY, int centerX, double step, boolean shift, boolean alt) {
        int target = dragging() ? dragged : indexAt(mouseX, mouseY, centerX);
        return mutate(target, image -> {
            double local = shift || alt ? step / 5 : step;
            double factor = Math.pow(1.00 + Math.abs(local * 0.01), Math.signum(local));
            double min = Math.min(renderWidth(image), renderHeight(image));
            if (min > 0 && Math.abs(min - min * factor) < 1) {
                factor = (min + local) / min;
            }
            if (!alt) image.widthFraction *= factor;
            if (!shift) image.heightFraction *= factor;
            return image;
        });
    }

    /** A message for the player, as a translation key with its arguments; null when there is none. */
    public String errorKey() {
        return errorKey;
    }

    public Object[] errorArgs() {
        return errorArgs;
    }

    public void fail(String key, Object... args) {
        images();
        errorKey = key;
        errorArgs = args;
    }

    public void clearError() {
        errorKey = null;
        errorArgs = new Object[0];
    }

    private double renderWidth(ImageData image) {
        return image.widthFraction * nativeWidth.applyAsDouble(image);
    }

    private double renderHeight(ImageData image) {
        return image.heightFraction * nativeHeight.applyAsDouble(image);
    }

    private boolean write(String next) {
        String now = page.text();
        if (next.length() > page.limit() && next.length() > now.length()) {
            fail(PAGE_FULL);
            return false;
        }
        page.setText(next);
        images();
        clearError();
        return true;
    }
}
