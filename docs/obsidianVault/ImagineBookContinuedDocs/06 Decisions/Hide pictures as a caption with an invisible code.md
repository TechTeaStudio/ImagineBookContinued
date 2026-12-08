---
type: decision
status: active
priority: high
tags: [adr, wire-format, links, servers]
aliases: [Hidden links, Hidden pictures, Invisible code]
summary: "Since 1.4.0.0, with the Hide link switch on (off by default), the editor writes an Imgur or clovi picture as a visible caption followed by a binary code of U+200C and spaces, which a vanilla server keeps and the vanilla font draws as blank space, so the page holds no link, domain or tag. Built after PepeLand refused books even with the 1.3.x link codes. A registry service, denser invisible characters and arbitrary links in hidden form were rejected. Older versions cannot read it; the format is versioned and CRC-checked."
related:
  - "[[v1.4.0.0 Hidden links]]"
  - "[[Store link codes, not pictures, in book text]]"
  - "[[Fade tags in the editor, hide them in the reader]]"
  - "[[Module Layout]]"
  - "[[Build and Test]]"
created: 2026-11-24
updated: 2026-11-24
---

# Hide pictures as a caption with an invisible code

## Status

Accepted in v1.4.0.0. In force, off by default. Committed as `bf094f1` and tagged `v1.4.0.0` on 2026-11-24; the Modrinth result of the tag run is not checked. Not checked in game and not yet tried on PepeLand ([[v1.4.0.0 Hidden links]]).

## Context

- On 2026-11-24 the owner reported that the PepeLand server still refuses books with pictures, even with the link codes of 1.3.x ([[Store link codes, not pictures, in book text]]): it "blocks all links in books". What exactly its filter matches is unknown.
- He asked for a fully client-side form: the book holds only a caption, and the mod fetches the picture itself.
- Findings from the Minecraft 26.3 code, before building:
  - In survival only the page text of a book reaches other players, so everything the mod needs has to live in that text.
  - The vanilla server drops only `§`, control characters and DEL from book text (`StringUtil.isAllowedChatCharacter`).
  - The vanilla font (`assets/minecraft/font/include/space.json`) defines only two spaces: U+0020, 4 px wide, and U+200C, 0 px. Every other "invisible" character falls through to Unifont and shows as a dashed box to players without the mod.
- The owner was told that PepeLand currently forbids pictures in books, that the hidden mode gets past its filter and puts his account at risk, and that a public "hide from the server" option may draw complaints. He chose to build it, off by default, with a tooltip saying to use it only where the server allows pictures.

## Options

### Keep visible tags with link codes

The 1.3.x form. PepeLand refuses it, so it does not answer the request. It stays the default.

### A registry service keyed by a token

The book holds a short token, a service maps it to the picture. Rejected: it needs hosting, moderation of what players register, a privacy answer for who looks up which token, and every book would depend on one service staying up.

### A denser invisible code

U+200B, U+200D or variation selectors would carry more bits per character. Rejected: the vanilla font has no entry for them, so readers without the mod see dashed boxes instead of blank space.

### Any link in hidden form

At one bit per character a 100-byte address is 800 characters, nearly a whole 1024-character page. Rejected: only sources with a short id are hidden, Imgur and clovi.

### A binary code of U+200C and space after a visible caption

The two characters a vanilla server keeps and the vanilla font draws as nothing or as a plain space. Chosen.

## Decision

With the "Hide link" switch on, the editor writes an Imgur or clovi picture as a visible caption followed by an invisible binary code; every other picture stays a visible tag.

- `util/HiddenImages.write(image, hide, defaultCaption)` gives the hidden form when `hide` is on and the link is `imgur:<id>`, `clovi:<id>` or `clovi:post/<number>`, with a base62 id of 1 to 31 characters (digits only for a post); otherwise the visible tag from `ImageData.bookString()`. A picture that already has a caption keeps it; a new one gets `imaginebook.hidden.caption` in the writer's language ("Picture", "Картинка", "Малюнок").
- The code is a marker, four U+200C and a space, then the fields MSB first, U+200C for 0 and a space for 1: version, caption length, source, id, position, size, rotation and a CRC-8. Field table in [[Module Layout#Hidden pictures]]; the class javadoc of `HiddenImages` is the source.
- The switch is `Config.Data.hideLinks`, false by default, saved in `imaginebook.json`. Its button sits in the last row of the control panel and carries the tooltip "Use it only where the server allows pictures in books".
- `ImageTags.find` lists visible tags and hidden pictures in one page order. That order is the picture index for `ImageSerializer.parseSafeModeImages`, `ImageTags.replace`, `strip` and the editor fade.

## Consequences

### Positive

- After the caption the page holds only U+200C and spaces: no link, no domain, no colon, dot, slash, bracket or comma (`HiddenImagesTest.bookTextCarriesNoLink`, `afterTheCaptionOnlyInvisibleCharacters`).
- Both game facts are pinned against the game itself: `vanillaServerKeepsEveryCharacter` runs `StringUtil.isAllowedChatCharacter` over a code, `zeroIsZeroWidthInTheVanillaFont` reads `space.json` from the classpath. A game update that changes either fails the tests.
- Players without the mod see the caption and blank-looking space. Players with 1.4.0.0 see the picture: the reader strips caption and code, the editor fades them like a tag ([[Fade tags in the editor, hide them in the reader]]).
- The CRC rejects a damaged code, every single flipped bit included (`oneFlippedBitIsRejected`), so damage loses the picture instead of showing a wrong one. Stray spaces and U+200C in ordinary text are not taken for a picture.
- Visible tags and hidden pictures mix on one page; Remove deletes caption and code together.

### Trade-offs accepted

- **Length.** An Imgur picture with a 7-character id takes 122 characters (5 for the marker, 117 bits), about two blank-looking book lines; a clovi post with a 5-digit number takes 110. A visible Imgur tag is about 30.
- **Older versions.** ImagineBook before 1.4.0.0, the original mod and other 26.x ports included, cannot read it: they show the caption and blank space, no picture.
- **Fragile while editing.** Typing or deleting a character inside the code, right after the caption, breaks that picture; the caption stays as plain text. This is the hazard that kept tags visible in the editor ([[Fade tags in the editor, hide them in the reader#Alternatives considered]]), accepted here because the switch is opt-in.
- **The switch is global and acts on write.** Pressing it rewrites the selected picture at once. Other pictures take the current form the next time they are added or edited, because every write goes through `imaginebook$write`.
- **Precision.** x and y are whole pixels clamped to -512..511, width and height whole percent up to 1023, rotation whole degrees; a visible tag keeps two decimals. A caption is cut to 127 characters.
- **Only Imgur and clovi.** `u:` codes, `res:` and plain links stay visible tags with the switch on.
- **Wire format.** Never change a field without a new value in the 3-bit version field. Readers take version 1 only and skip any other code, so a new layout under a new version is ignored by old readers instead of misread.
- **Unknown server behaviour.** Whether PepeLand's filter also strips unusual characters or trailing spaces is not known. If it does, the CRC rejects the code and only the caption remains.
- **Use against a server's rules** is the player's choice; the default and the tooltip say where it belongs.

## References

- Version: 1.4.0.0, `CHANGELOG.md` ("Hidden links, off by default")
- Repository files: `src/main/java/io/github/jumperonjava/imaginebook/util/HiddenImages.java` (bit layout in the class javadoc), `util/ImageTags.java`, `ImageSerializer.java`, `Config.java`, `image/ImageData.java`, `mixin/NewBookEditScreenMixin.java`, `util/ControlPanelLayout.java`, `src/test/java/io/github/jumperonjava/imaginebook/util/HiddenImagesTest.java`
- Game: Minecraft 26.3, `assets/minecraft/font/include/space.json`, `net.minecraft.util.StringUtil.isAllowedChatCharacter`
- Related notes: [[v1.4.0.0 Hidden links]], [[Store link codes, not pictures, in book text]], [[Fade tags in the editor, hide them in the reader]], [[Module Layout]], [[Build and Test]]
