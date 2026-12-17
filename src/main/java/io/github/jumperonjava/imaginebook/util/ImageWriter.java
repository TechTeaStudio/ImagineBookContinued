package io.github.jumperonjava.imaginebook.util;

import io.github.jumperonjava.imaginebook.image.ImageData;

import java.util.regex.Pattern;

/**
 * What the book editor writes into the page for a picture. Normally that is the tag with a link code,
 * or the hidden form (HiddenImages). With {@code compat} on it is always a tag with the plain web
 * address, the only form the original ImagineBook and other forks read; a coded or hidden picture is
 * converted the moment the editor rewrites it. A {@code clovi:post/} code becomes its page address,
 * which those mods cannot follow to the picture.
 */
public final class ImageWriter {
    /** Characters that would end the tag early or stop it from being found again. */
    private static final Pattern BREAKS_TAG = Pattern.compile("[\\[\\]\\s]");

    private ImageWriter() {}

    public static String write(ImageData image, boolean hide, boolean compat, String defaultCaption) {
        if (!compat || image.bookString().isEmpty()) return HiddenImages.write(image, hide, defaultCaption);
        String address = LinkCodes.decode(image.getUrl());
        if (BREAKS_TAG.matcher(address).find()) return image.bookString();
        ImageData plain = new ImageData(image);
        plain.setUrl(address);
        return plain.bookString();
    }
}
