---
type: index
status: active
priority: medium
tags: [release, changelog, index]
aliases: []
summary: "Per-version change notes for ImagineBook Surpassed (ImagineBook Continued before 1.5.0.1), one note per version or version range."
related:
  - "[[Vault Map]]"
  - "[[v1.3.0.0 First release of the fork]]"
  - "[[v1.3.0.1 Modrinth releases from CI]]"
  - "[[v1.3.0.2 First Modrinth release]]"
  - "[[v1.3.0.3 Tags faded, controls beside the book]]"
  - "[[v1.3.1.0 Link codes instead of web addresses]]"
  - "[[v1.3.1.1 Bracket text and fitted pictures]]"
  - "[[v1.3.2.0 clovi.ru and page links]]"
  - "[[v1.3.2.1 Release notes since the last upload]]"
  - "[[v1.4.0.0 Hidden links]]"
  - "[[v1.5.0.0 Quality rework, Scribble, animated GIFs]]"
  - "[[v1.5.0.1 Renamed to ImagineBook Surpassed]]"
  - "[[v1.6.0.0 Compatibility toggle]]"
created: 2026-11-17
updated: 2026-12-17
---

# 05 Summaries

What shipped in each version. `CHANGELOG.md` in the repository stays the line-by-line source; these notes add context and follow-ups.

%% Begin Waypoint %%
%% End Waypoint %%

## Key documents

- [[v1.6.0.0 Compatibility toggle]]: a "Compatible" toggle, off by default, writes every picture as a tag with its plain web address so the original ImagineBook and other forks show it; coded and hidden pictures convert when edited, Hide link is greyed while it is on; 191 JUnit tests and the Mixin smoke with Stendhal and `--scribble` pass; not committed, not checked in game
- [[v1.5.0.1 Renamed to ImagineBook Surpassed]]: the mod is renamed from ImagineBook Continued to ImagineBook Surpassed; the jar becomes `imaginebook-surpassed-fabric-<VERSION>+26.3.jar`; mod id, config and cache folders, Modrinth slug (until 1.5.0.2 moved it to `imaginebook-surpassed`) and repository name stay; players delete the old continued jar when updating
- [[v1.5.0.0 Quality rework, Scribble, animated GIFs]]: a large quality rework against a competing 26.x port plus three features; the downloader becomes a pure state machine with a limiter, animated GIFs play through an `IBGIF1` cache container, the Scribble mod is supported as a soft `@Pseudo` dependency, and the editor is lifted into a tested screen-agnostic model carrying several editor fixes; styled `ControlButton` with tooltips; dead code removed; 177 JUnit tests and the Mixin smoke with Stendhal and with `--scribble` pass; the owner's in-game checks are open
- [[v1.4.0.0 Hidden links]]: a "Hide link" switch, off by default, writes Imgur and clovi pictures as a caption followed by an invisible code of U+200C and spaces, so the page holds no link; asked for after PepeLand refused books even with link codes; tests and the Mixin smoke with Stendhal pass; committed as `bf094f1` and tagged `v1.4.0.0` on 2026-11-24, Modrinth result not checked; not checked in game or on PepeLand
- [[v1.3.2.1 Release notes since the last upload]]: mod unchanged from 1.3.2.0; the release notes on Modrinth hold the `CHANGELOG.md` sections of every version since the last upload, so the never-uploaded 1.3.1.0, 1.3.1.1 and 1.3.2.0 reach players; `--dry-run --since` previews them; shorter Modrinth page text; released with the tag `v1.3.2.1` on 2026-11-18
- [[v1.3.2.0 clovi.ru and page links]]: clovi.ru links stored as `clovi:<file id>` or `clovi:post/<number>`; a link to a web page shows the page's preview picture (`og:image`, else `twitter:image`), followed once under the same limits and cached under the page's address; Imgur album and gallery links stay page links instead of dead `i.imgur.com` addresses; carries the fixes of 1.3.1.1 and the link codes of 1.3.1.0; checked in game by the owner on 2026-11-18; committed as `ef44923`, never uploaded on its own, ships as 1.3.2.1
- [[v1.3.1.1 Bracket text and fitted pictures]]: bracketed text such as `[1]` no longer breaks pictures (tags counted by `ImageTags`, link part without commas, brackets or whitespace); new pictures start on the page text area and shrink to fit it; the size-limit log says 8 MB; committed as `584def6`, never released, superseded by 1.3.2.0 (archived)
- [[v1.3.1.0 Link codes instead of web addresses]]: books store `imgur:<id>` or `u:<base64url>` instead of the web address, so servers that filter links accept them; versions before 1.3.1.0 cannot read the codes; committed as `a5bc93c`, never released, superseded by 1.3.1.1 (archived)
- [[v1.3.0.3 Tags faded, controls beside the book]]: image tags hidden in the reader and faded in the editor; the image controls moved to a panel beside the book, clear of Stendhal's toolbar; tagged `v1.3.0.3` on 2026-11-17
- [[v1.3.0.2 First Modrinth release]]: mod unchanged; fixes the CI Mixin check that stopped 1.3.0.1; the first version on Modrinth, released 2026-11-17
- [[v1.3.0.1 Modrinth releases from CI]]: mod unchanged; releases published to Modrinth from a version tag by `tools/publish_modrinth.py`; never released (archived)
- [[v1.3.0.0 First release of the fork]]: Stendhal crash fix, download timeouts and backoff, single Fabric 26.3 target

## Status

- Covered: 1.3.0.0, the first release of the fork; 1.3.0.1, which added publishing from CI but was never released; 1.3.0.2, the first version on Modrinth, released 2026-11-17; 1.3.0.3, the fixes from the owner's in-game test of 1.3.0.2 with Stendhal, pushed and tagged `v1.3.0.3` on commit `b059d7b` on 2026-11-17; 1.3.1.0, link codes instead of web addresses, committed as `a5bc93c` and superseded before release; 1.3.1.1, fixes for bracketed text and fitted new pictures on top of the link codes, committed as `584def6` and superseded before release; 1.3.2.0, clovi.ru codes and page links on top of both, checked in game by the owner on 2026-11-18 and committed as `ef44923`, never uploaded on its own; 1.3.2.1, the same mod code with release notes that cover every version since the last upload (1.3.0.3), released with the tag `v1.3.2.1` on 2026-11-18; 1.4.0.0, hidden links, committed as `bf094f1`, pushed to `main` and `product` and tagged `v1.4.0.0` on 2026-11-24, with the Modrinth result of the tag run not yet checked, and not yet checked in game or on PepeLand; 1.5.0.0, a large quality rework with the pure download state machine and limiter, animated GIFs, Scribble support and the screen-agnostic editor model, with 177 JUnit tests and the Mixin smoke green (Stendhal and `--scribble`) and the owner's in-game checks open; 1.5.0.1, the rename to ImagineBook Surpassed; 1.6.0.0, the current version, the Compatible toggle, not committed yet and not checked in game.
- Upstream history before the fork (1.2.9 and earlier) is summarised only as the starting point inside the 1.3.0.0 note.

## All notes

```dataview
TABLE WITHOUT ID file.link AS "Note", summary AS "Summary", updated AS "Updated"
FROM "05 Summaries"
WHERE file.name != this.file.name
SORT file.name DESC
```
