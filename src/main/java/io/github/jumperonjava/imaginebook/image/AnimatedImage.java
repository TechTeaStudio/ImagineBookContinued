package io.github.jumperonjava.imaginebook.image;

import io.github.jumperonjava.imaginebook.resolvers.GifAnimation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.List;

/** An animated picture: one texture per frame, the frame chosen by the clock, looping for ever. */
public class AnimatedImage implements BookDrawable {
    private final List<Identifier> frames;
    private final int[] starts;
    private final int totalMillis;
    private final Image.ImageSize size;

    public AnimatedImage(List<Identifier> frames, int[] delaysMillis, Image.ImageSize size) {
        this.frames = List.copyOf(frames);
        this.starts = new int[delaysMillis.length];
        int total = 0;
        for (int i = 0; i < delaysMillis.length; i++) {
            starts[i] = total;
            total += delaysMillis[i];
        }
        this.totalMillis = total;
        this.size = size;
    }

    public List<Identifier> getIdentifiers() {
        return frames;
    }

    @Override
    public Image.ImageSize getSize() {
        return size;
    }

    @Override
    public void render(GuiGraphicsExtractor context) {
        Image.draw(context, frames.get(GifAnimation.frameAt(starts, totalMillis, System.currentTimeMillis())), size);
    }
}
