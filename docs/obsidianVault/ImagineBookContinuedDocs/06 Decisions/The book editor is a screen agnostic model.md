---
type: decision
status: active
priority: high
tags: [adr, editor, mixin]
aliases: [BookImageEditor, Screen-agnostic editor, Pure editor model]
summary: "Since 1.5.0.0 the book editor is a pure, screen-agnostic model, editor/BookImageEditor: per-page pictures, selection, drag, add/remove/mutate with a page-length guard, scroll math and the error state, with no Minecraft screen type. The vanilla editor (NewBookEditScreenMixin) and the Scribble editor (ScribbleBookEditScreenMixin) are thin adapters over it. BookImageEditorTest covers it. It carries fixes: bracket text no longer mistaken for a picture, a page-full refusal instead of a truncated tag, selection reset on page turn, rotation scroll steps of 15 and 90, the link applied on commit, no NaN on zero-size scroll."
related:
  - "[[v1.5.0.0 Quality rework, Scribble, animated GIFs]]"
  - "[[Support Scribble as a soft Pseudo dependency]]"
  - "[[Store link codes, not pictures, in book text]]"
  - "[[Hide pictures as a caption with an invisible code]]"
  - "[[Module Layout]]"
  - "[[Build and Test]]"
created: 2026-12-08
updated: 2026-12-08
---

# The book editor is a screen agnostic model

## Status

Accepted in v1.5.0.0. In force. Covered by `BookImageEditorTest`; the owner's in-game check of the editor is open ([[v1.5.0.0 Quality rework, Scribble, animated GIFs]]).

## Context

Through 1.4.0.0 the whole editor lived inside `NewBookEditScreenMixin`: parsing the page, selection, drag, every size and position change, the scroll math and the error handling were tangled with the vanilla `BookEditScreen` widgets. That had two costs. It could only be tested by opening a book, so a handful of behaviours were wrong (listed below), and it could not be reused: supporting Scribble's editor ([[Support Scribble as a soft Pseudo dependency]]) would have meant copying all of it onto a different screen.

## Decision

Lift the editor into a pure model, `editor/BookImageEditor`, that knows nothing of any Minecraft screen; make the vanilla and Scribble editors thin adapters over it.

- The model holds the current page through a `Page` interface (`text()`, `setText()`, `limit()`), a `writer` that turns an `ImageData` into page text (visible tag or hidden form), and two functions for a picture's native width and height. It owns the parsed picture list, the selected and dragged index, the drag remainder, and the error key and arguments. It exposes `images`, `select`/`deselect`, `indexAt`/`selectAt`, `startDrag`/`drag`/`endDrag`, `pageChanged`, `add`/`remove`/`mutate`, `setLink`, `setX/Y/WidthPercent/HeightPercent/Rotation`, `nudge`, `scaleAt` and the error state, plus the static `scrollStep` and `rotationStep`.
- `mixin/NewBookEditScreenMixin` owns the vanilla widgets and forwards to the model; `mixin/scribble/ScribbleBookEditScreenMixin` does the same for Scribble's screen, one model per visible page. Editor logic lives in the model, not the mixins.

### Fixes the model carries

Writing the behaviour as a tested model fixed, each pinned by `BookImageEditorTest`:

- `[1]` or `[120,64,-300]` is no longer mistaken for a picture; the picture list and `mutate` count only real image tags, through `ImageTags` (the prefix guard).
- Adding or moving a picture on a full page is refused with a message (`imaginebook.error.page_full`) instead of letting the text box cut the page and leave half a tag. `write` checks the page limit before it commits.
- Turning the page clears selection and drag (`pageChanged`), so Remove deletes the picture meant, not the previous page's selection.
- Rotation by the wheel steps by 15 and 90 degrees (`rotationStep`), not 25 and 125.
- A typed link is applied once, on commit (Enter, paste, leaving the field), not on every keystroke (`setLink`), so a half-typed address does not start a download.
- A scroll over a zero-size picture no longer produces NaN; `scaleAt` grows a too-small picture by one pixel instead of multiplying by a degenerate factor.

## Consequences

### Positive

- The editor's logic is unit-tested headless (`BookImageEditorTest`), so the fixes above have regression guards and future changes are checkable without a client.
- The same model serves two screens, so Scribble support is an adapter, not a second copy.
- The mixins shrink to widget plumbing: build the controls, read and show fields, forward mouse and scroll to the model.

### Trade-offs accepted

- The model needs native width and height injected, because it must not touch textures; the adapter supplies them from the drawable's size.
- `Page` abstracts the page text, so an adapter must map its screen's page to that interface (the Scribble bridge does this through `compat/ScribblePages`).
- The error state lives in the model and is drawn by the adapter, one more thing the adapter must render.

## Alternatives considered

- **Keep the logic in the vanilla mixin and copy it for Scribble.** Not chosen: two copies of untested editor logic to keep in step, and the defects would have been duplicated.
- **A shared static utility class instead of an object.** Not chosen: the editor has per-page state (selection, drag, error), which an object per page holds cleanly and the Scribble screen needs one of per visible slot.

## References

- Version: 1.5.0.0, `CHANGELOG.md` ("the editor is now a tested, screen-agnostic model", and the editor fixes)
- Repository files: `src/main/java/io/github/jumperonjava/imaginebook/editor/BookImageEditor.java`, `mixin/NewBookEditScreenMixin.java`, `mixin/scribble/ScribbleBookEditScreenMixin.java`, `util/ImageTags.java`, `src/test/java/io/github/jumperonjava/imaginebook/editor/BookImageEditorTest.java`
- Related notes: [[v1.5.0.0 Quality rework, Scribble, animated GIFs]], [[Support Scribble as a soft Pseudo dependency]], [[Store link codes, not pictures, in book text]], [[Module Layout]], [[Build and Test]]
