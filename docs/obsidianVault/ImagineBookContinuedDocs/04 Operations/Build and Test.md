---
type: runbook
status: active
priority: high
tags: [ops, runbook, build, test, ci]
aliases: [Build runbook, Local build]
summary: "How to build and test the mod: the Gradle-free local build, the windowless Mixin smoke check with Stendhal and with Scribble (--scribble), the optional in-game test, and the Gradle build that CI runs on product and v* tags. 191 JUnit tests at 1.6.0.0."
related:
  - "[[Release to Modrinth]]"
  - "[[Stendhal Compatibility]]"
  - "[[Support Scribble as a soft Pseudo dependency]]"
  - "[[Module Layout]]"
  - "[[Private repository, sources jar on every upload]]"
  - "[[v1.3.0.2 First Modrinth release]]"
  - "[[v1.4.0.0 Hidden links]]"
  - "[[v1.5.0.0 Quality rework, Scribble, animated GIFs]]"
  - "[[v1.5.0.1 Renamed to ImagineBook Surpassed]]"
  - "[[v1.6.0.0 Compatibility toggle]]"
created: 2026-11-17
updated: 2026-12-17
---

# Build and Test

## When to use

Before every commit that touches code, before every release, and whenever a CI run on `product` fails.

## Impact

The jar in `build/libs/` is what gets uploaded. A Mixin that does not apply crashes the game at startup or on opening a book, so the Mixin check matters as much as the unit tests.

## Local build without Gradle

The owner works over a slow, metered mobile connection. A first Gradle + Loom build downloads about 460 to 500 MB (Gradle, JDK 25, the Minecraft jar and libraries); `tools/build_local.py` downloads about 6 MB once and compiles against the copy of Minecraft 26.3 that MultiMC already has.

```bash
python tools/build_local.py          # jar + sources jar into build/libs
python tools/build_local.py --test   # also compile and run the JUnit tests
```

- Compiler: ECJ 3.46.100, run as `-25`; tests run with the JUnit Platform console launcher 1.11.4. Both are cached in `tools/.cache/` (ignored by git); the ECJ download is checked against a pinned SHA-1.
- `webp-imageio` 0.1.6 is nested into the jar as a Fabric library with a generated `fabric.mod.json`, the same way Loom's `include` does it.
- Classpath: Minecraft 26.3 and Fabric Loader 0.20.1 from MultiMC's `meta/` and `libraries/`, plus MixinExtras 0.5.5, extracted once from the loader jar's `META-INF/jars/` into `tools/.cache/`. `build.gradle` has the same version `compileOnly`; the loader provides it at runtime ([[Module Layout#MixinExtras]]). Since 1.5.0.0 the Scribble jar (`maven.modrinth:scribble:2.1.0+mc26.3`, cached in `tools/.cache/`) is added to the compile path so `mixin/scribble` and `compat/ScribblePages` compile; it is `compileOnly`, so the built jar carries no `me/chrr` class ([[Support Scribble as a soft Pseudo dependency]]).
- Environment: `MULTIMC_ROOT` (MultiMC folder, default `D:/UslessTrash/MultiMC`), `IMAGINEBOOK_JAVA` (`java.exe` of a Java 25 runtime; a JRE is enough for ECJ).
- Output: classes in `build/local/`, `imaginebook-surpassed-fabric-<VERSION>+26.3.jar` and `-sources.jar` (named `imaginebook-continued-fabric-...` up to 1.5.0.0) in `build/libs/`, both with `LICENSE` inside.
- The script reads `VERSION`, like `build.gradle`; `VersionDriftTest` checks it does.

## Mixin smoke check

Checks that every Mixin applies, with Stendhal installed, without opening a game window. Run it after `build_local.py`. After touching a Mixin, run both the Stendhal and the Scribble form.

```bash
python tools/mixin_smoke.py                          # mod + Fabric API + Stendhal
python tools/mixin_smoke.py --scribble               # mod + Fabric API + Scribble
python tools/mixin_smoke.py --no-stendhal            # mod + Fabric API only
python tools/mixin_smoke.py --mods-from <mods folder>
```

- Builds the development-only smoke mod from `src/smoke/` and sets up `build/mixin-smoke/mods/` with the mod jar plus the newest `fabric-api-*.jar` and `stendhal-*.jar` (or, with `--scribble`, `scribble-*.jar`) from the mods folder (default: the mods folder of a MultiMC 26.3 instance, `DEFAULT_MODS` in `tools/ingame_test/run.py`).
- The smoke mod's `preLaunch` entrypoint loads the patched classes (`Gui`, `Screen`, `BookViewScreen`, `BookEditScreen`, `MultiLineEditBox`, `MultilineTextField`, `RenderPipelines`) before any window exists, and asserts the image pipeline has culling off. `defaultRequire: 1` makes any missed injection an error. The `mixin/scribble` mixins are `@Pseudo`, so without Scribble they are skipped and log two harmless WARN lines; `--scribble` loads Scribble so they must apply. See [[Support Scribble as a soft Pseudo dependency]].
- Pass: `IMAGINEBOOK_SMOKE_PASSED`, exit code 0. The full log is `build/mixin-smoke/smoke.log`.

## In-game test (optional)

```bash
python tools/ingame_test/run.py [--stendhal-from <mods folder>] [--no-stendhal]
```

- Opens a real Minecraft 26.3 client with the mod, Stendhal and Fabric API for about a minute; needs a desktop session.
- Runs offline as `Tester` in the isolated game folder `build/ingame/`, so real worlds, options and the account are never touched. Copies only `level.dat` and `data/` from a source world (`INGAME_WORLD_FROM`).
- Opens a book and quill, takes screenshots, selects an image, resizes the screen and exits. Prints every `IMAGINEBOOK_TEST` line and the screenshot paths; exit code 0 only on PASSED.

## Gradle build

Used by CI, and locally when bandwidth allows. Fabric Loom 1.19.3 (`net.fabricmc.fabric-loom`); Minecraft 26.x is unobfuscated, so there is no mappings line.

```bash
./gradlew build                              # compile, JUnit tests, jar + sources jar
./gradlew runMixinSmoke -x downloadAssets    # the same smoke mod, from smoke.gradle
```

`smoke.gradle` writes the smoke jar to `build/smoke-libs/`, never to `build/libs/`, so it is never uploaded or released. The Gradle runtime has Fabric API but neither Stendhal nor Scribble, so `runMixinSmoke` checks the Mixins without them (the `@Pseudo` Scribble mixins are skipped); the local `tools/mixin_smoke.py` is the check with Stendhal, and `--scribble` the check with Scribble.

- Known pitfall: do not re-add `src/smoke/java` or `src/smoke/resources` with `srcDir` in `smoke.gradle`. They are already the default folders of the `smoke` source set; listing them again makes `processSmokeResources` fail with "Entry fabric.mod.json is a duplicate", which stopped 1.3.0.1 on CI. `CiWorkflowTest.smokeSourceSetUsesGradleDefaultsOnly` forbids `srcDir` there. The local tools build without Gradle and do not catch it. See [[v1.3.0.2 First Modrinth release]].

## CI

`.github/workflows/build.yml`, one job on `ubuntu-latest` (the repository is private and Actions minutes are counted), 30 minute timeout.

- Triggers: push and pull request to `product`, and `v*` tags.
- Steps: Temurin Java 25, `gradle/actions/setup-gradle`, `./gradlew build`, `python3 -m unittest discover -s tools -p "test_*.py"` (the release script tests), `./gradlew runMixinSmoke -x downloadAssets`, upload of `build/libs/imaginebook-surpassed-fabric-*.jar` (mod jar and sources jar) as the artifact `imaginebook-surpassed`, kept 30 days.
- On a `v*` tag only: `tools/publish_modrinth.py` publishes both jars to Modrinth, then a GitHub Release with both jars and generated release notes ([[Release to Modrinth]]).
- `CiWorkflowTest` pins the workflow: `product` only (no `main` or `master`), one workflow file, Java 25 in the workflow, `build.gradle` and `imaginebook.mixins.json`, both Gradle steps present, `withSourcesJar()` and the jar glob, the smoke jar outside `build/libs/`.

## Unit tests

`BookPasteTest`, `RetryPolicyTest`, `PagePreviewTest`, `ImageTagsTest`, `ImageFitTest`, `LinkCodesTest`, `HiddenImagesTest`, `ControlPanelLayoutTest`, `StendhalCompatSourceTest`, `CiWorkflowTest`, `VersionDriftTest` and, since 1.5.0.0, `DownloadManagerTest`, `GifAnimationTest`, `BookImageEditorTest`, `ScribblePagesTest`, `ConfigTest`, `ImageSerializerTest` and `ImageDataTest`, and since 1.6.0.0 `ImageWriterTest`, in `src/test/java/`, JUnit 5; 191 tests at 1.6.0.0. History: 48 at 1.3.1.0; 60 at 1.3.1.1 (6 more in `ImageTagsTest`, 6 in the new `ImageFitTest`, see [[v1.3.1.1 Bracket text and fitted pictures]]); 71 at 1.3.2.0 (4 more in `LinkCodesTest`, 7 in the new `PagePreviewTest`, see [[v1.3.2.0 clovi.ru and page links]]), unchanged at 1.3.2.1; 87 at 1.4.0.0 (15 in the new `HiddenImagesTest`, 1 more in `ControlPanelLayoutTest`, see [[v1.4.0.0 Hidden links]]); 177 at 1.5.0.0, with the pure download state machine, the GIF container, the screen-agnostic editor and the Scribble page bridge each getting their own suite (see [[v1.5.0.0 Quality rework, Scribble, animated GIFs]]); 191 at 1.6.0.0 (the new `ImageWriterTest`, additions to `ConfigTest`, `BookImageEditorTest` and `ControlPanelLayoutTest`, and the source-grep `HiddenImagesTest.editorWritesThroughTheToggle` removed, see [[v1.6.0.0 Compatibility toggle]]). They run in both `build_local.py --test` and `./gradlew build`.

- `PagePreviewTest` (`src/test/java/.../resolvers/PagePreviewTest.java`) needs no network: it parses the head of the real clovi post https://clovi.ru/post/12207 as served on 2026-11-17, checks picture signatures on byte arrays, and reads `AsyncImageDownloader.java` to check the page step reads the preview once through `readLimited`. Like the other source checks it reads paths relative to the repository root, so run the tests from there.
- `HiddenImagesTest` (`src/test/java/.../util/HiddenImagesTest.java`, since 1.4.0.0) covers the hidden pictures: round trips for Imgur, clovi file and clovi post, no link characters in the code, a flipped bit rejected, pictures among ordinary text, clamping, the caption kept on rewrite, other sources staying tags, one picture order with visible tags, and until 1.6.0.0 the editor wiring (a source check of `NewBookEditScreenMixin`, removed in 1.6.0.0; the writer is now covered by `ImageWriterTest`). Two tests check the game itself rather than the mod: `vanillaServerKeepsEveryCharacter` runs Minecraft's `StringUtil.isAllowedChatCharacter` over a code, and `zeroIsZeroWidthInTheVanillaFont` reads `assets/minecraft/font/include/space.json` from the classpath, where the Minecraft jar provides it. If a game update changes either fact, these fail first; see [[Hide pictures as a caption with an invisible code]].

The release script has its own Python tests, `tools/test_publish_modrinth.py` (unittest, 18 tests at 1.4.0.0, unchanged since 1.3.2.1): `python -m unittest discover -s tools -p "test_*.py"`. History: 13 at 1.3.2.0; 18 at 1.3.2.1 (5 in the new `ChangelogSince` class for the release notes since the last upload, see [[v1.3.2.1 Release notes since the last upload]] and [[Release to Modrinth#Release notes since the last upload]]).

## Verification

- `build_local.py --test` ends with no failed tests and prints `built` for both jars.
- `mixin_smoke.py` prints `PASSED`.
- The CI run on `product` is green and the artifact holds two jars.

## Links

- [[Release to Modrinth]]
- [[Stendhal Compatibility]]
- [[Support Scribble as a soft Pseudo dependency]]
- [[Module Layout]]
- [[v1.5.0.0 Quality rework, Scribble, animated GIFs]]
- [[v1.6.0.0 Compatibility toggle]]
