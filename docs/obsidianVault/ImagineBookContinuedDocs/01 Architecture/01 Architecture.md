---
type: index
status: active
priority: high
tags: [architecture, index]
aliases: []
summary: "How ImagineBook Surpassed is built: the package and Mixin layout, and the Stendhal compatibility design."
related:
  - "[[Vault Map]]"
  - "[[Module Layout]]"
  - "[[Stendhal Compatibility]]"
  - "[[Support Scribble as a soft Pseudo dependency]]"
  - "[[The book editor is a screen agnostic model]]"
  - "[[Plain web links as an opt-in, codes stay the default]]"
created: 2026-11-17
updated: 2026-12-17
---

# 01 Architecture

How the mod is put together, and why its editor hooks sit where they do.

%% Begin Waypoint %%
%% End Waypoint %%

## Key documents

- [[Module Layout]]: every package and class under `io.github.jumperonjava.imaginebook`, the tag pattern, wire format and link codes (clovi included), hidden pictures and their bit layout, the shared picture order of `ImageTags.find`, the hide switch, the pure download state machine and limiter, animated GIFs, the screen-agnostic editor model, the compatibility writer (`ImageWriter`), new-picture fitting, the resolver map, the nine Mixins and their targets, the styled control button, MixinExtras
- [[Stendhal Compatibility]]: the `removeButton` crash, the `Screen.init` hook, null tolerance, the control panel that keeps clear of Stendhal's toolbar, how Scribble differs, and the checks that pin them

## Active decisions

- [[Hook Screen.init instead of BookEditScreen.init]]
- [[Fade tags in the editor, hide them in the reader]]
- [[Store link codes, not pictures, in book text]]
- [[Hide pictures as a caption with an invisible code]]
- [[Follow a page's preview picture once]]
- [[The downloader is a pure state machine with a limiter]]
- [[The IBGIF1 animated GIF cache format]]
- [[Support Scribble as a soft Pseudo dependency]]
- [[The book editor is a screen agnostic model]]
- [[Plain web links as an opt-in, codes stay the default]]
- [[Single Fabric 26.3 target]]

## Status

- Two notes, both active, matching version 1.6.0.0, the Compatible toggle that writes plain web addresses for other ImagineBook versions (see [[v1.6.0.0 Compatibility toggle]]; 191 JUnit tests and the Mixin smoke with Stendhal and `--scribble` pass, not checked in game). Before it, 1.5.0.0, a large quality rework that adds the pure download state machine and limiter, animated GIFs, Scribble support and the screen-agnostic editor model (see [[v1.5.0.0 Quality rework, Scribble, animated GIFs]]). 177 JUnit tests and the Mixin smoke with Stendhal and with `--scribble` pass; the owner's in-game checks are open.
- Checked in game: the owner checked 1.3.2.0 on 2026-11-18 and reported that it works. That covers the clovi codes and page previews, the link codes, narrowed tag pattern and fitted new pictures of 1.3.1.0 and 1.3.1.1, and the faded tags and side panel of 1.3.0.3 (see [[v1.3.2.0 clovi.ru and page links]]). The hidden pictures of 1.4.0.0 and everything in 1.5.0.0 are not checked in game yet.
- Open question: CI's Mixin smoke runs without Stendhal or Scribble; only the local `tools/mixin_smoke.py` loads Stendhal, and `--scribble` loads Scribble (see [[Stendhal Compatibility]]).

## All notes

```dataview
TABLE WITHOUT ID file.link AS "Note", summary AS "Summary", status AS "Status", updated AS "Updated"
FROM "01 Architecture"
WHERE file.name != this.file.name
SORT file.name ASC
```
