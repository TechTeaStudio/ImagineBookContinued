---
type: decision
status: active
priority: high
tags: [adr, downloader, resolvers, reliability]
aliases: [DownloadManager, Download limiter, Pure downloader]
summary: "Since 1.5.0.0 the download logic is a pure, screen- and network-free state machine, resolvers/DownloadManager (one state per address, SHA-1 full-URI cache key, retry timing, a limiter), with IO injected; resolvers/AsyncImageDownloader is a thin Minecraft and HTTP adapter. The limiter caps concurrent downloads, cached textures (LRU), download bytes, image dimension and GIF frames, all in Config.Data. Fixes double downloads, a dead SIZE_ERROR, cache-key collisions, workers dying on Error and full-resolution caching. DownloadManagerTest covers it headless."
related:
  - "[[v1.5.0.0 Quality rework, Scribble, animated GIFs]]"
  - "[[The IBGIF1 animated GIF cache format]]"
  - "[[Follow a page's preview picture once]]"
  - "[[Module Layout]]"
  - "[[Build and Test]]"
created: 2026-12-08
updated: 2026-12-08
---

# The downloader is a pure state machine with a limiter

## Status

Accepted in v1.5.0.0. In force. Shipped with 177 JUnit tests and the Mixin smoke green; the owner's in-game check is still open ([[v1.5.0.0 Quality rework, Scribble, animated GIFs]]).

## Context

The 1.3.x downloader put every decision in `AsyncImageDownloader`: a single daemon thread, retry timing, the size limit and the page-preview step all mixed with the Minecraft and HTTP calls, so the behaviour could only be checked by downloading. Measured against a competing 26.x port, it had real defects:

- a picture could be downloaded twice when two frames asked for it before the first finished;
- `size_error.png` was reached on one path but never cleared or retried, so an address that briefly went oversize stayed dead;
- two addresses that differed only in their query string shared one cache file, so one could show the other's picture;
- an `Error` (not an `Exception`) on the worker thread killed it, and no later picture downloaded;
- the full-resolution picture was cached, so one large photo could eat memory, and nothing capped how many textures stayed loaded.

## Decision

Split the downloader in two: a pure decision core and a thin adapter.

- `resolvers/DownloadManager` is a screen- and network-free state machine. One `Entry` per address with a state (`QUEUED`, `DOWNLOADING`, `READY`, `FAILED`, `OVERSIZE`), failure count, timestamps and an order counter. IO is injected: a `Fetcher`, a `LongSupplier` clock, a `RetryPolicy`, the `Limits` and an `evicted` callback. `request(uri)` is called on every frame a picture is drawn and returns its state; `take()` hands a worker the next queued address under the concurrency cap; `download(uri)` fetches, converts and atomically moves the file; `finish`, `discard` and `evictLeastRecentlyUsed` keep the states. `DownloadManagerTest` drives it with a fake fetcher and clock, no network.
- `resolvers/AsyncImageDownloader` is the Minecraft and HTTP adapter: it opens connections (10 s connect, 15 s read, a User-Agent), runs a worker pool of `maxConcurrentDownloads` daemon threads, registers textures and holds the placeholder drawables. Every decision is the manager's.

### The cache key and the atomic file

The cache file is one per SHA-1 of the whole address (`DownloadManager.key`), so a query string or a port gives another file and the 1.3.x collision is gone. A file written by an earlier version, named after the host and the path hash, is still used for an address with no query, the only kind it named unambiguously. A download is written to a `<key>.part` file and moved with `ATOMIC_MOVE`, so a half-written file is never read as `READY`.

### The limiter

The caps live in `Config.Data`, read once and cached:

- `maxConcurrentDownloads` (3): worker pool size and the `take()` cap;
- `maxCachedImages` (256): LRU eviction, and the eviction releases the texture through the `evicted` callback;
- `maxDownloadBytes` (8 MB): an early reject on the declared `Content-Length` and a streaming cap while reading;
- `maxImageDimension` (1024): the longest side of a cached picture; a larger picture is subsampled while decoding and scaled on the worker before caching;
- `maxGifFrames` (240): passed on to [[The IBGIF1 animated GIF cache format|GifAnimation]].

`OVERSIZE` is terminal and never retried; `FAILED` returns to `QUEUED` when `RetryPolicy` allows (3 attempts, 30 s then 60 s). A queued address no page has asked for in `STALE_MILLIS` (5 s) is dropped: the book was closed.

## Consequences

### Positive

- The decision logic is unit-tested headless (`DownloadManagerTest`), the hard part of the old code to verify.
- Every listed defect is fixed and pinned: one state per address removes the double download, the full-URI key removes the collision, `OVERSIZE` and the retry states give a clear dead and retried path, `download` catches `Throwable` so a worker survives an `Error`, and the dimension cap plus LRU eviction bound memory.
- The page-preview step ([[Follow a page's preview picture once]]) and the GIF path are called from `download`, so the manager stays the one place the fetch flow lives.

### Trade-offs accepted

- Big pictures are subsampled and scaled, so a cached picture is not the original pixels; the longest side is capped at `maxImageDimension`.
- The adapter and the manager must agree on the cache-file name (`DownloadManager.key`/`newFile`); the adapter builds texture identifiers from the same key.
- More threads than the single 1.3.x daemon, bounded by `maxConcurrentDownloads`.

## Alternatives considered

- **Keep the decisions in the adapter, add tests around it.** Not chosen: the network and Minecraft calls cannot be driven in a unit test without a running client, which is exactly why the old defects went unseen.
- **A hash of the address without the query as the key.** Not chosen: it is the 1.3.x behaviour that caused the collision; the full URI is hashed instead.

## References

- Version: 1.5.0.0, `CHANGELOG.md` ("Download limiter and reliability")
- Repository files: `src/main/java/io/github/jumperonjava/imaginebook/resolvers/DownloadManager.java`, `resolvers/AsyncImageDownloader.java`, `resolvers/RetryPolicy.java`, `Config.java`, `src/test/java/io/github/jumperonjava/imaginebook/resolvers/DownloadManagerTest.java`
- Related notes: [[v1.5.0.0 Quality rework, Scribble, animated GIFs]], [[The IBGIF1 animated GIF cache format]], [[Follow a page's preview picture once]], [[Module Layout]], [[Build and Test]]
