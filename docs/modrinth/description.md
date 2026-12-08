# ImagineBook Surpassed

**Pictures and animated GIFs in your books.** Paste a picture link into a book and quill, place it on the page and sign the book. Everyone with the mod sees it. Works on any server, with nothing to install there. Formerly ImagineBook Continued.

## How to use

1. Open a book and quill and press **Add image**.
2. Paste a link to a picture or an animated GIF: Imgur, clovi.ru or any direct image link. The picture appears on the page, sized to fit.
3. Drag it with the mouse, or set position, size and rotation with the controls beside the book.
4. Sign the book to share it.

## What this version does better

- **Animated GIFs** play right on the page.
- **Works with Stendhal and Scribble.** Older 26.x builds crashed as soon as you opened a book with Stendhal installed. Pictures now also work inside Scribble's book editor and reader. Neither mod is required.
- **No web addresses in the book.** It stores a short code instead of a link, so servers that filter links accept the book.
- **Clean pages.** The picture's code is hidden in signed books and faded while you write.
- **More sources.** Imgur and clovi.ru links (posts too), any direct link to a PNG, JPEG, WebP or GIF, web pages that have a preview picture, and textures from the game, such as `res:minecraft:textures/item/diamond.png`.
- **Styled controls with tooltips.** The buttons beside the book have a clean look, and every control tells you what it does, including scroll-to-nudge.
- **Reliable and bounded.** A limit on how many pictures load at once, big photos shrunk before caching, timeouts and backoff, and a broken or slow link never holds up the rest.
- **Hidden links (optional, off by default).** A switch beside the book writes Imgur and clovi pictures as a caption with an invisible code, so the page text holds no link at all. Use it only where the server allows pictures in books.
- **Long text paste** fills the next pages.

## Good to know

- Minecraft 26.3, Fabric, needs Fabric API.
- Install it on your game only, not on the server.
- Players without the mod see a short code where the picture is, or only the caption for a hidden picture. Older ImagineBook versions show an error icon instead of the picture.
- Your game downloads each picture straight from its site, which sees your IP address like any web page does. Pictures are kept in the `imaginebook` folder of your game directory; delete it to clear them.

## Licence and credits

LGPL-3.0-only, like the original. Every version has its source code attached as a `-sources.jar` file.

Based on [ImagineBook](https://modrinth.com/mod/imaginebook) by JavaJumper and Riflusso and on the Minecraft 26.x port by Bratik17078. WebP support by webp-imageio (Sejda). Maintained by Tech Tea Studio.
