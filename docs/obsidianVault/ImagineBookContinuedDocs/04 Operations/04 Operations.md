---
type: index
status: active
priority: high
tags: [operations, runbooks, index]
aliases: []
summary: "Build, test and release runbooks for the mod: local Gradle-free build, Mixin checks, CI, and the tag-driven Modrinth release."
related:
  - "[[Vault Map]]"
  - "[[Build and Test]]"
  - "[[Release to Modrinth]]"
  - "[[Publish to Modrinth from version tags with an in-repo script]]"
  - "[[v1.5.0.0 Quality rework, Scribble, animated GIFs]]"
  - "[[v1.6.0.0 Compatibility toggle]]"
created: 2026-11-17
updated: 2026-12-17
---

# 04 Operations

How the mod is built, checked and shipped to players.

%% Begin Waypoint %%
%% End Waypoint %%

## Key documents

- [[Build and Test]]: `tools/build_local.py`, `tools/mixin_smoke.py`, the in-game test, Gradle and the CI workflow on `product`
- [[Release to Modrinth]]: version bump, commit, merge to `product`, `v<VERSION>` tag; CI publishes both jars to Modrinth with `tools/publish_modrinth.py` and creates the GitHub Release; release notes hold every version since the last upload, previewed with `--dry-run --since`; manual upload as the fallback

## Active decisions

- [[Private repository, sources jar on every upload]]
- [[Single Fabric 26.3 target]]
- [[Publish to Modrinth from version tags with an in-repo script]]

## Status

- Two runbooks, matching version 1.6.0.0 (191 JUnit tests, see [[v1.6.0.0 Compatibility toggle]], not committed yet). At 1.5.0.0 (177 JUnit tests, and the release script's 18 Python tests). The Mixin smoke passes with Stendhal and with `--scribble`. 1.5.0.0 is not released yet; it is tagged `v<VERSION>` on `product` when the owner asks (see [[v1.5.0.0 Quality rework, Scribble, animated GIFs]]).
- There is no version bump script yet; `VERSION` and `CHANGELOG.md` are edited by hand and `VersionDriftTest` checks them.

## All notes

```dataview
TABLE WITHOUT ID file.link AS "Note", summary AS "Summary", status AS "Status", updated AS "Updated"
FROM "04 Operations"
WHERE file.name != this.file.name
SORT file.name ASC
```
