# Nuvio Android

Standalone Android streaming-discovery and playback application built with **Kotlin**, **Jetpack Compose**, **AndroidX Media3 ExoPlayer**, **Stremio catalogue addons**, and a **CloudStream extension runtime facade**.

## Architecture boundary

1. **Stremio addons** = universal catalogue and metadata only (`/manifest.json`, `/catalog/...`, `/meta/...`). Nuvio **never** calls Stremio `/stream` or `/subtitles` endpoints.
2. **CloudStream repositories & `.cs3` extensions** = streaming providers executed through the real CloudStream plugin host runtime (`recloudstream/cloudstream`).
3. **Nuvio** = canonical identity matching, candidate validation, bounded concurrent orchestration, unified stream filtering/sorting, library persistence, and Media3 ExoPlayer playback.

## GitHub Actions APK Build

1. Push this repository to GitHub (dedicated repo `Rashedul0103/Nuvio-Android` recommended).
2. Open the **Actions** tab and run **Android CI**.
3. When the job completes, download `nuvio-debug-apk-<run_number>` from **Artifacts**.
4. Extract and install on Android 12 (API 31) or higher (`minSdk = 26`, `targetSdk = 35`).

> **Honest status note:** `gradle-wrapper.jar` is not generated inside the web workspace because Java/Gradle are not installed there. Run `gradle wrapper --gradle-version 8.11.1` once locally or let `.github/workflows/android-ci.yml` execute using `gradle/actions/setup-gradle`. To execute third-party `.cs3` extensions dynamically, attach/pin the `recloudstream/cloudstream` host source per `docs/CLOUDSTREAM_RUNTIME.md` and pass Phase 1 before shipping a release build.

## Modules

- `:app` — Application entry, Compose theme tokens, navigation, Home/Search/Detail/Library/Settings/Addons/Extensions/Sources screens
- `:core:model` — Canonical content, identity, source, and provider models
- `:core:common` — Bounded concurrency, safe URL validator, log redactor, coroutine dispatchers
- `:data:network` — Safe HTTP client (bounded reads, redirect guard, HTTPS policy, TTL + stale cache)
- `:data:local` — Android Keystore AES-GCM encrypted addon store, Room database entities, DataStore preferences, LRU+disk poster cache
- `:catalog:stremio` — Stremio manifest normalizer, parser, and catalogue/meta-only client
- `:identity` — Conservative `CandidateScorer` and hard rejection rules + JUnit tests
- `:cloudstream:runtime` — `CloudStreamRuntimeFacade`, repository manager, SHA-256 package verifier, provider capability store
- `:resolver` — Bounded concurrent resolver (1–6, default 4) with progressive 400ms grace / 1800ms cap
- `:streams` — Pure-Kotlin `StreamLogic` parser, deduplicator, filter engine, and sorter + JUnit tests
- `:player` — Standalone Media3 ExoPlayer controller, activity, buffer profiles, and per-source header policy
- `:diagnostics` — Redacted provider health & timing collector
- `:backup` — Schema-versioned SAF export/import (preferences-only and full sensitive backup)

## Licenses

See `LICENSES/GPL-3.0-NOTICE.md` and `LICENSES/THIRD_PARTY_NOTICES.md`.
