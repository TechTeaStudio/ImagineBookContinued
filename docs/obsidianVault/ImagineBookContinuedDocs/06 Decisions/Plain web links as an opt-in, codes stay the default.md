---
type: decision
status: active
priority: high
tags: [adr, links, compatibility, wire-format]
aliases: [Compatibility toggle, compatLinks]
summary: "A Compatible toggle, off by default, makes the editor write every picture as a tag with its plain web address, so the original ImagineBook and other forks show it; link codes stay the default because plain links may be refused by servers that filter links."
related:
  - "[[v1.6.0.0 Compatibility toggle]]"
  - "[[Store link codes, not pictures, in book text]]"
  - "[[Hide pictures as a caption with an invisible code]]"
  - "[[The book editor is a screen agnostic model]]"
  - "[[Module Layout]]"
created: 2026-12-17
updated: 2026-12-17
---

# Plain web links as an opt-in, codes stay the default

## Status

Accepted in v1.6.0.0.

## Context

Since 1.3.1.0 the editor writes a link code (`imgur:`, `clovi:`, `u:`) instead of the web address, and since 1.4.0.0 it can write a hidden picture ([[Store link codes, not pictures, in book text]], [[Hide pictures as a caption with an invisible code]]). Only this fork reads either form. The owner reported that his pictures do not show for players running the original ImagineBook or another fork, and asked for a switch that keeps books readable by them.

## Decision

A "Compatible" toggle beside the book, off by default (`Config.Data.compatLinks`), makes the editor write every picture as a visible tag with the plain web address.

- One pure function decides the page text: `util/ImageWriter.write(image, hide, compat, caption)`. With `compat` off it is `HiddenImages.write` as before; with it on it decodes the link with `LinkCodes.decode` and writes the tag with that address. Both editors (vanilla `NewBookEditScreenMixin` and `scribble.ScribbleBookEditScreenMixin`) use it as the model's writer; `BookImageEditor` is unchanged.
- Existing coded or hidden pictures are not rewritten in bulk; one is converted the moment the editor rewrites it (moved, resized, rotated, or selected when the toggle is pressed).
- An address containing `[`, `]` or whitespace keeps its code, since a plain tag with those characters would not be found again by `ImageTags.PATTERN`.
- While compat is on the Hide link button is greyed: a hidden picture is a form only this fork reads.

## Consequences

### Positive

- Books written with the toggle on show their pictures in the original ImagineBook and in other forks that read `http(s)` tags.
- The rule lives in one pure, tested class (`ImageWriterTest`), shared by both editors.

### Trade-offs accepted

- A plain address is exactly what servers that filter links refuse; that is why codes stay the default and the tooltip says so.
- `clovi:post/<number>` becomes its page address, `https://clovi.ru/post/<number>`; this fork follows the page's preview picture ([[Follow a page's preview picture once]]), other mods cannot and show nothing.
- Old pictures stay coded until each one is touched.

## Alternatives considered

- **Plain links as the default.** Not chosen: it brings back the server refusals that link codes fixed in 1.3.1.0.
- **Converting every picture on the page or in the book at once.** Not chosen: a bulk rewrite can push a page past its limit and changes text the player did not touch; conversion on edit goes through the model's page-limit check.

## References

- Commit: `v1.6.0.0` (not committed at the time of writing)
- Repository files: `src/main/java/io/github/jumperonjava/imaginebook/util/ImageWriter.java`, `Config.java`, `mixin/NewBookEditScreenMixin.java`, `mixin/scribble/ScribbleBookEditScreenMixin.java`, `util/ControlPanelLayout.java`, `src/test/java/io/github/jumperonjava/imaginebook/util/ImageWriterTest.java`
- Related notes: [[v1.6.0.0 Compatibility toggle]], [[Module Layout]]
