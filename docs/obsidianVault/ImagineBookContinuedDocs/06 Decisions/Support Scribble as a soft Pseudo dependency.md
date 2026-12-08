---
type: decision
status: active
priority: high
tags: [adr, scribble, mixin, compatibility]
aliases: [Scribble support, Pseudo mixins, Scribble compatibility]
summary: "Since 1.5.0.0 pictures show and can be placed inside the Scribble mod's book editor and reader, which replace the vanilla book screens. The two mixin/scribble mixins are @Pseudo @Mixin(remap=false) against me.chrr.scribble, a soft dependency: they apply only when Scribble is present and are skipped with two harmless WARN lines when it is not, so defaultRequire stays 1. They compile against compileOnly maven.modrinth:scribble:2.1.0+mc26.3 (a cached jar on the compile path), and the shipped jar contains no me/chrr class. compat/ScribblePages bridges Scribble's styled pages so formatting survives."
related:
  - "[[v1.5.0.0 Quality rework, Scribble, animated GIFs]]"
  - "[[The book editor is a screen agnostic model]]"
  - "[[Stendhal Compatibility]]"
  - "[[Hook Screen.init instead of BookEditScreen.init]]"
  - "[[Module Layout]]"
  - "[[Build and Test]]"
created: 2026-12-08
updated: 2026-12-08
---

# Support Scribble as a soft Pseudo dependency

## Status

Accepted in v1.5.0.0. In force, optional and never bundled. The Mixin smoke with `--scribble` passes; the owner's in-game checks of Scribble (pixel alignment on one and two pages, the center-GUI, the control panel on the wider Scribble book, Scribble and Stendhal together) are open ([[v1.5.0.0 Quality rework, Scribble, animated GIFs]]).

## Context

Scribble is a book-formatting mod that, unlike Stendhal, replaces the vanilla book screens entirely with its own `me.chrr.scribble.screen.ScribbleBookEditScreen` and `ScribbleBookViewScreen`. ImagineBook's mixins target the vanilla `BookEditScreen` and `BookViewScreen`, so with Scribble installed the vanilla screens never open and no pictures appear. A player who uses Scribble lost ImagineBook entirely. The fix must not make Scribble a requirement, must not crash when Scribble is absent, and must keep `defaultRequire: 1`, which turns any missed injection into a class-load crash.

## Decision

Add mixins that target Scribble's screens as a soft `@Pseudo` dependency, adapt them over the shared editor model, and bridge Scribble's styled pages.

- `mixin/scribble/ScribbleBookEditScreenMixin` and `ScribbleBookViewScreenMixin` are `@Pseudo @Mixin(targets = "me.chrr.scribble...", remap = false)`. `@Pseudo` means the target may be absent: when Scribble is not loaded the mixins simply do not apply, and `defaultRequire: 1` does not force them. They log two harmless WARN lines in that case.
- They compile against `compileOnly 'maven.modrinth:scribble:2.1.0+mc26.3'`. The local build adds the cached Scribble jar in `tools/.cache/` to the compile classpath (`tools/build_local.py`); because the dependency is compile-only, the built mod jar contains no `me/chrr` class, so Scribble is never bundled.
- The editor mixin is a thin adapter over `editor/BookImageEditor`, exactly as the vanilla `NewBookEditScreenMixin` is ([[The book editor is a screen agnostic model]]); it reuses `ControlPanelLayout`, `ui/ControlButton`, `LinkCodes`, `HiddenImages` and `ImageFit`. Scribble shows one or two pages side by side, so it keeps one editor per visible page and the controls act on the page whose picture was clicked, or else the one being typed in.
- `compat/ScribblePages` bridges a Scribble page to a `BookImageEditor.Page`: it gives the editor the plain text and applies each picture edit as one range replacement inside the `StyledText` (`subText` + `insert`), so every other styled run, hex colours included, survives exactly; the page limit subtracts the formatting overhead. A first version round-tripped the whole page through `getAsFormattedStringLossy`, which dropped hex colours; it was replaced before release. It also maps each visible slot to where the vanilla 192-wide book would sit (`PAGE_STEP` 126 apart), so a picture keeps the place it has on the vanilla screens.
- `textAreas` is indexed by the visible slot, not the page number.

## Consequences

### Positive

- Scribble users get pictures in both the editor and the reader, placed and shown as on the vanilla screens.
- Scribble stays optional: absent, the mixins are skipped and nothing changes; present, they apply. The shipped jar carries no Scribble class, so no licensing or bundling question.
- The `--scribble` Mixin smoke run loads Scribble and verifies the optional mixins apply; without the flag the run is unchanged.
- Formatting survives because the bridge round-trips through Scribble's own styled-text conversion.

### Trade-offs accepted

- The mixins are pinned to Scribble's class and method names (`ScribbleBookScreen`, `RichEditBox`, `textAreas`, `lastFocusedEditBox`, `getBackgroundX/Y`, `pagesToShow`); a Scribble update can break them, and because they are `@Pseudo` a rename fails silently rather than at class load, so the `--scribble` smoke run is the guard.
- Two WARN lines in the log when Scribble is absent, accepted as harmless.
- A cached Scribble jar must be kept in `tools/.cache/` for the local build; CI does not load Scribble on the Gradle classpath.
- The two-page layout needs a per-slot editor and slot-to-origin mapping, more moving parts than the single vanilla screen.

## Alternatives considered

- **Require Scribble, or bundle it.** Not chosen: most players do not use Scribble, and bundling another author's mod raises a licensing and update burden.
- **A normal (non-`@Pseudo`) mixin on Scribble's class.** Not chosen: with `defaultRequire: 1` it would crash the game whenever Scribble is absent, which is the common case.
- **Reuse the vanilla screen mixins.** Not possible: Scribble replaces the vanilla screens, so they never open.

## References

- Version: 1.5.0.0, `CHANGELOG.md` ("Works with the Scribble book-formatting mod")
- Repository files: `src/main/java/io/github/jumperonjava/imaginebook/mixin/scribble/ScribbleBookEditScreenMixin.java`, `mixin/scribble/ScribbleBookViewScreenMixin.java`, `compat/ScribblePages.java`, `editor/BookImageEditor.java`, `src/main/resources/imaginebook.mixins.json`, `tools/build_local.py`, `tools/mixin_smoke.py`, `src/test/java/io/github/jumperonjava/imaginebook/compat/ScribblePagesTest.java`
- Related notes: [[v1.5.0.0 Quality rework, Scribble, animated GIFs]], [[The book editor is a screen agnostic model]], [[Stendhal Compatibility]], [[Module Layout]], [[Build and Test]]
