---
type: index
status: active
priority: high
tags: [vault, map, system]
aliases: []
summary: "Top-level orientation for the ImagineBook Surpassed vault (named ImagineBook Continued before 1.5.0.1): the project at a glance, folders, conventions and where to start."
related:
  - "[[Module Layout]]"
  - "[[Stendhal Compatibility]]"
  - "[[Build and Test]]"
  - "[[Release to Modrinth]]"
  - "[[v1.5.0.0 Quality rework, Scribble, animated GIFs]]"
  - "[[v1.5.0.1 Renamed to ImagineBook Surpassed]]"
  - "[[Store link codes, not pictures, in book text]]"
  - "[[Support Scribble as a soft Pseudo dependency]]"
  - "[[The downloader is a pure state machine with a limiter]]"
  - "[[v1.6.0.0 Compatibility toggle]]"
  - "[[Plain web links as an opt-in, codes stay the default]]"
created: 2026-11-17
updated: 2026-12-17
---

# Vault Map

Where things live in the ImagineBook Surpassed vault. The vault folder keeps its old name, `ImagineBookContinuedDocs`. Skim this before creating a note, and prefer updating an existing note over adding a new one.

## Project at a glance

- **Name:** ImagineBook Surpassed (ImagineBook Continued until 1.5.0.1, see [[v1.5.0.1 Renamed to ImagineBook Surpassed]]), mod id `imaginebook`, a maintained fork by Tech Tea Studio.
- **Lineage:** ImagineBook by JavaJumper and Riflusso (https://github.com/JumperOnJava/ImagineBook), through the Minecraft 26.x port by Bratik17078 (https://github.com/Bratik17078/ImagineBook). `fabric.mod.json` lists JavaJumper and Riflusso as authors, Bratik17078 and Tech Tea Studio as contributors.
- **What it does:** adds images to book and quill and written books. An image is a text tag on the page, `[link,x,y,width%,height%,rotation]`. Since 1.3.1.0 the editor stores a web link as a code, `imgur:<id>` or `u:<base64url>`, and since 1.3.2.0 `clovi:<file id>` or `clovi:post/<number>`, so the book holds no web address; plain `http:` and `https:` links in older books still work, and `res:` takes a resource id. Since 1.3.2.0 a link to a web page shows the page's preview picture. Since 1.4.0.0 an Imgur or clovi picture can be written hidden instead, a visible caption followed by an invisible code of U+200C and spaces, when the "Hide link" switch is on (off by default). Since 1.5.0.0 animated GIFs play, pictures work inside the Scribble mod's book screens, and the downloader is a pure state machine with a configurable limiter. Since 1.6.0.0 a "Compatible" toggle (off by default) writes every picture as a tag with its plain web address, so the original ImagineBook and other forks show it. The mod is client-side only; other players who have it (1.3.1.0 or later for codes, 1.3.2.0 or later for clovi codes, 1.4.0.0 or later for hidden pictures) see the images, players without it see the tag text or, for a hidden picture, only the caption.
- **Target:** Minecraft 26.3 (unobfuscated, Mojang names at runtime), Fabric Loader 0.20.1, Fabric API, Java 25. Stendhal and Scribble are optional companion mods, both supported.
- **Licence:** LGPL-3.0-only (`LICENSE`).
- **Version:** single source is the `VERSION` file (1.6.0.0 now; 1.3.0.0 when this vault was created), odometer style, one digit per part. `VersionDriftTest` holds `build.gradle`, `fabric.mod.json`, `tools/build_local.py` and the newest `CHANGELOG.md` heading to it.
- **Branches:** day-to-day work on `main`, releases on `product`.
- **Distribution:** Modrinth, slug `imaginebook-surpassed`, URL https://modrinth.com/mod/imaginebook-surpassed (changed from `imaginebook-continued` on 2026-12-08, followed in the repo in 1.5.0.2).

## Where to start

| Need | Go to |
|---|---|
| Which class does what | [[Module Layout]] |
| How an image is stored in the book, the tag pattern, link codes | [[Module Layout#Tag pattern]], [[Module Layout#Wire format of the link part]], [[Store link codes, not pictures, in book text]] |
| Hidden pictures, their invisible code and the picture order | [[Module Layout#Hidden pictures]], [[Hide pictures as a caption with an invisible code]] |
| Why a link to a web page shows a picture | [[Follow a page's preview picture once]] |
| How downloads are bounded and made reliable | [[The downloader is a pure state machine with a limiter]] |
| How animated GIFs play and are cached | [[The IBGIF1 animated GIF cache format]] |
| How Scribble's book screens get pictures | [[Support Scribble as a soft Pseudo dependency]] |
| Pictures readable by the original ImagineBook and other forks, the Compatible toggle | [[Plain web links as an opt-in, codes stay the default]], [[v1.6.0.0 Compatibility toggle]] |
| Why the editor is a model shared by two screens | [[The book editor is a screen agnostic model]] |
| Why the editor widgets are added from `Screen`, the Stendhal crash | [[Stendhal Compatibility]] |
| Building, testing and the Mixin check, locally and in CI | [[Build and Test]] |
| Shipping a version | [[Release to Modrinth]] |
| What shipped in each version | [[05 Summaries]] |
| Why it is built this way | [[06 Decisions]] |

## Folder layout

| Folder | Purpose |
|---|---|
| `00 System` | This map and the Templater templates |
| `01 Architecture` | Module layout and the Stendhal compatibility design |
| `04 Operations` | Build, test and release runbooks |
| `05 Summaries` | Per-version change summaries |
| `06 Decisions` | ADR-style records, one decision per note |

Studio folders that do not apply here are left out: `02 Services` (a client mod, no backend services), `03 Plugins` (not a plugin host), `07 Meetings` (no meetings to record), `Inbox` and `Legacy`. When one of them starts to apply, add it together with its folder note.

## Conventions

### Frontmatter

Every note carries the studio schema and no other fields:

```yaml
type: project | note | decision | meeting | person | task | concept | index | summary | runbook
status: active | draft | blocked | archived | deprecated
priority: low | medium | high | critical
tags: []
aliases: []
summary: ""
related: []
created: YYYY-MM-DD
updated: YYYY-MM-DD
```

A superseded note gets `status: deprecated`, and its `summary` names the note that replaces it. Bump `updated` on every edit.

### Folder notes

Every folder has a folder note with the same name (`01 Architecture/01 Architecture.md`): a one-line purpose, a Waypoint block, key documents, status and a live Dataview table of the folder's notes.

### Waypoint

Navigation between the `%% Begin Waypoint %%` and `%% End Waypoint %%` markers is generated by the plugin. Never edit inside those markers.

### Writing

- No horizontal rules in note bodies; split sections with `##` and `###` headings.
- No long dashes; use a colon, a comma or a plain hyphen.
- Name the source file in the repository for every claim about behaviour, so a note can be checked against the code.
- Keep notes short: 500 to 1000 words, a project overview up to 1500.

### Plugins

Dataview, Folder notes, Metadata Menu, Obsidian Git, Linter, Omnisearch, Templater, Waypoint. The `.obsidian/` folder was copied from the Oxygen Rocket Calculator vault. Per-machine state (`.obsidian/workspace.json`) is kept out of git by the vault's own `.gitignore`.

### Templates

`00 System/Templates/` holds Note, Decision, Meeting and Runbook. Create notes through Templater and replace every `<% tp.* %>` placeholder before saving.

## Repository facts at a glance

- Local path `D:\Smth\Reps\TechTeaStudio\ImagineBook`; Gradle root project `ImagineBook-Surpassed`, group `com.techteastudio`.
- The GitHub repository `TechTeaStudio/ImagineBookContinued` is private and keeps its name; see [[Private repository, sources jar on every upload]].
- Release jars: `imaginebook-surpassed-fabric-<VERSION>+26.3.jar` and `imaginebook-surpassed-fabric-<VERSION>+26.3-sources.jar` in `build/libs/` (`imaginebook-continued-fabric-...` up to 1.5.0.0).
- Unchanged by the rename: mod id `imaginebook`, the config and cache folders, the Modrinth slug, the repository name.
