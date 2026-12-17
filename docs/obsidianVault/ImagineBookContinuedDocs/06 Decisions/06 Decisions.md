---
type: index
status: active
priority: high
tags: [adr, decisions, index]
aliases: []
summary: "ADR-style decision records for ImagineBook Continued, one decision per note."
related:
  - "[[Vault Map]]"
  - "[[Module Layout]]"
  - "[[The downloader is a pure state machine with a limiter]]"
  - "[[Support Scribble as a soft Pseudo dependency]]"
  - "[[The book editor is a screen agnostic model]]"
  - "[[Plain web links as an opt-in, codes stay the default]]"
created: 2026-11-17
updated: 2026-12-17
---

# 06 Decisions

One decision per note. A replaced decision stays: it gets `status: deprecated`, and the new note links back to it.

%% Begin Waypoint %%
%% End Waypoint %%

## Key documents

- [[Hook Screen.init instead of BookEditScreen.init]]: editor widgets added after `Screen` calls `init()`, because Stendhal cancels `BookEditScreen.init()`
- [[Fade tags in the editor, hide them in the reader]]: tags stay in the page text; the reader strips them from the page it shows, the editor draws them at about 15 % alpha
- [[Store link codes, not pictures, in book text]]: the tag's link part is `imgur:<id>`, `clovi:<file id>`, `clovi:post/<number>` or `u:<base64url>`, never a web address, so servers that filter links accept the book; storing the picture itself does not fit in a book
- [[Hide pictures as a caption with an invisible code]]: with the "Hide link" switch on (off by default), an Imgur or clovi picture is a visible caption plus a binary code of U+200C and spaces, which a vanilla server keeps and the vanilla font draws as blank space; a registry service, denser invisible characters and arbitrary links in hidden form were rejected
- [[Follow a page's preview picture once]]: a download that is not a picture is followed once to the page's `og:image` (else `twitter:image`), http and https only, same limits, cached under the page's address; resolving post links at paste time in the editor was rejected
- [[The downloader is a pure state machine with a limiter]]: the download logic is a pure, screen- and network-free state machine with IO injected (one state per address, SHA-1 full-URI key, retry timing, a limiter for concurrency, cached textures, bytes, dimension and GIF frames); the thin adapter keeps only HTTP and Minecraft; fixes double downloads, a dead `SIZE_ERROR`, cache-key collisions, dying workers and full-res caching
- [[The IBGIF1 animated GIF cache format]]: an animated GIF is decoded to whole frames with disposal compositing, capped by frames and pixels, and packed into one cache file as an `IBGIF1` container; one texture per frame cycles by wall-clock time; decoding per render frame and a folder of PNGs were rejected
- [[Support Scribble as a soft Pseudo dependency]]: pictures work in the Scribble mod's book screens through `@Pseudo @Mixin(remap = false)` mixins over the shared editor model, compile-only against Scribble so the jar bundles nothing and an absent Scribble is skipped; requiring or bundling Scribble was rejected
- [[The book editor is a screen agnostic model]]: the editor is a pure model (`BookImageEditor`) with no Minecraft screen type, shared by the vanilla and Scribble editors and carrying several editor fixes; copying the logic per screen was rejected
- [[Plain web links as an opt-in, codes stay the default]]: a "Compatible" toggle, off by default, writes plain web addresses so other ImagineBook versions show the pictures; codes stay the default because servers that filter links may refuse plain ones; pictures convert when edited, not in bulk
- [[Single Fabric 26.3 target]]: one build, Fabric for Minecraft 26.3; other targets dropped, kept in git history
- [[Private repository, sources jar on every upload]]: LGPL-3.0 compliance while the repository is private
- [[Publish to Modrinth from version tags with an in-repo script]]: CI publishes only from a `v<VERSION>` tag, with the standard-library `tools/publish_modrinth.py` instead of a third-party action or Gradle plugin; since 1.3.2.1 the release notes hold every version since the last upload

## Status

- Thirteen decisions, all accepted and in force at version 1.6.0.0. The newest, plain web links as an opt-in, is not checked in game. The four from 1.5.0.0 (the pure download state machine and limiter, the `IBGIF1` animated-GIF format, Scribble soft `@Pseudo` support and the screen-agnostic editor model) ship with 177 JUnit tests and the Mixin smoke green, but the owner's in-game checks are open; hidden pictures (1.4.0.0) are still unchecked in game and on PepeLand.
- Nothing superseded yet. Revisit the sources jar decision if the repository goes public.

## Decisions in force

```dataview
TABLE WITHOUT ID file.link AS "Decision", summary AS "Summary", updated AS "Updated"
FROM "06 Decisions"
WHERE file.name != this.file.name AND type = "decision" AND status = "active"
SORT file.name ASC
```

## Superseded and archived

```dataview
TABLE WITHOUT ID file.link AS "Decision", summary AS "Summary", updated AS "Updated"
FROM "06 Decisions"
WHERE file.name != this.file.name AND (status = "deprecated" OR status = "archived")
SORT updated DESC
```
