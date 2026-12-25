# Testing & Verification Checklist

## Automated Unit Tests (PR Gate)

- `:catalog:stremio` — `StremioAddonNormalizerTest`, `StremioManifestParserTest`
- `:core:common` — `SafeUrlValidatorTest`
- `:identity` — `CandidateScorerTest`
- `:cloudstream:runtime` — `PackageVerifierTest`
- `:streams` — `StreamLogicTest`
- `:resolver` — `ResolverSchedulingTest`

## Android 12 (API 31) Manual & Integration Smoke Tests

### Homepage (Section 4.1.1)
- [ ] Featured backdrop hero, metadata, Watch and Save actions work with real catalogue data.
- [ ] Floating header overlays hero and falls back to solid surface header when no hero exists.
- [ ] Horizontal poster shelves render by default; Grid toggle, poster size, and label visibility work.
- [ ] Pinned collections render separately from Stremio catalogues.
- [ ] Continue Watching stays in Library's top row by default.
- [ ] Fixed 4-tab bottom bar (Home, Search, Library, Settings) respects gesture/nav insets.
- [ ] Pull-to-refresh fetches real catalogues; returning from another tab preserves scroll positions.
- [ ] Tested at 360dp, 393dp, 432dp widths and font scaling 1.0x / 1.3x.

### Stremio Catalogue
- [ ] At least two live addon manifest URLs added and previewed.
- [ ] Slow or failing addon never blocks other shelves.
- [ ] Stale cache displays subtle offline notice.
- [ ] Zero `/stream` or `/subtitles` requests made by catalogue engine.

### CloudStream Runtime (Phase 1 Gate)
- [ ] Real repository (`repo.json` + `plugins.json`) parsed.
- [ ] `.cs3` downloaded to temp file, SHA-256 verified, and atomically installed.
- [ ] Missing hash shows explicit unverified-package consent warning.
- [ ] At least one independent real `.cs3` provider completes `search → load → loadLinks`.
- [ ] Dynamic loading re-verified on release (R8 minified) build.

### Media3 Player
- [ ] HLS, progressive MP4, and supported MKV streams play.
- [ ] Header-protected streams succeed without leaking headers to subtitle hosts.
- [ ] Audio/subtitle track selection, delay, speed (0.5×–2×), aspect ratio, lock, and resume work.
- [ ] Expired URL (403) offers re-resolve without caching expired URL.
- [ ] Unsupported codec offers external player intent fallback.
