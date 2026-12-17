---
type: note
status: active
priority: high
tags: [architecture, mixin, fabric]
aliases: [Package layout, Source layout]
summary: "What each package and class under io.github.jumperonjava.imaginebook does: entry point, the tag pattern, wire format and link codes (clovi included), hidden pictures (caption plus invisible code) and the shared picture order, tag parsing and display, the pure download state machine and its limiter, the thin HTTP adapter, the page-preview step, animated GIFs, the screen-agnostic editor model, the viewer, editor, text box and Scribble Mixins, the styled control button, the hide switch, new-picture fitting, the control panel layout, utilities."
related:
  - "[[Stendhal Compatibility]]"
  - "[[Fade tags in the editor, hide them in the reader]]"
  - "[[Store link codes, not pictures, in book text]]"
  - "[[Hide pictures as a caption with an invisible code]]"
  - "[[Follow a page's preview picture once]]"
  - "[[The downloader is a pure state machine with a limiter]]"
  - "[[The IBGIF1 animated GIF cache format]]"
  - "[[Support Scribble as a soft Pseudo dependency]]"
  - "[[The book editor is a screen agnostic model]]"
  - "[[v1.4.0.0 Hidden links]]"
  - "[[v1.5.0.0 Quality rework, Scribble, animated GIFs]]"
  - "[[Build and Test]]"
  - "[[Single Fabric 26.3 target]]"
  - "[[Plain web links as an opt-in, codes stay the default]]"
  - "[[v1.6.0.0 Compatibility toggle]]"
created: 2026-11-17
updated: 2026-12-17
---

# Module Layout

## Summary

All code lives in one Fabric source set under `src/main/java/io/github/jumperonjava/imaginebook`, the package name kept from upstream. The mod reads image tags from book page text, resolves each tag to a texture (downloaded, cached or from a resource pack) and draws it through Mixins into the book viewer and book editor. Nine Mixins are registered in `src/main/resources/imaginebook.mixins.json`, all client-side, with `defaultRequire: 1` so an injection that does not apply is an error; the two in `mixin/scribble` are `@Pseudo`, so an absent Scribble simply skips them. Since 1.3.0.3 the tag text is hidden in the viewer and faded in the editor, so it no longer covers the picture. Since 1.3.1.0 the link in a tag is stored as a code, so book text holds no web address. Since 1.3.1.1 bracketed text such as `[1]` is never taken for a tag, and a new picture starts on the page's text area, fitted to it. Since 1.3.2.0 clovi.ru links have their own codes, and a link to a web page shows the page's preview picture. Since 1.4.0.0 an Imgur or clovi picture can instead be written hidden, a visible caption followed by an invisible code (`util/HiddenImages`), when the "Hide link" switch is on. Since 1.5.0.0 the download logic is a pure state machine with a limiter (`resolvers/DownloadManager`) behind a thin HTTP adapter, animated GIFs play (`resolvers/GifAnimation`, `image/AnimatedImage`), the editor is a pure screen-agnostic model (`editor/BookImageEditor`) shared by the vanilla and the Scribble editor, and the controls use a code-drawn `ui/ControlButton`. Since 1.6.0.0 a "Compatible" toggle makes the editor write plain web addresses for other ImagineBook versions (`util/ImageWriter`).

## Context

The image format is plain page text, so a book stays valid for players without the mod. A tag is `[link,x,y,width%,height%,rotation]`; `x` and `y` are required, one size number sets both width and height, and the link part chooses a resolver by its prefix up to the first colon. `ImageData.getImage()` splits the link at the first colon and hands the rest to the resolver registered for the prefix in `Imaginebook`; an unknown prefix gives the error image. What counts as a tag is set by one regex, see [[#Tag pattern]]; since 1.4.0.0 what counts as a picture is set by `ImageTags.find`, tags and hidden pictures together, see [[#Hidden pictures]].

### Tag pattern

One regex, `util/ImageTags.PATTERN`, defines a tag everywhere: parsing (`ImageSerializer`), hiding in the reader (`BookScreenMixin`), fading in the editor (`MultiLineEditBoxMixin`) and rewriting a tag (`NewBookEditScreenMixin` through `ImageTags.replace`). Since 1.3.1.1:

`\[[^,\[\]\s]*?(,[+-]?\d+(\.\d+)?){2,5}\]`

A link part with no comma, no bracket and no whitespace, then two to five numbers. So `[note]`, `[a,b]`, `[x,1]` and `[1]` stay plain text, and a tag never runs across lines.

From the original mod through 1.3.1.0 the link part excluded only commas: `\[[^,]*?(,[+-]?\d+(\.\d+)?){2,5}\]`. Bracketed text before a tag then became part of it: `[1] and [note]: [https://...,1,2]` was one tag whose link began at `1]`, so a picture after bracketed text on the same line never showed, and a tag could run across lines. Tags written by any version with a real link still parse, and link codes contain none of the excluded characters. See [[v1.3.1.1 Bracket text and fitted pictures]].

Since 1.4.0.0 none of these callers runs the regex on its own: all of them take `ImageTags.find`, which adds hidden pictures and drops a tag that overlaps one (see [[#Hidden pictures]]).

### Wire format of the link part

The tag and every link form below are read by other players and by other versions; never rename a prefix. See [[Store link codes, not pictures, in book text]].

| Link part | Written by | Resolves to |
|---|---|---|
| `imgur:<id>` | the editor since 1.3.1.0, for an Imgur single-picture link | `https://i.imgur.com/<id>.png` |
| `clovi:<file id>` | the editor since 1.3.2.0, for a clovi.ru file link (`clovi.ru/f/<id>`) | `https://clovi.ru/f/<id>`, the picture itself |
| `clovi:post/<number>` | the editor since 1.3.2.0, for a clovi.ru post link | `https://clovi.ru/post/<number>`, a page; the downloader follows its preview picture |
| `u:<base64url>` | the editor since 1.3.1.0, for any other web link | the decoded `http(s)` address; anything else gives the error image |
| `https://...`, `http://...` | versions before 1.3.1.0, or a tag typed into the page text | the address as written |
| `res:<namespace>:<path>` | a tag typed by the player | a texture from the game or a resource pack |

Codes contain no scheme, no dot and no comma; `clovi:post/` holds the only slash. Versions before 1.3.1.0 have no `imgur` or `u` resolver and show the error image for a code; versions before 1.3.2.0 have no `clovi` resolver. Any form that resolves to a web page instead of a picture (a `clovi:post/` code, a `u:` code such as an Imgur album or gallery link, a plain link) shows the page's preview picture since 1.3.2.0, see `PagePreview` below and [[Follow a page's preview picture once]]. The older hidden binary format (see `ImageSerializer` below) is read by the viewer only; it is not the hidden pictures of 1.4.0.0. Since 1.4.0.0 the `imgur:` and `clovi:` codes can also be written without a tag, see [[#Hidden pictures]].

### Hidden pictures

Since 1.4.0.0, `util/HiddenImages`; the class javadoc is the source of the layout. See [[Hide pictures as a caption with an invisible code]].

A hidden picture is a visible caption, the marker (four U+200C, then a space) and a binary code, MSB first: U+200C is 0, the space is 1. Both characters survive a vanilla server (`StringUtil.isAllowedChatCharacter`), and the vanilla font draws U+200C 0 px wide and the space 4 px (`assets/minecraft/font/include/space.json`).

| Field | Bits | Values |
|---|---|---|
| version | 3 | 1; a reader skips any other |
| caption length | 7 | 0 to 127, the characters right before the marker |
| source | 3 | 1 `imgur:`, 2 `clovi:` file, 3 `clovi:post/` |
| id length | 5 | 1 to 31 |
| id | 6 per character | base62 index, alphabet `0-9a-zA-Z`; digits only for a post |
| x, y | 10 each | two's complement, clamped to -512..511, whole pixels |
| width %, height % | 10 each | 0 to 1023, whole percent |
| rotation | 9 | 0 to 359, whole degrees |
| CRC-8 | 8 | polynomial 0x07, over the bits before it packed MSB first into bytes, the last byte zero-padded |

- Length: 75 bits plus 6 per id character, plus the 5-character marker. An Imgur picture with a 7-character id is 122 characters, about two blank-looking book lines.
- Reading (`findAll`): find each marker, read the fields; a character other than U+200C or space, a version other than 1, a source outside 1 to 3, an empty id, a rotation of 360 or more, or a CRC mismatch means no picture there. The caption starts caption-length characters before the marker, never before the end of the previous hidden picture.
- Writing (`write`): the hidden form only when the switch is on and `canHide(link)`; otherwise, and for an empty link, the visible tag. An existing caption is kept, a new one is `imaginebook.hidden.caption`; U+200C is removed from the caption and it is cut to 127 characters.
- Order rule: `ImageTags.find` takes the hidden pictures first, adds every regex tag that overlaps none of them and sorts all spans by start. That page order is the picture index for `parseSafeModeImages`, `replace`, `strip` and the editor fade, so they always agree on which picture is which. A hidden span covers caption and code, so `replace` rewrites both and Remove deletes both.
- Display: with the mod the reader strips caption and code and the editor fades them; without the mod, or with a version before 1.4.0.0, only the caption and blank space show.
- Wire format: never change a field without a new version number. Pinned by `HiddenImagesTest`.

## Details

### Root package

| Class | Role |
|---|---|
| `Imaginebook` | Shared state. `init()` creates the cache folder `<game dir>/imaginebook` and registers the render pipeline. Holds the resolver map by prefix: `http` and `https` (`UrlResolver`), `res` (`TextureResolver`), `imgur` and `u` (`CodedLinkResolver`, since 1.3.1.0), `clovi` (`CodedLinkResolver`, since 1.3.2.0); an unknown prefix gives the error image. Turning a single-picture Imgur page into a direct link is `LinkCodes.directImgurLink`, called by the editor (`BookImageEditor.setLink`) before `LinkCodes.encode`. The old `fixImgurLink`, `TEST_BALLER` and `cleanFiles` were removed in 1.5.0.0. |
| `ImageSerializer` | `parseSafeModeImages(page)` walks `ImageTags.find` (since 1.4.0.0; before, `ImageTags.PATTERN` alone) and builds `ImageData`: a hidden picture comes from its decoded code (`HiddenImages.findAll`), a tag is parsed as before. `parsePage(text)` is the viewer's parse. `deserializeImageMetadata` is the legacy binary format the original mod wrote until commit `28ba12b` (2025-01-17): the page padded with newlines to exactly 1023 characters, its last line Base64 of the link bytes plus x, y, width, height and rotation. Still read by the viewer (`BookScreenMixin`, `ScribbleBookViewScreenMixin`) for old books; the matching `serializeImageMetadata` writer was removed in 1.5.0.0, since nothing wrote it. |
| `Config` | Gson file `<config dir>/imaginebook.json`, read once and cached by `data()` because the editor asks on every drag step; `mutateData` writes the file and refreshes the cache. Fields: `imgurAccept` and `hideLinks` (since 1.4.0.0, the "Hide link" switch), both false by default, and since 1.5.0.0 the limiter: `maxConcurrentDownloads` (3), `maxCachedImages` (256), `maxDownloadBytes` (8 MB), `maxImageDimension` (1024) and `maxGifFrames` (240). See [[The downloader is a pure state machine with a limiter]]. Since 1.6.0.0 `compatLinks`, false by default, the "Compatible" toggle ([[Plain web links as an opt-in, codes stay the default]]). |

### `image/`

- `ImageData`: URL, `x`, `y`, width and height fractions, rotation, and since 1.4.0.0 `caption`, the visible caption of a hidden picture (null for a tag, copied by the copy constructor). `bookString()` writes the tag back; `renderImage()` translates, rotates around the image centre and scales.
- `Image`: a texture-backed still drawable; `Image.draw` is the shared draw used by both stills and animations.
- `AnimatedImage` (since 1.5.0.0): an animated picture, one `Identifier` texture per frame, the frame chosen by `GifAnimation.frameAt` on `System.currentTimeMillis()`, looping for ever. Built from the `IBGIF1` cache container. See [[The IBGIF1 animated GIF cache format]].
- `BookDrawable`: the drawable interface images, animations and placeholders implement.

### `editor/`

- `BookImageEditor` (since 1.5.0.0): the pure, screen-agnostic editor model. It holds the current page through a `Page` interface (`text`, `setText`, `limit`), a `writer` that turns an `ImageData` into page text (visible tag or hidden form) and two functions for a picture's native size; it owns the parsed picture list, the selected and dragged index, the drag remainder and the error key and arguments. It exposes `images`, `select`/`deselect`, `indexAt`/`selectAt`, `startDrag`/`drag`/`endDrag`, `pageChanged`, `add`/`remove`/`mutate`, `setLink`, the five `set*` controls, `nudge`, `scaleAt` and the static `scrollStep`/`rotationStep`. `write` refuses a change that would push the page past its `limit` (error `imaginebook.error.page_full`) instead of letting the text box cut a tag. The vanilla editor (`NewBookEditScreenMixin`) and the Scribble editor (`ScribbleBookEditScreenMixin`) are thin adapters over it. Pinned by `BookImageEditorTest`; see [[The book editor is a screen agnostic model]].

### `resolvers/`

- `Resolver`: `resolve(path)` returns a `BookDrawable`.
- `UrlResolver`: one instance per scheme, all sharing one `AsyncImageDownloader`.
- `TextureResolver`: parses the `res:` path as an `Identifier`; an invalid id gives the error image.
- `CodedLinkResolver`: three instances, `IMGUR`, `CLOVI` and `CODED`, for the `imgur:`, `clovi:` and `u:` link codes (`IMGUR` and `CODED` since 1.3.1.0, `CLOVI` since 1.3.2.0). Puts the prefix back, decodes with `LinkCodes.decode` and hands an `https://` or `http://` result to `UrlResolver.INSTANCE_S` or `INSTANCE`; anything else, a `res:` path, a code inside a code or a malformed clovi code, gives the error image.
- `DownloadManager` (since 1.5.0.0): the pure, screen- and network-free state machine that decides what happens to every address. One `Entry` per address with a `State` (`QUEUED`, `DOWNLOADING`, `READY`, `FAILED`, `OVERSIZE`), failure count, timestamps and an order counter; IO is injected (a `Fetcher`, a `LongSupplier` clock, a `RetryPolicy`, the `Limits`, an `evicted` callback). `request(uri)` is called on every frame a picture is drawn; `take()` hands a worker the next queued address under `maxConcurrentDownloads`; `download(uri)` fetches, follows a page preview once, packs a GIF or re-encodes a still to PNG, writes a `<key>.part` file and `ATOMIC_MOVE`s it; `finish`, `discard` and `evictLeastRecentlyUsed` keep the states. `key(uri)` is SHA-1 of the whole address, so a query string or port gives another file; `file(uri)` still finds a file written by an earlier version (host plus path hash) for an address with no query. `OVERSIZE` is terminal, `FAILED` returns to `QUEUED` when `RetryPolicy` allows, a queued address unasked for `STALE_MILLIS` (5 s) is dropped. `Limits` is the limiter: concurrency, `maxCachedImages` (LRU, the eviction releases the texture), `maxDownloadBytes` (early `Content-Length` reject plus streaming cap), `maxImageDimension` (subsample while decoding, then scale) and `maxGifFrames`. `MAX_SOURCE_PIXELS` 64 MP caps a still before decode. Pinned headless by `DownloadManagerTest`; see [[The downloader is a pure state machine with a limiter]].
- `AsyncImageDownloader`: the thin Minecraft and HTTP adapter since 1.5.0.0 (before, it held every decision). `open(uri)` makes the connection (connect 10 s, read 15 s, the User-Agent `ImagineBook-Surpassed (Minecraft client mod)`, `USER_AGENT`, since 1.5.0.1), a worker pool of `maxConcurrentDownloads` daemon threads ("ImagineBook image downloader N") loops on `take`/`download`, textures are registered under `cache/<key>` and released on eviction, and the four placeholder drawables live here (`ERROR_IMAGE`, `DOWNLOADING_IMAGE`, `SIZE_ERROR`, `URI_INVALID_ERROR`, from `not_loaded.png`, `downloading.png`, `size_error.png`, `invalid_url.png`). Every decision is `DownloadManager`'s.
- `GifAnimation` (since 1.5.0.0): animated GIFs without Minecraft, pure JDK ImageIO. `isAnimated(bytes)` is true only for a readable GIF of more than one frame; `decode` composites each frame over a canvas with correct disposal, caps frames (`maxGifFrames`) and pixels (`MAX_PIXELS` 32 MP) and scales to `maxImageDimension`, returning `Frame(delayMillis, png)`; `pack`/`unpack` are the `IBGIF1` cache container (magic, frame count, then per frame delay, PNG length and PNG, big-endian); `frameAt(starts, totalMillis, elapsed)` finds the frame for a looped time. Called from `DownloadManager.download`. Pinned by `GifAnimationTest`; see [[The IBGIF1 animated GIF cache format]].
- `PagePreview` (since 1.3.2.0): `looksLikeImage(bytes)` is true for PNG, JPEG, GIF, WebP and BMP by their first bytes. `find(html, page)` scans `<meta>` tags with a regex, reads `property` or `name` and `content` in either order and either quote, decodes `&amp;`, `&quot;`, `&#39;`, `&lt;` and `&gt;`, and returns the first `http` or `https` address among `og:image`, `og:image:secure_url`, `og:image:url` and `twitter:image`, in that order, a relative address resolved against the page. Called from `DownloadManager.download` when the bytes are not a picture, once per download. Pinned by `PagePreviewTest`; see [[Follow a page's preview picture once]].
- `RetryPolicy`: a failed URL waits 30 s times the number of failures and is given up after 3 failures until the game restarts. Pinned by `RetryPolicyTest`.

### `mixin/`

| Mixin | Target | Role |
|---|---|---|
| `BookScreenMixin` | `BookViewScreen` | The viewer. Parses every page, tags included, on construction and on `setBookAccess`, draws the images at the head of `extractRenderState` so vanilla text and controls draw on top. `imaginebook$hideTags` (`@ModifyExpressionValue` on `BookAccess.getPage(I)` inside `visitText`) hands the viewer the page without its tags, and since 1.4.0.0 without the caption and code of hidden pictures, styles kept, so the tag text is not drawn and clicks on styled text match what is shown. |
| `NewBookEditScreenMixin` | `BookEditScreen` | The vanilla editor, a thin adapter over `editor/BookImageEditor` since 1.5.0.0 (before, it held the editor logic itself). It owns the widgets, implements `BookEditScreenHooks.imaginebook$afterInit()` which adds the URL field, Add and Remove buttons and the x, y, width, height and rotation controls at the slots `util/ControlPanelLayout` picks, forwards mouse, drag and scroll to the model, and draws in `extractRenderState`. Every use of its widgets tolerates null. The URL field shows the real link and the book stores its code: `BookImageEditor.setLink` encodes `LinkCodes.encode(LinkCodes.directImgurLink(url))` and does nothing when the link is already the picture's; the link is applied once it is finished (Enter, paste, leaving the field), not per keystroke. A link over 255 characters shows `imaginebook.error.url_too_long`. The model's `write` refuses a full page (`imaginebook.error.page_full`). Add creates a picture at the corner of the page's text area (`ImageFit.PAGE_X`, `PAGE_Y`); `imaginebook$fitLoaded()`, run from the render hook, shrinks it with `ImageFit.percent` once the real picture has loaded. The model's `writer` is `imaginebook$write(image)`, that is `HiddenImages.write(image, Config.INSTANCE.data().hideLinks, I18n.get("imaginebook.hidden.caption"))`, so Add and every edit take the current hidden or visible form. `hideButton` (tooltip `imaginebook.gui.hide.tooltip`) sits in the `hide` slot and shows while a picture is selected; pressing it flips `hideLinks` through `Config.mutateData`, updates its label and rewrites the selected picture at once. The controls are `ui/ControlButton`. Since 1.6.0.0 the writer is `ImageWriter.write(image, hideLinks, compatLinks, caption)`, and `compatButton` in the `compat` slot flips `compatLinks`, greys `hideButton` while it is on and rewrites the selected picture. |
| `MultiLineEditBoxMixin` | `MultiLineEditBox` | Fades image tags in the book editor's text box to about 15 % alpha, and since 1.4.0.0 the caption and code of hidden pictures, since it takes its spans from `ImageTags.find`. Two `@ModifyExpressionValue` hooks in `extractContents` record the line's `StringView.beginIndex()` and `endIndex()` (`StringView` is package-private in 26.3, so a handler cannot take it). Three `@WrapOperation` hooks on `GuiGraphicsExtractor.text` (ordinal 0 the part before the cursor, 1 the part after it, 2 a line without the cursor) draw the line in pieces, tags faded and without shadow. Only while the open screen is a `BookEditScreen`. See [[Fade tags in the editor, hide them in the reader]]. |
| `ScreenInitMixin` | `Screen` | Calls `imaginebook$afterInit()` right after `Screen.init(II)V` and `Screen.rebuildWidgets()V` have called `init()`. See [[Stendhal Compatibility]]. |
| `scribble.ScribbleBookEditScreenMixin` | `me.chrr.scribble...ScribbleBookEditScreen` | The Scribble editor, `@Pseudo @Mixin(remap = false)`, since 1.5.0.0. A thin adapter over `BookImageEditor`, one editor per visible page, that reuses `ControlPanelLayout`, `ControlButton`, `LinkCodes`, `HiddenImages` and `ImageFit`. Builds its controls at `init()` TAIL (Scribble builds its whole screen there, also on resize), mirrors the vanilla hide switch, and works on the page whose picture was clicked or else the one being typed in. Skipped when Scribble is absent. See [[Support Scribble as a soft Pseudo dependency]]. |
| `scribble.ScribbleBookViewScreenMixin` | `me.chrr.scribble...ScribbleBookViewScreen` | The Scribble reader, `@Pseudo @Mixin(remap = false)`, since 1.5.0.0. Parses each page with `ImageSerializer.parsePage`, re-parses when a lectern swaps the book, strips tags from the shown page with `ImageTags.strip` (`@ModifyReturnValue` on `getPage`), and draws the pictures under Scribble's page-text widgets, each page at its slot's origin (`ScribblePages.originX`). Skipped when Scribble is absent. |
| `MultiLineEditBoxAccessor` | `MultiLineEditBox` | Accessor for `textField`. |
| `MultilineTextFieldAccessor` | `MultilineTextField` | Accessors for `selectCursor` and `width`, used by paste. |
| `RenderPipelineAccessor` | `RenderPipelines` | Reads `GUI_TEXTURED_SNIPPET` and invokes `register`. |

### `util/`

- `BookPaste`: plans a paste before the book changes: replaces the selection, splits the result over pages within the character limit and the page width, prefers a word or line boundary, keeps surrogate pairs whole, and refuses (empty result) when the pages run out. Pinned by `BookPasteTest`.
- `ImageTags`: the tag regex ([[#Tag pattern]]) and how tags are shown; the page text always keeps them. `find` returns the span of every picture in page order: since 1.4.0.0 the hidden pictures from `HiddenImages.findAll` first, then every regex tag that overlaps none of them, all sorted by start. That order is the picture index; `parseSafeModeImages`, `replace`, both `strip` methods and the editor fade must agree on it, and `HiddenImagesTest.tagsAndHiddenPicturesShareOneOrder` pins it. `replace(page, index, replacement)` swaps the index-th picture, counted as the picture list counts them, and leaves the page unchanged for an index outside them (since 1.3.1.1); `strip(String)` drops every span of `find` (since 1.4.0.0; before, a regex replace); `strip(Component)` rebuilds a page without its tags and hidden pictures, every style kept, and returns the same object when there are none (used by the viewer); `pieces` splits an editor line at tag borders, a text piece after a tag starting with the formatting codes active before it (`activeFormatting`); `faded` sets alpha `0x26`. Pinned by `ImageTagsTest`.
- `LinkCodes`: how a link is written into the book (since 1.3.1.0). `encode` turns an Imgur single-picture link into `imgur:<id>`, a clovi.ru file link `http(s)://[www.]clovi.ru/f/<id>` (4 to 16 letters and digits) into `clovi:<id>` and a post link `http(s)://[www.]clovi.ru/post/<number>` (1 to 12 digits) into `clovi:post/<number>` (both since 1.3.2.0, a trailing slash allowed), and any other `http(s)` link into `u:` plus base64url of its UTF-8 bytes without padding; anything else passes through, so encoding is idempotent. `decode` opens `imgur:<id>` as `https://i.imgur.com/<id>.png` (downloads are decoded by content, so the extension does not matter), `clovi:<id>` as `https://clovi.ru/f/<id>`, `clovi:post/<number>` as `https://clovi.ru/post/<number>` and `u:` as the exact link; a code that does not decode comes back unchanged. `directImgurLink` (since 1.3.2.0, called by `Imaginebook.fixImgurLink` before `encode`) turns a single-picture page `http(s)://imgur.com/<id>` (5 to 10 letters and digits, an optional trailing slash) into `https://i.imgur.com/<id>.png` and returns any other link unchanged, so Imgur albums (`imgur.com/a/...`) and galleries (`imgur.com/gallery/...`) stay page links, stored as `u:` codes and shown through the page-preview step. `isWebLink` checks for `http://` or `https://`. Pinned by `LinkCodesTest`; see [[Store link codes, not pictures, in book text]].
- `HiddenImages` (since 1.4.0.0): the hidden form of a picture, a caption plus an invisible code ([[#Hidden pictures]]). `canHide(link)` is true for `imgur:`, `clovi:` and `clovi:post/` codes with a base62 id of 1 to 31 characters; `write(image, hide, defaultCaption)` gives the hidden form or the visible tag; `encode(image, caption)` builds the code; `findAll(text)` returns every hidden picture as a `Decoded(start, end, image)`, skipping a damaged code. Constants `ZERO` (U+200C), `ONE` (space) and `MARKER`. Pinned by `HiddenImagesTest`; see [[Hide pictures as a caption with an invisible code]].
- `ImageWriter` (since 1.6.0.0): what the editor writes for a picture, the writer of both editors. `write(image, hide, compat, defaultCaption)`: compat off gives `HiddenImages.write`; compat on gives a visible tag with `LinkCodes.decode` of the link, the only form the original ImagineBook and other forks read, never a hidden picture. An address containing `[`, `]` or whitespace keeps its code; `clovi:post/` becomes its page address, which other mods cannot follow to a picture. Pinned by `ImageWriterTest`; see [[Plain web links as an opt-in, codes stay the default]].
- `ImageFit`: where a new picture starts and how big it may get (since 1.3.1.1). `PAGE_X` 36 and `PAGE_Y` 30 are `BookViewScreen.PAGE_TEXT_X_OFFSET` and `PAGE_TEXT_Y_OFFSET`, `PAGE_WIDTH` 114 and `PAGE_HEIGHT` 126 are `BookEditScreen.TEXT_WIDTH` and `TEXT_HEIGHT`, all from 26.3. `percent(w, h)` gives the largest whole percent, 1 to 100, at which a picture of that pixel size fits the area; 100 % is the picture's own pixel size. Pictures already in books are never refitted. Pinned by `ImageFitTest`.
- `ControlPanelLayout`: where the image controls go on the editor, used by the vanilla editor and the Scribble editor alike since 1.5.0.0. A 6-row panel (5 rows before 1.4.0.0) up to 200 px wide in the first free spot left of the book, then right, clear of every widget on the screen and of the bottom 54 px where Stendhal's toolbar sits; the old two bottom rows only when no spot fits. Since 1.4.0.0 `Slots` has a `hide` slot for the hide switch: the sixth row at full width in the panel, the free top cell of the last column in the bottom rows. Since 1.6.0.0 `Slots` has a `compat` slot for the Compatible toggle: the free right half of the rotation row in the panel; in the bottom rows the link field shrinks to one column and the toggle takes the second. `ROW` is the shared row height used by `ControlButton`. Pinned by `ControlPanelLayoutTest`; see [[Stendhal Compatibility]].
- `ImageRenderPipeline`: registers `imaginebook:pipeline/gui_textured_nocull`, the GUI textured pipeline without back-face culling, so mirrored images still draw. The Mixin smoke mod asserts this.
- `VersionFunctions`: thin wrappers over the GUI pose stack and texture drawing.
- `DeletedImageData` (writes an empty tag, used by Remove; a hidden picture is removed with its caption) and `FileReadWrite` (text file read and write, used by `Config`).

### `ui/`

- `ControlButton` (since 1.5.0.0): the image controls' own button, shared by the vanilla and the Scribble editor. A dark panel with a one-pixel brass border that turns gold under the mouse or with keyboard focus, drawn in code so it needs no texture and looks the same under any resource pack. `scrollTarget(glyph, slot, tooltipKey)` builds a small glyph button that does nothing on press but takes the wheel; `tooltip(key)` wraps a translation key. Every control carries a tooltip.

### `compat/` and `platform/`

- `compat/BookEditScreenHooks`: the one-method interface between `ScreenInitMixin` and the vanilla editor Mixin.
- `compat/ScribblePages` (since 1.5.0.0): bridges a Scribble book page to a `BookImageEditor.Page`, showing the editor the plain text and applying each picture edit as one range replacement inside the `StyledText` (`subText` + `insert`), so every other styled run survives exactly and the page limit subtracts the formatting overhead; `originX`, `centerX` and `bookMouseY` map each visible slot to where the vanilla 192-wide book would sit (`PAGE_STEP` 126 apart) so a picture keeps its vanilla place. Pinned by `ScribblePagesTest`; see [[Support Scribble as a soft Pseudo dependency]].
- `platform/PlatformEntrypoint`: the Fabric `client` entrypoint, calls `Imaginebook.init()`. `platform/PlatformPaths`: game and config folders from `FabricLoader`.

### MixinExtras

`BookScreenMixin`, `MultiLineEditBoxMixin` and `scribble.ScribbleBookViewScreenMixin` use MixinExtras injectors (`@ModifyExpressionValue`, `@WrapOperation`, `@ModifyReturnValue`). MixinExtras 0.5.5 comes nested in Fabric Loader 0.20.1 (`META-INF/jars/mixinextras-fabric-0.5.5.jar`), which provides it at runtime, so the mod jar does not bundle it. `build.gradle` has it `compileOnly`; `tools/build_local.py` extracts it from the loader jar into `tools/.cache/` for the local build (`MIXINEXTRAS`). Keep both versions in step with the loader.

### Outside `src/main`

- `src/smoke/`: a development-only mod for the windowless Mixin check, never shipped (see [[Build and Test]]).
- `src/test/`: JUnit 5 tests: `BookPasteTest`, `RetryPolicyTest`, `PagePreviewTest`, `ImageTagsTest`, `ImageFitTest`, `LinkCodesTest`, `HiddenImagesTest`, `ControlPanelLayoutTest`, `StendhalCompatSourceTest`, `CiWorkflowTest`, `VersionDriftTest`, and since 1.5.0.0 `DownloadManagerTest`, `GifAnimationTest`, `BookImageEditorTest`, `ScribblePagesTest`, `ConfigTest`, `ImageSerializerTest` and `ImageDataTest`, and since 1.6.0.0 `ImageWriterTest`. 177 tests in all at 1.5.0.0, 191 at 1.6.0.0.
- `src/main/resources/assets/imaginebook/`: icon, placeholder textures, `en_us`, `ru_ru` and `uk_ua` language files (since 1.4.0.0 with the hide switch strings and the default caption `imaginebook.hidden.caption`).

## Links

- [[Stendhal Compatibility]]
- [[Fade tags in the editor, hide them in the reader]]
- [[Store link codes, not pictures, in book text]]
- [[Hide pictures as a caption with an invisible code]]
- [[Follow a page's preview picture once]]
- [[The downloader is a pure state machine with a limiter]]
- [[The IBGIF1 animated GIF cache format]]
- [[Support Scribble as a soft Pseudo dependency]]
- [[The book editor is a screen agnostic model]]
- [[v1.4.0.0 Hidden links]]
- [[v1.5.0.0 Quality rework, Scribble, animated GIFs]]
- [[v1.6.0.0 Compatibility toggle]]
- [[Plain web links as an opt-in, codes stay the default]]
- [[Build and Test]]
- [[06 Decisions]]
