---
type: decision
status: active
priority: high
tags: [adr, gif, animation, cache, resolvers]
aliases: [IBGIF1, Animated GIF, GifAnimation]
summary: "Since 1.5.0.0 an animated GIF plays in a book. resolvers/GifAnimation (pure, JDK ImageIO) decodes every frame with disposal compositing, caps frames (maxGifFrames) and pixels (32 MP), and packs the frames into one cache file as an IBGIF1 container; image/AnimatedImage registers one texture per frame and cycles them by wall-clock time. Still images keep the plain-PNG cache path. One cache file per address is kept, not a folder of PNGs or a runtime decode. GifAnimationTest covers the pure parts."
related:
  - "[[v1.5.0.0 Quality rework, Scribble, animated GIFs]]"
  - "[[The downloader is a pure state machine with a limiter]]"
  - "[[Module Layout]]"
  - "[[Build and Test]]"
created: 2026-12-08
updated: 2026-12-08
---

# The IBGIF1 animated GIF cache format

## Status

Accepted in v1.5.0.0. In force. The pure decode and container are unit-tested; the owner's in-game check that an animation actually plays on screen is open ([[v1.5.0.0 Quality rework, Scribble, animated GIFs]]).

## Context

Until 1.5.0.0 a GIF was decoded like any still picture: only its first frame was read, re-encoded to PNG and cached, so animations never moved. Playing them needs every frame, and the download path is a pure state machine with IO injected ([[The downloader is a pure state machine with a limiter]]), so the frames have to be produced without Minecraft and stored in the one cache file that path already writes and moves atomically.

## Decision

Decode an animated GIF to whole frames in a pure helper and keep those frames in one cache file, a container tagged `IBGIF1`; register one texture per frame at load time and pick the frame by the clock.

- `resolvers/GifAnimation` is pure (JDK ImageIO, no Minecraft). `isAnimated(bytes)` is true only for a readable GIF with more than one frame; `decode` composites each frame over a canvas with correct disposal (`restoreToBackgroundColor` clears the patch, `restoreToPrevious` restores the canvas), scales the shown canvas to `maxImageDimension` and returns a `Frame(delayMillis, png)` list; `pack`/`unpack` are the container; `frameAt(starts, totalMillis, elapsed)` finds the frame for a time in an endless loop.
- The cache file is `"IBGIF1"`, the frame count, then for each frame its delay in milliseconds, its PNG length and the PNG, as big-endian ints. It is written by the same `DownloadManager.download` path as a still PNG, so one address is still one cache file and the atomic move is unchanged. The `download` path chooses `GifAnimation.pack(decode(...))` when `isAnimated`, else the plain `toCachedPng`.
- `image/AnimatedImage` registers one `Identifier` texture per frame, precomputes the frames' start times, and in `render` draws `frames.get(GifAnimation.frameAt(...))` by `System.currentTimeMillis()`, so every copy of the picture animates off the same wall clock. Stills (PNG, JPEG, WebP and single-frame GIF) keep the plain-PNG path and the plain `Image` unchanged.

### The caps

A long or large animation is refused before its pixels are decoded, like any oversize picture:

- `maxGifFrames` (default 240, in `Config.Data`): more frames throw `OversizeException`;
- the canvas before scaling, and all frames together after scaling, may hold at most `MAX_PIXELS` (32 MP); over it is terminal `OVERSIZE`, the size-error placeholder.

## Consequences

### Positive

- Animated GIFs play; the frame count and pixel budget keep a monstrous GIF from exhausting memory or the texture pool, consistent with the download limiter.
- The decode, compositing, container round trip and `frameAt` are unit-tested headless (`GifAnimationTest`); no running client is needed to check them.
- One cache file per address, so the cache layout, the SHA-1 key and the atomic move are the same for stills and animations.

### Trade-offs accepted

- One texture per frame is registered, so a many-frame animation holds many textures; the frame cap bounds it.
- The container is the mod's own format, not a standard one; `IBGIF1` in the magic lets a future layout bump the version.
- Frames are pre-rendered to full-canvas PNGs at cache time, trading cache size for a trivial render that only swaps a texture.

## Alternatives considered

- **Decode the GIF on every frame at render time.** Not chosen: decoding per frame on the render thread is far too slow, and the download path is where pixels are meant to be bounded.
- **A folder of PNGs per animation.** Not chosen: the cache is one file per address by SHA-1 key, and a folder breaks the atomic move and the eviction that frees one file.
- **Keep showing only the first frame.** Not chosen: it is the defect being fixed.

## References

- Version: 1.5.0.0, `CHANGELOG.md` ("Animated GIFs now play in books")
- Repository files: `src/main/java/io/github/jumperonjava/imaginebook/resolvers/GifAnimation.java`, `resolvers/DownloadManager.java`, `image/AnimatedImage.java`, `image/Image.java`, `src/test/java/io/github/jumperonjava/imaginebook/resolvers/GifAnimationTest.java`
- Related notes: [[v1.5.0.0 Quality rework, Scribble, animated GIFs]], [[The downloader is a pure state machine with a limiter]], [[Module Layout]], [[Build and Test]]
