# CLAUDE.md

Guidance for Claude Code in this repository.

## Session start

Read the global instructions first: `C:\Users\Yaroslav\.claude\CLAUDE.md` (commit format, odometer versions, never push, never open pull requests, no `---` rules in Markdown, `gh` only after per-action confirmation).

## Guardrails (read before changing anything)

- **Stendhal must keep working.** Stendhal (`stendhal.mixins.json`, `BookEditScreenMixin`) injects at the head of `BookEditScreen.init()` and cancels it. Anything ImagineBook injects into `BookEditScreen.init` never runs then, and the 1.2.9 fork crashed on opening a book and quill (`this.removeButton` is null). Editor widgets are created from `ScreenInitMixin`, after `Screen.init(II)V` and `Screen.rebuildWidgets()V` have called `init()`, through `compat/BookEditScreenHooks`. Never add `@Inject(method = "init"...)` to `NewBookEditScreenMixin`; `StendhalCompatSourceTest` fails on it. Every use of an editor widget must tolerate `null`, and so must the page buttons, which Stendhal may assign itself.
- **`defaultRequire` is 1.** A Mixin that misses its target crashes the game at class load. After touching a Mixin, run `python tools/mixin_smoke.py` (windowless, loads Stendhal too) and `python tools/mixin_smoke.py --scribble` (loads Scribble, verifies the optional Scribble mixins apply); CI runs `gradlew runMixinSmoke`. The `mixin/scribble` mixins are `@Pseudo` (soft dependency), so `defaultRequire` does not force them when Scribble is absent; they are skipped and log two harmless WARN lines.
- **LGPL-3.0-only.** The code comes from ImagineBook (JavaJumper, Riflusso) and Bratik17078's 26.x port. Keep `LICENSE`, the credits in `README.md`, `fabric.mod.json` (`authors`, `contributors`) and the Modrinth page. The repository is private, so every published jar goes out with its `-sources.jar` (both jars carry `LICENSE`).
- **Downloads are bounded, and the decision logic is pure.** `resolvers/DownloadManager` is a screen- and network-free state machine (one state per address, cache-key, retry timing, the limiter) with IO injected; `resolvers/AsyncImageDownloader` is the thin Minecraft adapter (textures, worker pool) and `resolvers/HttpFetcher` the HTTP one. `DownloadManagerTest` covers it headless; do not put download decisions back in the adapter. The limiter (settings in `Config.Data`): `maxConcurrentDownloads`, `maxCachedImages` (LRU eviction releases the texture), `maxDownloadBytes` (early Content-Length reject + streaming cap), `maxImageDimension` (big photos are subsampled and scaled on the worker before caching), `maxGifFrames`. The cache is one file per SHA-1 of the full address; a download is fetched once, oversize is terminal, a `.part` file is moved atomically so a half-written file is never read. `RetryPolicy` is 5 attempts by default with pauses of 3, 6, 12, 24 s (settings `retryAttempts`, `retryDelaySeconds`); a permanent error (`DownloadError.permanent()`) is not repeated by itself. An address nobody asked for during a second counts as a page opened again and starts from zero; do not go back to giving an address up until a restart.
- **Failures have names, and the page shows them.** Every failure becomes a `resolvers/DownloadError` (kind, detail, route, and what the other route said); `image/StatusText` (pure) turns a `DownloadManager.Status` into translation keys and `image/StatusDrawable` draws them in the picture's place. A new kind needs `imaginebook.error.<kind>` in all three languages; `StatusTextTest` fails without it. Code that waits for the real picture asks `AsyncImageDownloader.isPlaceholder`.
- **Routes.** `resolvers/NetworkRoutes` (pure) decides the ways to try: AUTO is the system's proxy, then directly; a proxy the player typed in is never bypassed. `resolvers/SystemProxy` reads the Windows registry through JNA (Minecraft ships it), because Java ignores the system proxy unless the game is started with `-Djava.net.useSystemProxies=true`; on other systems it reads `https_proxy` and friends. Windows may hold the value with a scheme (`http://127.0.0.1:12334`, Hiddify). No proxy passwords: Java keeps Basic for HTTPS tunnels switched off.
- **Settings screen.** `ui/SettingsScreen`, reached only through Mod Menu (`platform/ModMenuEntrypoint`, entrypoint `modmenu`). Mod Menu is `compileOnly`: nothing outside that class may mention it, so the mod runs without it.
- **Animated GIFs.** `resolvers/GifAnimation` (pure, JDK ImageIO) decodes every frame with correct disposal compositing, caps frames/pixels, and packs them into one cache file as an `IBGIF1` container; `image/AnimatedImage` registers one texture per frame and cycles them by wall-clock time. Still images (PNG/JPEG/WebP and single-frame GIF) keep the plain-PNG cache path unchanged. `GifAnimationTest` covers the pure parts.
- **The book editor is a pure, screen-agnostic model.** `editor/BookImageEditor` holds the per-page images, selection, drag, add/remove/mutate with a page-length guard, scroll math and the error state, with no Minecraft screen type (unit-tested in `BookImageEditorTest`). The vanilla editor (`mixin/NewBookEditScreenMixin`) and the Scribble editor (`mixin/scribble/ScribbleBookEditScreenMixin`) are thin adapters over it. Put editor logic in the model, not the mixins.
- **Scribble support is optional and never bundled.** Scribble replaces the book screens, so `mixin/scribble/*` are `@Pseudo @Mixin(targets = "me.chrr.scribble...", remap = false)` and compile against `compileOnly 'maven.modrinth:scribble'` (local build uses the cached jar in `tools/.cache/`, added to the compile classpath in `tools/build_local.py`); the built mod jar contains no `me/chrr` class. `compat/ScribblePages` bridges Scribble's styled pages: the editor sees the plain text, and a picture edit replaces only the changed span inside the `StyledText` (`subText` + `insert`), so every other styled run, hex colours included, stays exactly as the player made it. `textAreas` is indexed by visible slot, not page.
- **The page tag format is a wire format.** `[url,x,y,width%,height%,rotation]` is stored in book text that other players and older versions read (`ImageSerializer`, regex in `util/ImageTags.PATTERN`). Do not change it. Since 1.3.1.0 the link part is a code from `util/LinkCodes` (`imgur:<id>`, `clovi:<id>`, `clovi:post/<number>`, `u:<base64url>`), so book text never contains a web address that server link filters refuse; `CodedLinkResolver` downloads the real address, and plain `http(s)` links still resolve. Since 1.4.0.0 a picture can also be hidden (`util/HiddenImages`, the "Hide link" switch, off by default): a visible caption followed by a binary code of U+200C (zero width in the vanilla font) and spaces, which a vanilla server keeps; `HiddenImagesTest` pins both facts against the game's own font file and `StringUtil.isAllowedChatCharacter`. Only Imgur and clovi ids fit. `ImageTags.find` lists tags and hidden pictures in one page order, and that order is the picture index for `parseSafeModeImages` and `replace`. Codes are part of the wire format too: never rename `imgur:`, `clovi:` or `u:`. A downloaded page instead of a picture is followed once to its `og:image` (`resolvers/PagePreview`), under the same size limit; that is how `clovi:post/` works. Tags stay in the text; only their display changes: the reader strips them (`BookScreenMixin`, `BookViewScreen.visitText`), the editor fades them (`MultiLineEditBoxMixin`: three `GuiGraphicsExtractor.text` calls by ordinal, line bounds read from `StringView.beginIndex/endIndex` because `StringView` is package-private). Do not hide them fully in the editor: invisible characters get half-deleted with Backspace.
- **Compatible mode writes plain links.** With `Config.Data.compatLinks` on, both editors write tags through `util/ImageWriter`, which decodes every link code to its web address and never writes a hidden picture, so the original ImagineBook and other forks can read the book. Codes stay the default because link filters refuse plain addresses. `ImageWriterTest` checks the output against the original mod's tag regex.
- **Controls stay clear of other mods.** `util/ControlPanelLayout` puts the image controls in the first free spot beside the book, avoiding every widget already on the screen and the bottom band from `height - 54`, where Stendhal puts its formatting toolbar and symbol buttons. The 1.3.0.2 bottom rows covered that toolbar; they remain only as the fallback for windows too narrow for a side panel.
- **The counter and the arrows move off a picture.** `util/PageControls` (pure) decides where the vanilla page counter and arrows go when a picture covers them, `ui/PageControlsMover` applies it every frame in both vanilla book mixins (Stendhal builds its own arrows into the same fields). They must never land on another widget, so every new control on a book screen has to be a child of the screen. The setting `moveControls` (on by default) turns it off, for pages drawn with room for the vanilla places. `compat/ScribbleControls` does the same for Scribble: its counters are widgets, one for every open page, and its editor has an insert and a delete button per page; `PageNumberWidgetMixin` turns a counter white outside the book.
- **One target:** Minecraft 26.3, Fabric Loader 0.20.1, Java 25. Minecraft 26.x runs with Mojang names, so there are no mappings. The Stonecutter, NeoForge and 26.2 builds were dropped and stay in git history.

## Layout

```
VERSION                     single version source (major.minor.patch.fix; a part may go past 9)
build.gradle, smoke.gradle  Fabric Loom build; smoke.gradle adds the windowless Mixin check
src/main/java/.../imaginebook/
  editor/                   BookImageEditor: the pure, screen-agnostic editor model (unit-tested)
  mixin/                    BookScreenMixin (viewer), NewBookEditScreenMixin (editor), ScreenInitMixin, MultiLineEditBoxMixin, accessors
  mixin/scribble/           @Pseudo adapters for the Scribble mod's book screens (optional)
  compat/                   BookEditScreenHooks (Stendhal hook), ScribblePages (Scribble page bridge)
  resolvers/                DownloadManager (pure state machine + limiter), AsyncImageDownloader (adapter), GifAnimation, CodedLinkResolver, PagePreview, RetryPolicy, Url/Texture resolvers
  image/                    ImageData, Image, AnimatedImage (GIF), BookDrawable
  util/                     ImageTags, LinkCodes, HiddenImages, ControlPanelLayout, ImageFit, BookPaste, ImageRenderPipeline
  ui/                       ControlButton: the shared styled control widget; SettingsScreen (Mod Menu)
src/main/resources/         fabric.mod.json, imaginebook.mixins.json, assets (icon, lang en/ru/uk, textures)
src/smoke/                  development-only mod that loads the patched classes and exits
src/test/java/              JUnit 5 tests
tools/build_local.py        Gradle-free build and tests (Scribble jar from tools/.cache on the compile path)
tools/mixin_smoke.py        Gradle-free Mixin check (Stendhal; --scribble for Scribble)
tools/ingame_test/          optional: drives a real client window through the book editor
docs/obsidianVault/         project vault (studio conventions)
```

## Build and test

CI and anyone with a fast connection:

```bash
./gradlew build
./gradlew runMixinSmoke -x downloadAssets
```

The owner's internet is metered: the first Gradle + Loom build downloads about 500 MB. The local route compiles with ECJ against the launcher's copy of Minecraft 26.3, MultiMC's (`MULTIMC_ROOT`, default `D:/UslessTrash/MultiMC`, the laptop) or else the Modrinth App's (`MODRINTH_META`, the home PC), and downloads about 9 MB once into `tools/.cache/`:

```bash
python tools/build_local.py --test
python tools/mixin_smoke.py
python tools/mixin_smoke.py --scribble
```

`tools/ingame_test/run.py` opens a game window; on the owner's Radeon 780M the driver sometimes crashes natively while loading, so the owner tests in game himself. Do not run it unless asked.

## Versioning and commits

- `VERSION` feeds `build.gradle`, `fabric.mod.json` (`${version}`) and `tools/build_local.py`; the jar version is `<VERSION>+26.3`. `VersionDriftTest` checks that the newest `## ` heading in `CHANGELOG.md` equals `VERSION`.
- Bump `VERSION` and open the CHANGELOG entry before committing. Commit message: `v<VERSION> <Short description>`, one line. Never push unless asked.

## Release flow

`product` is the release branch; day-to-day work happens on `main`. `.github/workflows/build.yml` runs on push and pull request to `product` and on `v*` tags. `CiWorkflowTest` holds the workflow and the build scripts to each other.

A release is a `v<VERSION>` tag on `product` (`git tag v<VERSION> product`, then push the tag, only when the owner asks). CI then runs `tools/publish_modrinth.py`, which uploads the jar and its sources jar to Modrinth (project slug `imaginebook-surpassed`, Fabric, 26.3, client only, Fabric API required, Stendhal optional) with the `CHANGELOG.md` sections of every version since the newest one already on Modrinth as the changelog (`changelog_since`; versions committed but never uploaded must still reach players), and creates a GitHub Release.

- Publishing is tag-only on purpose: every Modrinth version notifies followers, so a CI or docs bump must not publish.
- The script refuses a tag that does not match `VERSION`, an empty changelog section or a missing sources jar, and skips a version already on Modrinth, so re-running the job is safe.
- Dependency IDs are hard-coded in the script (`P7dR8mSH` Fabric API, `BWloQ9jK` Stendhal) because the version API takes IDs, not slugs.
- The token is the repository secret `MODRINTH_TOKEN` (scopes Create versions, Read projects, Read versions). Never print it, never ask the owner to paste it into the chat.
- `python tools/publish_modrinth.py --dry-run` prints what would be sent, without network or token.
