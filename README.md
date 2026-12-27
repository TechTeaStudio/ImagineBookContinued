# ImagineBook Surpassed

Images and animated GIFs in Minecraft books, for Minecraft 26.3 on Fabric, compatible with [Stendhal](https://modrinth.com/mod/stendhal) and [Scribble](https://modrinth.com/mod/scribble).

ImagineBook Surpassed (formerly ImagineBook Continued) is Tech Tea Studio's maintained fork of [ImagineBook](https://github.com/JumperOnJava/ImagineBook) by JavaJumper and Riflusso, built on the Minecraft 26.x port by [Bratik17078](https://github.com/Bratik17078/ImagineBook). The mod is client-side: you can add images to books on any server, and every player with the mod sees them.

## What it does

- Open a book and quill, press **Add image**, paste a link to a PNG, JPEG, WebP or animated GIF, then move, resize and rotate it with the styled controls beside the book (every control has a tooltip; scroll over one to nudge the value).
- The image lives in the page text as a tag, so a signed book keeps it: `[url,x,y,width%,height%,rotation]`. A signed book hides the tag and the editor fades it; players without the mod see it as plain text.
- The tag never holds a web address (some link filters still refuse it, see hidden links below): an Imgur link is stored as `imgur:<id>`, a clovi.ru link as `clovi:<id>` or `clovi:post/<number>`, any other link as `u:<base64url>`. The game downloads from the real address.
- A link to a page works when the page names a preview picture (`og:image`), as clovi.ru posts and Imgur pages do.
- Hidden links (off by default, a switch beside the book): Imgur and clovi pictures are written as a caption with an invisible code of spaces and zero-width characters, so the page text holds no link at all. Use it only where the server allows pictures in books.
- Compatible mode (off by default, a switch beside the book): pictures are written with their plain web address, so the original ImagineBook and other forks show them; coded and hidden pictures are converted when you move or resize them. Plain addresses may be refused by servers that filter links.
- `res:<namespace>:<path>` shows a texture from the game or a resource pack instead of a web picture.
- Pasting long text into the book fills the next pages within the vanilla page and book limits.
- A chat command fills pages without the editor: hold a book and quill and type `/imaginebook page <page> <link> [x y width% height% [rotation]]` (or `/ibook`). It runs only on your client and saves the book like the editor does, so a mod that pastes chat lines (Tupenter) can fill many pages in one paste. `/imaginebook pages <x> <y> <width%> <height%> <link> [link ...]` puts one picture on each page from the first, all in one edit: use it for several pages, since servers may drop edits that follow each other closely.
- The page counter and the arrows move off a picture that covers them, so a full-page document stays readable, in Scribble's book screens too. A switch in the settings keeps them in their vanilla places instead.
- Works inside **Scribble**'s book editor and reader too (optional, Scribble is not required).
- Downloads are bounded: a limit on how many pictures load at once and how many stay loaded, big photos shrunk before caching, timeouts and backoff, and oversize or broken links refused instead of retried forever.
- A picture that did not load says why on the page itself (connection refused, no answer, 404, proxy off, deleted from Imgur, too large) and counts down to the next attempt; opening the book again starts the attempts anew.
- Settings screen in **Mod Menu** (optional): proxy (the system's by default, none, or your own HTTP or SOCKS), time limits, attempts, download limits and a connection check. Without Mod Menu the same settings are in `config/imaginebook.json`.

## What changed in this fork

See [CHANGELOG.md](CHANGELOG.md). In short: no crash with Stendhal, Scribble support, animated GIFs, link codes and hidden links so servers accept the book, a bounded and reliable downloader, and a tested editor model. One Fabric 26.3 build.

## Build

Requires Java 25.

```bash
./gradlew build
```

The jar and its sources jar land in `build/libs/`. Without Gradle (no 500 MB first download), from the copy of Minecraft 26.3 that MultiMC or the Modrinth App already downloaded:

```bash
python tools/build_local.py --test
```

```bash
python tools/mixin_smoke.py
```

The second command checks, without opening a game window, that every Mixin applies with Stendhal installed; `python tools/mixin_smoke.py --scribble` does the same with Scribble instead, so the optional Scribble mixins are verified too.

## Releases

The release branch is `product`. A push or pull request to it builds the mod and runs the checks. A `v*` tag that names `VERSION` (for example `v1.5.0.0`) is a release: CI publishes the version to [Modrinth](https://modrinth.com/mod/imaginebook-surpassed) with the `CHANGELOG.md` sections of every version since the previous upload and creates a GitHub Release. Every published jar ships with its sources jar.

```bash
git tag v1.5.0.0 product
git push origin v1.5.0.0
```

The Modrinth upload needs a repository secret `MODRINTH_TOKEN`: a Modrinth personal access token with the scopes Create versions, Read projects and Read versions.

## Licence and credits

LGPL-3.0-only, see [LICENSE](LICENSE). Same licence as the original mod.

- JavaJumper: original ImagineBook
- Riflusso: NeoForge port and updates
- Bratik17078: Minecraft 26.2 and 26.3 port, book paste
- [webp-imageio](https://github.com/sejda-pdf/webp-imageio) by Sejda: WebP support
- Tech Tea Studio: this fork
