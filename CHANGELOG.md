# Changelog

ImagineBook Surpassed (named ImagineBook Continued before 1.5.0.1) is a fork of [ImagineBook](https://github.com/JumperOnJava/ImagineBook) by JavaJumper and Riflusso, built on the Minecraft 26.x port by [Bratik17078](https://github.com/Bratik17078/ImagineBook). Newest version first; every heading is the content of `VERSION` at release.

## 1.9.3.0

- The page numbers and the arrows move off a picture in Scribble's book screens too, with one or two pages open, and so do its buttons that insert and delete a page. A page number under the book is white, also while you type into it. The setting "Page number and arrows" covers Scribble as well.

## 1.9.2.0

- New setting "Page number and arrows" (Mod Menu, ImagineBook): "off the picture", as since 1.9.1.0, or "as in the game", for documents drawn with room for them.

## 1.9.1.0

- The page counter ("Page 2 of 3") and the page arrows no longer lie on a picture that fills the page, such as a passport or a certificate: the counter goes under the book and the arrows to its sides. Pages without a picture in those places look as before. Works in the reader and in the editor, next to Stendhal too.

## 1.9.0.0

- New settings screen, opened from Mod Menu (optional; without it the same settings are in `config/imaginebook.json`): proxy, how long to wait for the site, how many attempts and with what pauses, how many pictures download at once, the largest file, and the "Compatible" and "Hide link" switches. A button checks the connection to Imgur with the values on the screen, before they are saved. Changes apply at once, without a restart.
- Proxy support. By default ("Automatic") the mod now uses the proxy set in the system, as browsers do, so it works behind VPN clients that only set a system proxy; if that proxy does not answer or the site turns it away, the picture is fetched directly. You can also switch the proxy off, or give your own HTTP or SOCKS proxy, which is then never bypassed.
- A picture that did not load now says why, right on the page: the site refused the connection, did not answer in time, was not found by DNS, answered 403, 404 or 429, the proxy is off, the picture was deleted from Imgur, the link leads to a page, the file is too large, and so on, with the way it was tried and a countdown to the next attempt. Where the text does not fit, it is shown under the mouse.
- Opening the book again gives a failed picture new attempts. Before, three failures left the page empty until the game was restarted, even when the site was back.
- Attempts come sooner: 3, 6, 12 and 24 seconds after a failure instead of 30 and 60. What cannot change by itself, such as a missing picture, is not asked for again while the page stays open.

## 1.8.0.1

- Test: every page `/ibook pages` writes in compatible mode is read by TheEvilM's 26.3 port (upstream 26.3-port) as the same link, place and size. No code change.

## 1.8.0.0

- New `/imaginebook pages <x> <y> <width%> <height%> <link> [link ...]` (or `/ibook pages`): one picture per link on pages 1, 2, 3 and on, all at the same place, saved as a single edit. Servers may drop a book edit that comes shortly after the previous one, so several `/ibook page` commands in a row could leave a page empty; `pages` sends everything at once and needs no pauses.

## 1.7.0.0

- New chat command that puts a picture on a page without opening the book: hold a book and quill in your main hand and type `/imaginebook page <page> <link> [x y width% height% [rotation]]` (short form `/ibook`). The page becomes the picture, written exactly as the editor writes it, and missing pages before it are added empty. Without a placement the picture fills the text area.
- The command stays on your client and never reaches the server; the book is saved with the same packet the editor sends. Mods that paste chat lines, such as Tupenter, can fill a whole book in one go: `/ibook page 1 <link> 19 1 148 148 && #wait 10t && /ibook page 3 <link> 19 1 148 148`.

## 1.6.0.0

- New "Compatible" switch beside the book, off by default. When it is on, pictures are written with their ordinary web address instead of a link code, so the original ImagineBook and other forks show them too. A picture added with a code, or hidden, is converted as soon as you move, resize or rotate it. "Hide link" has no effect while the switch is on.
- Plain web addresses may be refused by servers that filter links; that is why codes stay the default.
- Links to a clovi.ru post still need this mod: other versions cannot find the picture on the post page. Direct Imgur and clovi file links work everywhere.

## 1.5.0.2

- The mod itself is unchanged from 1.5.0.1.
- The Modrinth page moved to https://modrinth.com/mod/imaginebook-surpassed, and the mod's homepage link points there.

## 1.5.0.1

- The mod is now called ImagineBook Surpassed (it was ImagineBook Continued). The jar is now `imaginebook-surpassed-fabric-…`. When you update, delete the old `imaginebook-continued-fabric` jar from your mods folder: both have the same mod id and cannot load together. Settings, cached pictures and books are unchanged.

## 1.5.0.0

- Works with the Scribble book-formatting mod, optional: pictures now show and can be placed inside Scribble's book editor and reader, as they do in the vanilla book. Scribble is not required, and without it nothing changes.
- Animated GIFs now play in books. Every frame is decoded and the picture animates; a very large or very long GIF is refused like any oversize picture.
- Download limiter and reliability:
  - A cap on how many pictures download at once and how many stay loaded (the least recently used are dropped), with the limits in the config file.
  - Large photos are shrunk before caching, so one huge image no longer eats memory.
  - A picture is no longer downloaded twice; a broken or oversize link is not retried forever; and two links that differ only in their address no longer show the wrong picture.
- Editor fixes:
  - Text in square brackets, like `[1]` or `[120,64,-300]`, is no longer mistaken for a picture and no longer eaten.
  - Adding or moving a picture on a full page no longer cuts the page and leaves a broken tag; it is refused with a message instead.
  - Turning the page no longer keeps the previous page's selection, so Remove deletes the picture you meant.
  - Rotation by scroll steps by 15 and 90 degrees, as intended.
  - Typing a link no longer starts a download on every keystroke; the link is used once you finish entering it.
- The controls beside the book have a styled look, and every control has a tooltip, so scroll-to-nudge is no longer hidden.
- Internal: the editor is now a tested, screen-agnostic model shared by the vanilla and Scribble editors; the mod ships 177 automated tests.

## 1.4.0.0

- Hidden links, off by default: a "Hide link" switch in the controls beside the book. When it is on, Imgur and clovi pictures are written as a short caption ("Picture") followed by an invisible code made of spaces and zero-width characters, so the page text holds no link, no domain and no tag. Players without the mod see only the caption. Pictures from other sites keep the visible link codes.
- Use hidden links only where the server allows pictures in books.
- Hidden pictures need ImagineBook Continued 1.4.0.0 or newer to show. Typing inside the invisible code, right after the caption, breaks that picture; the caption stays as plain text.

## 1.3.2.1

- The mod itself is unchanged from 1.3.2.0.
- Release notes on Modrinth now list every version since the previous upload, so the changes of 1.3.1.0 and 1.3.1.1, which were never uploaded on their own, reach players too.
- Shorter, simpler Modrinth page text.

## 1.3.2.0

- clovi.ru support. A file link (`clovi.ru/f/<id>`) is stored as `clovi:<id>`, a post link (`clovi.ru/post/<number>`) as `clovi:post/<number>`.
- Links to a web page instead of a picture now work when the page names a preview picture (`og:image`, else `twitter:image`): the game follows that address once, under the same 8 MB limit and timeouts, and caches the picture under the page's address. This is how clovi posts show.
- Fixed: an Imgur album or gallery link (`imgur.com/a/...`, `imgur.com/gallery/...`) was rewritten into `i.imgur.com/<rest>.png`, an address that does not exist. Only a single-picture page (`imgur.com/<id>`) becomes a direct link now; albums and galleries stay page links and use the page's preview picture.

## 1.3.1.1

- Fixed: text in square brackets on a page, such as `[1]`, broke pictures. A picture after it on the same line did not show, and moving or editing a picture could rewrite that text instead of the picture's tag. Only real image tags count now, and a tag never runs across lines.
- A new picture starts on the page's text area and, once it has loaded, shrinks to fit it. 100 % is the picture's own pixel size, so a photo used to cover the whole book. Pictures already in books keep their size.
- Fixed: the log called the download size limit 1 MB; it is 8 MB.

## 1.3.1.0

- Books no longer contain web addresses, so servers that filter links accept them. A pasted Imgur link is stored as `imgur:<id>`, any other link as `u:` and its address in base64url; the game still downloads from the real address. The link field keeps showing the real link.
- Books with plain `https://` links keep working.
- ImagineBook versions before 1.3.1.0 (the original mod and other 26.x ports included) cannot read the new codes and show the error picture for them.
- Fixed: a link over 255 characters showed the raw key `imaginebook.error.too_long` instead of the message.

## 1.3.0.3

- Image tags no longer cover the picture: a signed book hides them, and the book and quill fades them to a faint trace you can still find with the cursor.
- The image controls no longer cover Stendhal's formatting toolbar. They moved from the bottom edge to a panel beside the book, in the first spot free of other buttons; only a window too narrow for that keeps the old bottom rows.

## 1.3.0.2

First version published on Modrinth. The mod is the same as 1.3.0.0, which fixed, compared with the 26.x port of ImagineBook 1.2.9:

- the crash when opening a book and quill with Stendhal installed;
- image downloads that never timed out and blocked every later image;
- broken image links that were downloaded again on every frame.

Release tooling: fixed the CI Mixin check, which found the smoke mod's `fabric.mod.json` twice and stopped 1.3.0.1 before it was published.

## 1.3.0.1

- The mod itself is unchanged from 1.3.0.0.
- Releases are now published to Modrinth automatically from a version tag, each with its sources jar.

## 1.3.0.0

First release of the fork, for Minecraft 26.3 on Fabric.

- Fixed: opening a book and quill crashed the game when Stendhal was installed (`Cannot assign field "visible" because "this.removeButton" is null`). Stendhal cancels `BookEditScreen.init()` at its head, so the editor widgets added at the tail of that method were never created. They are now added after `Screen` has called `init()`, whoever built the screen, and every use of them tolerates their absence.
- Fixed: a page button missing from a screen built by another mod no longer crashes a mouse click.
- Fixed: image downloads had no timeout, so one hanging host blocked every later image. Connections now time out after 10 s (connect) and 15 s (read) and send a User-Agent.
- Fixed: a failed image was downloaded again on every frame the page stayed open. Retries now wait 30 s, then 60 s, and stop after 3 failures until the game restarts.
- Fixed the English wording of the "URL is longer than 255 characters" error.
- New mod icon.
- Removed the 1.20 to 1.21 Stonecutter build and the NeoForge and 26.2 targets from this fork; it ships the Fabric 26.3 build only. They remain in the git history.
- Removed unused textures (`_error.png`, `_error - Copy.png`, `png_error.png`, `transparent.png`).

## 1.2.9 (upstream and the 26.x port)

- Ported to Minecraft 26.2 and 26.3 (Bratik17078).
- Pasting into the book text area replaces the selection and flows overflow onto new pages within the vanilla page and book limits (Bratik17078).
- Fixed crash related to a function not available on Java 17 (upstream).
