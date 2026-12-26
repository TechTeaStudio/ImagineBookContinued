# ImagineBook Surpassed

**Pictures and animated GIFs in your books.** Paste a picture link into a book and quill, place it on the page and sign the book. Everyone who has the mod sees the picture. It works on any server, and nothing needs to be installed there.

Formerly **ImagineBook Continued**. Updating? Delete the old `imaginebook-continued-fabric` jar from your mods folder first: both versions share one mod id and cannot load together. Your settings, cached pictures and books stay as they are.

## How to use

1. Open a book and quill and press **Add image**.
2. Paste a link into the field below the buttons: Imgur, clovi.ru, or any direct link to a picture or GIF. The link is applied when you press Enter, paste it or click elsewhere, and the picture is sized to fit the page.
3. Drag the picture with the mouse, or set its position, size and rotation with the controls beside the book. Scroll over a control to nudge its value; hover over it to see what it does.
4. Sign the book to share it.

## Why Surpassed

- **Animated GIFs** play right on the page.
- **Works with Stendhal and Scribble.** Older 26.x builds crashed as soon as you opened a book with Stendhal installed. Pictures also work in Scribble's book editor and reader. Neither mod is required.
- **Books that servers accept.** The book stores a short code instead of a web address, so servers that filter links let it through.
- **Clean pages.** The picture's code is hidden in signed books and faded while you write.
- **Many sources.** Imgur and clovi.ru (posts too), any direct link to a PNG, JPEG, WebP or GIF, web pages that have a preview picture, and textures from the game, such as `res:minecraft:textures/item/diamond.png`.
- **Your text stays yours.** Numbers in brackets, like `[1]` or `[120,64,-300]`, stay text and never turn into a picture. A full page refuses a new picture with a message instead of cutting off your text.
- **Light on your game.** Only a few pictures download at once, big photos are shrunk before they are stored, and once many pictures are loaded, the ones you saw longest ago are unloaded. A slow or broken link never holds up the others.
- **Says what went wrong.** A picture that did not load tells you why, right on the page: the site refused the connection, there is no picture at the link, the proxy is off, the file is too large. It tries again by itself, and opening the book again gives it new attempts.
- **Works behind a proxy.** The mod uses your system's proxy by default, as browsers do, or your own HTTP or SOCKS proxy. The settings screen in Mod Menu has a button that checks the connection.
- **Styled controls.** The buttons beside the book have their own look, and every control has a tooltip.
- **Hidden links (optional, off by default).** A switch beside the book writes Imgur and clovi pictures as a caption with an invisible code, so the page text holds no link at all. Use it only where the server allows pictures in books.
- **Compatible mode (optional, off by default).** A switch beside the book writes pictures with their plain web address, so players with the original ImagineBook or another fork see them too. Servers that filter links may refuse such a book.
- **Long text paste** fills the next pages.

## Good to know

- Minecraft 26.3, Fabric. Needs Fabric API.
- Install it on your game only, not on the server.
- Players without the mod see a short code in square brackets where the picture is, or only the caption of a hidden picture. Other ImagineBook versions show an error icon for pictures added with this mod, unless Compatible mode was on; books made with them open here as usual.
- A picture can be up to 8 MB. A very large or very long GIF is refused and the page says so.
- The settings are in Mod Menu if you have it, and in `config/imaginebook.json` always. Only in the file: `maxCachedImages` (256), `maxImageDimension` (1024 px) and `maxGifFrames` (240).
- Your game downloads each picture from its site, which sees your IP address (or your proxy's) like any web page does. Pictures are kept in the `imaginebook` folder of your game directory; delete it to clear them.

## Licence and credits

LGPL-3.0-only, like the original. Every version has its source code attached as a `-sources.jar` file.

Based on [ImagineBook](https://modrinth.com/mod/imaginebook) by JavaJumper and Riflusso and on the Minecraft 26.x port by Bratik17078. WebP support by webp-imageio (Sejda). Made by Tech Tea Studio.
