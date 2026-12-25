# NUVIO — MASTER ANDROID APP BUILD PLAN

**Document type:** Implementation specification for an autonomous AI coding agent  
**Product:** Nuvio (standalone Android streaming-discovery and playback app)  
**Primary deliverable:** A real, installable Android APK plus complete source code and build instructions  
**Platform target:** Android phones, with Android 12 as the primary device-validation target  
**Architecture decision:** Stremio addons provide the universal catalogue and metadata. CloudStream repositories provide streaming extensions. Nuvio owns identity matching, stream orchestration, the player, library, settings, and the user experience.

**Revision:** 2026-12-25 — added mandatory Nuvio homepage design/reference requirements, native UI acceptance tests, and GitHub Actions-only Android build/release preparation.

---

# 0. READ THIS FIRST — THE NON-NEGOTIABLE ARCHITECTURE

Build a standalone Android app named **Nuvio**. Do not build a website, a static prototype, a demo with fake provider responses, or another Morphe/YouTube patch.

The two source ecosystems have different jobs:

1. **Stremio addons = universal catalogue and metadata only.** Nuvio reads addon manifests, catalogues, metadata, movie/series records, posters, descriptions, and episode metadata. Nuvio must not use Stremio `/stream` endpoints for playback in this app. An addon advertising a `stream` resource does not make it a Nuvio streaming provider.
2. **CloudStream repositories and `.cs3` extensions = streaming providers.** Nuvio must support real CloudStream extension repository discovery, package download, validation, installation/loading, provider search, provider `load`, and provider `loadLinks` execution. A provider is not considered installed merely because its repository index lists it or its package downloads successfully.
3. **Nuvio = identity, matching and orchestration.** The app takes the selected catalogue item, passes appropriate query/ID data to installed CloudStream providers, validates each provider's search result, asks the user when the match is ambiguous, and only sends accepted playable links to the player.
4. **Nuvio Player = AndroidX Media3 ExoPlayer.** Reuse and adapt the player implementation in `nuvio-in-youtube`. Do not reuse YouTube-specific player hooks, host views, Morphe lifecycle hooks, or YouTube resource lookups in the standalone app.

## 0.1 Critical CloudStream runtime requirement

A `.cs3` file is executable plugin code, not a JSON data file and not a generic web extension. The current `MultiStremio` project is a plugin that runs **inside CloudStream**. Its Gradle configuration compiles against CloudStream APIs using `compileOnly("com.lagradost:cloudstream3:pre-release")`; that does not bundle the CloudStream host runtime into another app.

The official CloudStream host contains the plugin manager, repository manager, class loading, API registry, extractor APIs, HTTP host services, settings/runtime state and supporting dependencies. Its plugin manager dynamically loads plugin code and registers `MainAPI` providers. Merely copying `MultiStremio.kt`, adding the CloudStream Gradle artifact, or downloading `.cs3` files will not make third-party extensions executable.

**Preferred implementation:** use the official CloudStream Android application source as the real extension-host foundation (fork or integrate the necessary host application/runtime modules), then build the Nuvio UI, Stremio catalogue layer and Nuvio player around it. A reduced/custom host is acceptable only after a proof-of-concept demonstrates that at least one real third-party `.cs3` extension loads and completes `search → load → loadLinks` inside the new Nuvio APK.

Do not fake this requirement with a browser, JavaScript interpreter, a hand-written `.cs3` parser, or a mock provider registry.

Official host source: https://github.com/recloudstream/cloudstream  
Relevant host implementation: `app/src/main/java/com/lagradost/cloudstream3/plugins/PluginManager.kt`, `Plugin.kt`, `RepositoryManager.kt`, and library plugin API classes.

## 0.2 First milestone is a runtime proof, not a UI sprint

Before building most screens, the agent must:

- Pin a specific upstream CloudStream source commit/tag and record it in the project documentation.
- Build a minimal Nuvio-branded Android host from that source foundation.
- Add a CloudStream repository URL.
- Fetch its repository manifest and plugin index.
- Download one real `.cs3` package.
- Verify its SHA-256 when the repository supplies a hash.
- Load it through the actual CloudStream plugin host.
- Enumerate the `MainAPI` provider it registers.
- Invoke the provider's real search/load/loadLinks contract on an accessible test title.
- Return a real `ExtractorLink` (or a clear, genuine no-result/error outcome).
- Demonstrate that the test succeeds on an Android device/emulator.

If this milestone fails, stop and fix the runtime architecture. Do not proceed by presenting simulated results as working functionality.

---

# 1. REFERENCE REPOSITORIES AND WHAT TO REUSE

The following repositories were inspected for this specification. The agent must inspect their latest default branches before copying code, because the implementation may have changed after this document was written.

## 1.1 Nuvio / TubeStream inside YouTube

Repository: https://github.com/Rashedul0103/nuvio-in-youtube  
Main project path: `morphe-patch/extensions/stremio/src/main/java/app/tubestream/extension/stremio/`

Important source files:

| File | Reuse guidance |
|---|---|
| `StremioClient.java` | Reuse/adapt the Stremio manifest, catalogue and metadata HTTP logic, resource URL construction, bounded response handling, JSON parsing, TTL cache, stale-cache fallback and safe redirect validation. Remove/disable stream endpoints in the new catalogue layer. |
| `AddonStore.java` | Reuse/adapt manifest URL normalisation, enable/disable/order management, and Android Keystore AES-GCM encrypted persistence. Rename keys and preferences for Nuvio. |
| `LibraryStore.java` | Audit and port watch history, resume position, library/watchlist and player preference persistence. Do not blindly copy the entire class if it is coupled to the old Activity. |
| `PosterLoader.java` | Reuse/adapt its memory LRU cache and bounded disk poster cache. Ensure lifecycle cancellation and safe URL handling. |
| `src/components/MobilePreview.tsx` | Primary homepage visual reference. Recreate its compact hero, overlaid Home header, poster shelves, pinned collections and fixed bottom navigation in native Compose. Do not embed the React preview in a WebView. |
| `src/index.css` | Reference for current theme variables and theme variants. Translate the palette/token system into native app-owned theme resources; do not depend on CSS or YouTube runtime resources. |
| `StremioActivity.java` | Treat as a behavioural reference for add-on management, home catalogue rows, search, details, library and settings. For the homepage specifically, inspect `renderHomeTab()`, `renderHeroCard()`, `loadHomeCatalogShelf()`, `showHomeShelf()`, `renderShelfItems()`, `renderHomeAddonCollectionRows()` and `renderBottomNav()`. Do not copy it as the final app UI without removing all Morphe/YouTube dependencies. |
| `YouTubeStyledPlayerActivity.java` | Primary reference for Nuvio's Media3 player controls, buffer configuration, headers, audio/subtitle selection, resume, gestures, aspect ratio, episode navigation and recovery UI. Convert it into a standalone Activity/Compose-hosted player and remove all YouTube-specific code. |
| `HostUiBridge.java` | Do **not** use in the standalone app. It exists to interact with the YouTube host player/UI. |
| `StremioExtension.java` | Inspect for patch lifecycle/entry integration only. Do not port its Morphe/YouTube hooks into a standalone APK. |
| `morphe-patch/docs/UPDATE_SAFETY_AND_REUSE.md` | Reuse general reliability ideas: timeouts, safe redirects, encrypted secrets, bounded caches, no stream URL caching, recoverable player errors and backups. |
| `morphe-patch/docs/V2_NATIVE_PLAYER_ROADMAP.md` | Reference only. The standalone app should use its own Media3 player; it does not need to inject into YouTube's player. |

Current repository facts observed during inspection:

- The Android extension module uses Java 17, compile SDK 35 and currently declares minimum SDK 26.
- The player class uses AndroidX Media3 ExoPlayer, a `SurfaceView`, a `DefaultHttpDataSource.Factory`, `DefaultMediaSourceFactory`, a `ResolvingDataSource.Factory`, and a custom `DefaultLoadControl`.
- Its stream fetch method currently loops through enabled Stremio addons sequentially. Do not copy that sequential stream lookup into this app; the new app uses CloudStream extensions for streams and bounded concurrent execution.
- The current code uses `org.json` to avoid another JSON dependency in the patch. The new app may retain `org.json` for the Stremio protocol layer if that remains the simplest low-overhead option.
- The repository's `HOST_COMPONENT_REUSE.md` describes a YouTube host-player reuse path, while the current player source and build file also contain the Media3 implementation. These are alternative host-specific approaches, not components to combine indiscriminately. For standalone Nuvio, use Media3 directly.

Useful source links:

- [MobilePreview.tsx — Nuvio mobile homepage and interaction reference](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/src/components/MobilePreview.tsx)
- [index.css — theme tokens and palette variants](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/src/index.css)
- [StremioActivity.java — native Android Home implementation](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/morphe-patch/extensions/stremio/src/main/java/app/tubestream/extension/stremio/StremioActivity.java)
- [PosterLoader.java — poster image loading/cache](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/morphe-patch/extensions/stremio/src/main/java/app/tubestream/extension/stremio/PosterLoader.java)
- [StremioClient.java](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/morphe-patch/extensions/stremio/src/main/java/app/tubestream/extension/stremio/StremioClient.java)
- [AddonStore.java](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/morphe-patch/extensions/stremio/src/main/java/app/tubestream/extension/stremio/AddonStore.java)
- [LibraryStore.java](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/morphe-patch/extensions/stremio/src/main/java/app/tubestream/extension/stremio/LibraryStore.java)
- [PosterLoader.java](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/morphe-patch/extensions/stremio/src/main/java/app/tubestream/extension/stremio/PosterLoader.java)
- [StremioActivity.java](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/morphe-patch/extensions/stremio/src/main/java/app/tubestream/extension/stremio/StremioActivity.java)
- [YouTubeStyledPlayerActivity.java](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/morphe-patch/extensions/stremio/src/main/java/app/tubestream/extension/stremio/YouTubeStyledPlayerActivity.java)
- [Player update/reliability notes](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/morphe-patch/docs/UPDATE_SAFETY_AND_REUSE.md)

## 1.2 MultiStremio CloudStream extension

Repository: https://github.com/Rashedul0103/Cloudstream-extension-  
Main module: `MultiStremio/`

This is a CloudStream plugin that fronts multiple Stremio addons. It is useful because it already solves many related engineering problems, but it is not itself the general CloudStream plugin runtime.

Important source files:

| File | Reuse guidance |
|---|---|
| `MultiStremio/src/main/kotlin/com/multistremio/Models.kt` | Reuse/adapt Stremio manifest/catalog/meta/video/episode/stream data models. Keep only the models needed by the new app. |
| `MultiStremio/src/main/kotlin/com/multistremio/StremioClient.kt` | Reuse/adapt bounded HTTP request handling, timeout/error classification and Stremio catalogue/meta request construction. Do not call the stream endpoint from the new Stremio catalogue module. |
| `MultiStremio/src/main/kotlin/com/multistremio/StreamLogic.kt` | Strong candidate for reuse. It contains substantial pure-Kotlin stream parsing, language detection, filtering, deduplication and sorting logic. Adapt its input model to Nuvio's unified CloudStream `ExtractorLink` model. |
| `MultiStremio/src/main/kotlin/com/multistremio/StreamDiagnostics.kt` | Reuse the diagnostics ideas and timing model. Make sure URLs, tokens, headers and response bodies are never logged. |
| `MultiStremio/src/main/kotlin/com/multistremio/StreamRequestScheduling.kt` | Inspect and reuse the bounded scheduling concepts where compatible. |
| `MultiStremio/src/main/kotlin/com/multistremio/BoundedConcurrentMap.kt` | Reuse the bounded-concurrency helper if its dependencies and cancellation behaviour fit. |
| `MultiStremio/src/main/kotlin/com/multistremio/StreamEmissionTracker.kt` (if present in current tree) | Reuse progressive emission/deduplication logic if the latest source confirms it exists and it maps cleanly to Nuvio. |
| `MultiStremio/src/main/kotlin/com/multistremio/MultiStremio.kt` | Behavioural reference for provider calls, result mapping, bounded fan-out, and progressive result delivery. Do not reuse its Stremio stream lookup as Nuvio's streaming source. |
| `MultiStremio/src/main/kotlin/com/multistremio/Config.kt` | Reference for robust model parsing, bounded response sizes, repository/addon configuration and diagnostics. Separate app-level config from CloudStream plugin globals. |
| `MultiStremio/src/main/kotlin/com/multistremio/SettingsModel.kt` and settings screens | Reuse the useful settings concepts: per-source timeout, provider order, limits, stream filter/sort, profiles and backup. Redesign for Nuvio rather than embedding CloudStream settings screens unchanged. |
| `MultiStremio/src/main/kotlin/com/multistremio/MultiStremioPlugin.kt` | Demonstrates the CloudStream plugin registration contract. It does not implement the host plugin loader. |
| `MultiStremio/src/test/` | Reuse relevant unit-test cases and test patterns for sorting, filtering, concurrency, diagnostics, backup, and progressive emission. |

Current repository facts observed during inspection:

- The project is a CloudStream plugin with module version `42` and beta status in its module build configuration at the time inspected.
- Its build uses Android Gradle Plugin 8.13.2 and Kotlin 2.3.21 at the time inspected.
- Its Gradle configuration declares `cloudstream("com.lagradost:cloudstream3:pre-release")` as a CloudStream compile-only/stub API, not as a standalone app runtime.
- The README describes MultiStremio as a CloudStream plugin combining Stremio addons for catalogues, cross-addon search, metadata, episodes, subtitles and streams. It also imports homepage rows from other installed CloudStream extensions by delegating the row request to the original provider; it does not copy that extension's implementation.
- The Stremio stream resolver in MultiStremio already contains useful bounded concurrency and progressive emission. Its README describes a short first-result grace period (400 ms) and a maximum first-batch wait of 1.8 seconds. Treat these as starting values to benchmark, not universal fixed truths.

Useful source links:

- [MultiStremio README](https://github.com/Rashedul0103/Cloudstream-extension-/blob/main/README.md)
- [MultiStremio.kt](https://github.com/Rashedul0103/Cloudstream-extension-/blob/main/MultiStremio/src/main/kotlin/com/multistremio/MultiStremio.kt)
- [StreamLogic.kt](https://github.com/Rashedul0103/Cloudstream-extension-/blob/main/MultiStremio/src/main/kotlin/com/multistremio/StreamLogic.kt)
- [Models.kt](https://github.com/Rashedul0103/Cloudstream-extension-/blob/main/MultiStremio/src/main/kotlin/com/multistremio/Models.kt)
- [StremioClient.kt](https://github.com/Rashedul0103/Cloudstream-extension-/blob/main/MultiStremio/src/main/kotlin/com/multistremio/StremioClient.kt)
- [Stream diagnostics](https://github.com/Rashedul0103/Cloudstream-extension-/blob/main/MultiStremio/src/main/kotlin/com/multistremio/StreamDiagnostics.kt)
- [CloudStream plugin entry point](https://github.com/Rashedul0103/Cloudstream-extension-/blob/main/MultiStremio/src/main/kotlin/com/multistremio/MultiStremioPlugin.kt)

## 1.3 Official CloudStream host

Repository: https://github.com/recloudstream/cloudstream

Required source areas to inspect and pin:

- `app/src/main/java/com/lagradost/cloudstream3/plugins/PluginManager.kt`
- `app/src/main/java/com/lagradost/cloudstream3/plugins/Plugin.kt`
- `app/src/main/java/com/lagradost/cloudstream3/plugins/RepositoryManager.kt`
- `library/src/commonMain/kotlin/com/lagradost/cloudstream3/plugins/BasePlugin.kt`
- `library/src/commonMain/kotlin/com/lagradost/cloudstream3/plugins/CloudstreamPlugin.kt`
- `MainAPI`, `APIHolder`, extractor APIs, `ExtractorLink`, `SearchResponse`, `LoadResponse`, `Episode`, HTTP helpers and plugin configuration models.

The host source declares GPL-3.0 in its `LICENSE` file. If the distributed Nuvio app is based on or contains covered CloudStream host code, the agent must comply with the applicable GPL-3.0 requirements, including license notices and the corresponding source-code obligations for the distributed modified work. Preserve original notices. Do not assume that a public repository automatically means its code can be relicensed under any terms. The two user-owned repositories inspected did not expose a root `LICENSE` file at the expected path; check their actual licensing before redistributing copied code.

---

# 2. PRODUCT SCOPE

## 2.1 Core goal

Create an Android app where the user can:

1. Add one or more Stremio addon manifest URLs for catalogue and metadata discovery.
2. Browse merged movie, series and supported media catalogues from those addons.
3. Search the universal catalogue and open a detail page with correct identity information.
4. Add CloudStream repository URLs.
5. Browse the repository's real plugin index and see available extensions.
6. Download, hash-check, install and load real `.cs3` extensions through the CloudStream host runtime.
7. Choose enabled streaming providers and configure their priority/timeouts.
8. Resolve sources for a selected movie or precise series episode.
9. Validate provider search candidates before trusting them.
10. See real streaming sources progressively as providers return them.
11. Play accepted sources using Nuvio's Media3 ExoPlayer player.
12. Maintain playback history, resume position, watchlist/library, subtitle and audio preferences.
13. Diagnose slow, failed or incompatible providers without exposing sensitive data.
14. Export and restore Nuvio's settings, addon list and library data.

## 2.2 Non-goals for version 1

Do not attempt these until the core app is stable:

- A generic browser extension engine.
- Running arbitrary JavaScript or web plugins as if they were CloudStream extensions.
- Torrent/P2P playback unless a separate legal, secure and fully tested P2P engine is deliberately added later.
- DRM circumvention or bypassing protected playback systems.
- Replacing the CloudStream provider API with an undocumented custom interface.
- Calling Stremio streaming endpoints for playback.
- A full desktop/tablet/TV UI in the first delivery. The phone UI must remain responsive on larger screens, but Android TV can be a later milestone.
- Creating a new metadata database or scraper from scratch when Stremio catalogues already provide the requested discovery layer.

---

# 3. PLATFORM AND PROJECT STRUCTURE

## 3.1 Platform

- Language: Kotlin for new app code. Keep Java source only where direct porting from `nuvio-in-youtube` is the quickest safe approach; convert later only when useful.
- UI: Jetpack Compose with Material 3 foundations and a custom Nuvio visual system. Existing player controls may remain custom Android Views initially if converting them would introduce playback regressions.
- Player: AndroidX Media3 ExoPlayer.
- Async: Kotlin coroutines, structured concurrency, supervised jobs and bounded dispatchers/semaphores.
- Persistence: Room for structured library/history where useful; DataStore for ordinary preferences; Android Keystore AES-GCM for sensitive addon/repository URLs or credentials. Never put private credentials in ordinary plaintext preferences or logs.
- Networking: reuse the proven HTTP client patterns in the user's projects. If using OkHttp/NiceHttp from CloudStream's runtime, avoid creating duplicate independent HTTP stacks without a reason.
- JSON: retain `org.json` for the lightweight Stremio protocol if appropriate, or use the already required CloudStream JSON stack for CloudStream models. Do not add multiple JSON libraries without a demonstrated need.
- Build: Gradle wrapper, reproducible dependency versions, Android Gradle Plugin/Kotlin versions compatible with the pinned CloudStream source.
- Android SDK: compile/target the current supported SDK level. Minimum SDK should be at least 26 unless the pinned CloudStream runtime or a chosen dependency requires otherwise. The primary target device is Android 12 (API 31), so verify on API 31 specifically.

The agent must inspect the current CloudStream upstream Gradle configuration before selecting versions. Do not arbitrarily upgrade CloudStream's dependencies independently of the pinned source.

## 3.2 Suggested module layout

The exact package names can change, but keep the responsibilities separate.

```text
Nuvio/
├── app/                         # Application, navigation, theme, activities
├── core/model/                  # Canonical content and source models
├── core/common/                 # Result types, dispatchers, utilities
├── data/local/                  # Room, DataStore, encrypted preferences
├── data/network/                # Safe HTTP, retry, redirect, JSON transport
├── catalog/stremio/             # Stremio manifests, catalogues, metadata only
├── identity/                    # Canonical IDs, duplicate merge, candidate scoring
├── cloudstream/host/             # Pinned real CloudStream host/plugin runtime
├── cloudstream/repository/       # repo.json, plugins.json, install/update/hash
├── cloudstream/adapter/          # MainAPI provider registry and invocation facade
├── resolver/                     # Bounded concurrent provider orchestration
├── streams/                      # Unified source model, parser, filter, dedupe, sort
├── player/                       # Media3 ExoPlayer, controls, subtitles, tracks
├── library/                      # Watchlist, history, resume and collections
├── diagnostics/                  # Timings, provider health, safe logs
├── backup/                       # Export/import/restore
├── feature/home/
├── feature/search/
├── feature/details/
├── feature/sources/
├── feature/extensions/
├── feature/addons/
├── feature/library/
├── feature/settings/
└── docs/                         # Architecture, build, extension compatibility
```

If a CloudStream fork forces a different module structure, keep the same logical boundaries. Do not flatten the app into one giant Activity or one huge repository class.

## 3.3 Architecture boundaries

```text
Stremio Addon Repositories
        │
        ▼
Stremio Catalogue Client ──► Canonical Content Identity ──► Home / Search / Details
                                                            │
                                                            ▼
                                               CloudStream Provider Resolver
                                                            │
                           CloudStream Repository Manager ──┤
                           CloudStream Plugin Runtime ──────┤
                                                            ▼
                                              Candidate Match Validator
                                                            │
                                                            ▼
                                              Unified Stream Pipeline
                                                            │
                                                            ▼
                                                 Nuvio Media3 Player
```

A strict dependency rule applies: the Stremio catalogue module must not depend on CloudStream stream models; the CloudStream runtime must not need Stremio HTTP calls to invoke a native provider; the player must only receive a validated `PlayableSource` model, not raw provider JSON.

---

# 4. USER INTERFACE AND NAVIGATION

Build a polished mobile-first interface. The design should feel like a focused streaming product, not a settings-heavy developer utility.

## 4.1 Visual direction

- Use the existing Nuvio / TubeStream home screen in `nuvio-in-youtube` as the mandatory visual and interaction reference. The detailed reuse requirements are in **4.1.1** below.
- Dark OLED-friendly base, near-black background and dark charcoal surfaces as the default appearance; also support a light theme and an AMOLED-black option.
- Preserve the repository's theme-token approach and visual hierarchy. The standalone app owns its theme and accent settings; it must not query YouTube or Morphe resources to decide its colours. Do not force a purple accent if it makes the reproduced Nuvio screen visibly unlike the reference.
- Strong poster art, readable titles and restrained translucent/gradient overlays where used by the reference.
- Consistent spacing, corner radii, type scale and icon system.
- Smooth but restrained animations. Do not animate every component or add expensive blur effects to scrolling poster grids.
- Use a bottom navigation bar with four destinations: **Home**, **Search**, **Library**, **Settings**.
- The player is a full-screen destination, not a modal page that loses playback state when navigating.
- All major screens must work at narrow phone widths and with Android system font scaling.

## 4.1.1 Mandatory homepage reference — Nuvio in YouTube

**The new standalone Nuvio app must use the homepage design already present in the user's `nuvio-in-youtube` repository. This is a product requirement, not an optional inspiration.** Do not invent a completely different homepage or substitute a generic streaming-app template. Recreate the structure and visual language described below in native Android UI (Jetpack Compose is preferred).

### Source files to inspect before implementing the homepage

| Repository file | What the agent must take from it |
|---|---|
| [`src/components/MobilePreview.tsx`](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/src/components/MobilePreview.tsx) | Primary visual/interaction reference for the mobile Nuvio home: compact featured hero, floating/overlaid header treatment on hero home, poster shelves, collection rows, catalogue loading/error states, bottom navigation and layout preferences. |
| [`StremioActivity.java`](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/morphe-patch/extensions/stremio/src/main/java/app/tubestream/extension/stremio/StremioActivity.java) | Native Android behavioural reference. Inspect `renderHomeTab()`, `renderHeroCard()`, `loadHomeCatalogShelf()`, `showHomeShelf()`, `renderShelfItems()`, `renderHomeAddonCollectionRows()`, `posterCardFromMeta()` and `renderBottomNav()`. Port/adapt the useful behaviours into the new app's architecture. |
| [`src/index.css`](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/src/index.css) | Theme-token approach and palette variants (`youtube`, `amoled`, `material-you`, `catppuccin`). Recreate the chosen supported palettes as native Nuvio theme tokens; do not import CSS into a WebView. |
| [`PosterLoader.java`](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/morphe-patch/extensions/stremio/src/main/java/app/tubestream/extension/stremio/PosterLoader.java) | Poster loading approach: memory LRU, bounded disk cache, image downsampling, in-flight request coalescing and visibility-aware loading. Reuse/adapt rather than fetching every poster at full resolution. |

The agent must inspect the current default branch and record the actual commit SHA used. The links above are source pointers, not permission to copy host-coupled code without review.

### Homepage composition to reproduce

1. **Featured hero at the top.** Use a wide backdrop/background image from actual catalogue metadata. Crop with `CENTER_CROP`/cover behaviour. Put a dark bottom-weighted scrim over the image so white text and controls remain readable. Show the content title (or a supplied logo if present), media type, year and rating when available. Provide a clear **Watch** action and a save-to-library action. Keep the hero compact and mobile-first. The React preview uses roughly 304 CSS px while the current native Activity uses roughly 200 dp; treat these as visual references, then tune the Compose height by screen size and available safe area rather than copying either number blindly.
2. **Hero selection and rotation.** Build hero candidates from real, successfully loaded catalogue rows, deduplicate by media type plus canonical/provider ID, and prefer items with a backdrop. Rotate only when enabled in settings. Pause rotation when the app is backgrounded, the user is interacting, a detail/player screen is open, or reduced-motion is enabled. A tap on the hero opens the real detail/watch flow. Never use the placeholder showcase titles/images embedded in `MobilePreview.tsx` as production catalogue data.
3. **Floating header over the hero.** On the Home tab with a hero, use a visually light/transparent header over the upper hero region, including the Nuvio identity and search entry point. When there is no hero, use a normal solid surface header. The standalone Nuvio version must not include a YouTube back button, YouTube logo, YouTube host chrome or patch placement controls.
4. **Live catalogue shelves.** Under the hero, render one shelf per enabled Stremio catalogue in a stable, useful order. Each shelf has a compact title and a horizontal rail of portrait posters (approximately 2:3 aspect ratio), with rounded corners, consistent gaps, small readable item labels and touch-friendly hit areas. Use a poster width close to the source's compact 86–98 dp range as a starting point, then adapt to screen width and density. Poster tap opens the actual details page.
5. **Optional grid layout.** Preserve the source's shelf preference concept: the user can choose a single horizontal rail or a compact multi-row grid. When grid mode is enabled, show a sensible number of items and do not render an unbounded catalogue in one layout pass. Keep poster title visibility and poster size as user preferences if those settings are implemented.
6. **Pinned collections.** Render user-pinned Nuvio collections and imported addon/Xperience collection groups as their own shelves, using the collection's configured tile shape (poster, square or landscape) and cover image where supplied. Do not mix collection folders with ordinary Stremio catalogues or lose their source attribution.
7. **Continue Watching placement.** The current native reference explicitly keeps Continue Watching in the Library's top row. Preserve that placement unless the implementation deliberately introduces a user-configurable Home placement; do not silently move or duplicate the row.
8. **Bottom navigation.** Keep a fixed, compact four-item bar: Home, Search, Library and Settings. Use consistent 17–19 dp outline icons and small labels; the selected item uses the app accent and a slightly stronger icon stroke. The bar must remain visible while the Home content scrolls and must respect Android gesture/navigation insets.
9. **Refresh and scroll behaviour.** Support pull-to-refresh on Home. Preserve the vertical Home scroll position when navigating away and back, and preserve horizontal scroll positions for individual shelves where practical. Repeatedly tapping the already-selected Home tab should return to the top. Do not reset all shelf positions after a harmless state update.
10. **Progressive loading.** Render the hero and each shelf as soon as real data is available. Load only a bounded initial number of catalogues, defer further rows until needed, and progressively append later batches. Use restrained placeholders while loading; do not hold the entire Home page behind one slow addon.
11. **Empty, stale and error states.** With no catalogue addon installed, show a polished empty-state hero/card with a clear action to add a Stremio catalogue addon and a short quick-start explanation. If a row fails, show a small inline error and Retry action. When stale cached data is shown, display a subtle offline/stale indicator. A missing image gets a neutral title fallback rather than a broken image icon. A valid empty catalogue should not leave a permanent spinner.
12. **Watched filtering.** If Hide Watched is enabled, filter watched items before rendering shelves and hero candidates. Do not accidentally hide an item when only one episode of a series has been watched unless the user setting explicitly means hide the whole series.

### Visual details and implementation constraints

- Keep the content-first layout: hero first, then catalogue shelves and pinned collections. Avoid a large dashboard of counters, provider-health cards or technical diagnostics on Home; those belong in Settings/Diagnostics.
- Preserve the reference's restrained typography hierarchy: strong hero title, small metadata line, compact 13–14 sp shelf headings, approximately 11–12 sp poster labels, and muted secondary text.
- Use rounded poster corners and consistent horizontal margins/gaps. Avoid oversized cards that leave only one poster visible on a phone.
- Use a gradient scrim over hero art, not an opaque panel covering most of the image. Always test title legibility on bright and complex artwork.
- Theme colours must be centralised in app-owned tokens. At minimum support Dark, Light and AMOLED. Optional Material You/dynamic colour and Catppuccin-like palettes may be added only if they do not destabilise the default design.
- Use Compose-native lazy lists/lazy rows with stable keys and item reuse. Avoid nested unbounded scroll containers and avoid putting every remote image into memory at once.
- Reuse the poster cache strategy from `PosterLoader.java` after removing any host-only assumptions. Load appropriately sized thumbnails, coalesce duplicate URL requests, cancel obsolete work and cap disk usage.
- Do **not** implement this screen as a WebView of `MobilePreview.tsx`. The TypeScript/Tailwind file is a design and interaction reference; the final Android screen must be native and work offline for cached content.
- Do **not** copy the complete `StremioActivity.java` wholesale. It is a monolithic host extension Activity with YouTube/Morphe theme dependencies and legacy state; extract/adapt the relevant UI behaviour and domain logic into clean Compose screens/ViewModels/repositories.
- Do **not** carry over YouTube navigation, top-level YouTube status/header assumptions, Morphe hooks, HostUiBridge, `yt_*` resource references or Tubestream patch entry logic into standalone Nuvio.
- Use real Stremio catalogue results and actual saved collections. No fixture posters, static showcase titles, fake shelves or mock “popular” data may appear in release builds.

### Homepage acceptance tests

- [ ] Home has the featured backdrop hero, metadata, Watch and Save actions when real catalogue data supports them.
- [ ] Hero selection is based on real catalogue items, deduplicates correctly and respects auto-rotate settings.
- [ ] Header overlays the hero and falls back to a solid header when no hero is available.
- [ ] Live Stremio catalogue shelves render as horizontal poster rails by default.
- [ ] Switching to multi-row grid, changing poster size or hiding poster labels behaves correctly if those preferences are enabled.
- [ ] Pinned collections render independently from catalogue shelves.
- [ ] Home, Search, Library and Settings navigation is fixed at the bottom and works with system insets.
- [ ] Pull-to-refresh refreshes actual catalogues; it does not merely animate a spinner.
- [ ] Returning from another tab restores Home and shelf scroll positions.
- [ ] One slow or failed addon does not block shelves from other addons.
- [ ] Empty, stale cache, failed-row, missing-poster and all-catalogues-empty states are tested.
- [ ] No preview fixture data from `MobilePreview.tsx` leaks into production.
- [ ] UI is checked at 360 dp, 393 dp and 432 dp widths and with Android font scaling at 1.0× and 1.3×.

## 4.2 First-run onboarding

1. Show Nuvio logo, product purpose and short privacy/runtime explanation.
2. Explain the split: Stremio addons are catalogue sources; CloudStream extensions are streaming providers.
3. Add the default catalogue addon only if the app intentionally chooses a default such as Cinemeta. Make it removable and show that it is a third-party/remote source.
4. Ask the user to add a CloudStream repository or import a configuration backup. Do not silently install third-party extensions.
5. Show a clear warning before the first `.cs3` installation: extensions are executable code and should only be installed from trusted repositories.
6. Offer a short setup check: catalogue connection, CloudStream runtime, installed providers, player initialization.
7. Allow skipping optional setup without blocking entry to the app.

## 4.3 Home screen

Implement the homepage according to **4.1.1**. The core structure is: featured hero, live Stremio catalogue shelves, pinned Nuvio/addon collections, and the fixed four-destination bottom navigation. The existing repo layout is the visual baseline; this section defines the live-data behaviour that must power it.

- Continue Watching remains in the Library's top row by default, matching the current native reference. If a Home placement is added, make it configurable and avoid duplicate rows.
- Populate the featured hero and every catalogue shelf only from actual enabled Stremio catalogue results and saved user collections.
- Preserve separate catalogue shelves and source attribution. Optional grouping/reordering/hiding is allowed, but it must not change the reference's content-first visual hierarchy.
- Horizontal shelves are the default. Optional grid rows, poster size and poster-title visibility should follow persisted layout preferences.
- Merge duplicate items only through canonical identity rules; do not merge unrelated titles based on name alone.
- Show restrained loading placeholders, stale-cache/offline indication, inline retry for a failed shelf, and a real empty state when no addons are installed.
- Load shelves progressively with bounded concurrency and incremental catalogue batches. A slow addon must not prevent other rows or the hero from appearing.
- Retain Home vertical and shelf horizontal scroll positions when navigating between tabs.
- All Home actions must use the same real detail, library and playback workflows used elsewhere in the app; no decorative or nonfunctional controls.

## 4.4 Search screen

- Search against all enabled Stremio catalogues that advertise search capability.
- Search requests must be bounded and progressive.
- Debounce text input; cancel old search requests when the query changes.
- Merge duplicate search items with canonical identity rules.
- Provide type filters (movie/series/anime/other only when data supports it), year filters if supplied, and source filter.
- Do not search every CloudStream streaming provider at this stage. CloudStream provider search occurs only after a user opens a catalogue item and requests sources.

## 4.5 Detail screen

Display when available:

- Poster, background image and logo.
- Title and original title.
- Year/release information, type, runtime, rating, genres, synopsis and cast.
- Source catalogue/addon attribution in an expandable diagnostics row.
- Canonical identifiers (IMDb/TMDB when actually known), hidden behind an info affordance.
- Season/episode selector for series.
- Watchlist button, watched state and playback resume.
- Primary **Find Sources / Play** action.

Do not invent year, rating, IMDb ID, episode count or synopsis when the source omits it. Unknown fields should be omitted or marked unavailable.

## 4.6 Source selection screen / sheet

- Show provider name, source label, resolution, codec, HDR, audio language, file size, provider response time and any legitimate stream quality metadata.
- Display providers that failed separately in an expandable diagnostics area; do not mix failures with playable links.
- Stream cards must be usable before all providers finish.
- Clearly identify “First sources found” versus “All providers finished”.
- Allow tapping a source to play; do not auto-play an uncertain or unvalidated item.
- Offer manual candidate selection if a provider returned more than one plausible content match.
- Support provider priority and link sorting.

## 4.7 Extensions screen

Tabs or sections:

1. Repositories.
2. Available extensions.
3. Installed extensions.
4. Extension permissions/trust information.
5. Extension diagnostics.

Each repository displays name, URL, last refresh, status, number of available extensions and last error. Each extension displays name, version, authors, language, description, status, hash verification state, repository, install/update/remove state and installed provider names.

## 4.8 Catalogue addons screen

- Add Stremio manifest URL.
- Test connection.
- Display addon name, version, description, logo, manifest resources, supported types, ID prefixes, catalogues and their search extras.
- Enable/disable addon.
- Reorder addon priority.
- Refresh manifest.
- Remove addon.
- Show per-addon errors and last successful response.
- Do not offer a “streaming provider” toggle for Stremio addons in this product architecture. Their role is catalogue/metadata only.

## 4.9 Library screen

- Continue Watching.
- Watchlist.
- Watched.
- Playback history.
- Optional user-created collections.
- Resume from saved position.
- Remove individual history entries or clear history after confirmation.
- Store enough content identity to recover metadata after addon URL changes or app updates.

## 4.10 Settings and diagnostics

Settings groups:

- Appearance: theme, poster density, animation reduction.
- Catalogue: refresh, cache TTL, default catalogue selection, row order.
- Extensions: default provider concurrency, timeout, provider priority, update policy.
- Playback: default player, buffer profile, preferred audio/subtitle languages, subtitle size/delay, playback speed, aspect ratio, external player fallback.
- Library: resume behaviour, watched threshold, history retention.
- Data: cache sizes, clear poster cache, clear catalogue cache, export/import backup.
- Diagnostics: last requests, timings, provider success ratio, HTTP/DNS/TLS/timeout categories, player error history.
- About: app version, build commit, CloudStream host commit, licenses and acknowledgements.

---

# 5. STREMIO ADDONS — UNIVERSAL CATALOGUE ENGINE

This subsystem is for catalogue discovery and metadata only.

## 5.1 Addon lifecycle

1. User pastes a manifest URL or a `stremio://` form.
2. Normalize the URL to the `manifest.json` endpoint.
3. Validate the scheme and URL structure.
4. Fetch the manifest with a short timeout and bounded response size.
5. Parse manifest fields defensively; tolerate unknown fields and null values.
6. Show a preview before saving.
7. Save the manifest URL securely. URLs can contain access tokens or secret path segments.
8. Store a parsed manifest cache and enabled/order settings.
9. Addon refresh updates the manifest but must not silently reset user settings.
10. If a refresh fails, keep the last valid manifest and show stale/offline status.

Manifest data to parse:

- `id`
- `name`
- `version`
- `description`
- `logo`
- `resources` (strings or objects with resource name/types/idPrefixes)
- `types`
- `idPrefixes`
- `catalogs[]` (`type`, `id`, `name`, `extra`, legacy `extraSupported`, `extraRequired`)

The current Nuvio `AddonStore.normalizeManifestUrl()` is a good starting reference. Adapt it and add strict URL validation; do not accept `javascript:`, `file:`, `content:`, `data:` or other unexpected schemes.

## 5.2 Stremio resource policy

The catalogue engine may call:

- `GET {base}/manifest.json`
- `GET {base}/catalog/{type}/{catalogId}.json`
- `GET {base}/catalog/{type}/{catalogId}.json?search={query}` when manifest extras support search
- `GET {base}/catalog/{type}/{catalogId}.json?skip={offset}` for pagination when supported
- `GET {base}/meta/{type}/{id}.json`
- Optional catalogue/collection extensions only when explicitly supported and needed by Nuvio.

**Do not call** `/stream/{type}/{id}.json` for the new Nuvio playback pipeline. Do not call `/subtitles/{type}/{id}.json` unless the product architecture is deliberately revised; version 1 obtains playable sources and provider subtitles from CloudStream extensions.

Honor advertised capabilities. Do not assume every addon supports `catalog`, `meta`, `search`, every media type, or every catalogue.

## 5.3 Catalogue loading and merging

- Query enabled addons in parallel with bounded concurrency (start with 3–4 catalogue requests at once on mobile; tune by measurement).
- Render each completed catalogue row immediately.
- Keep pagination offsets per addon/type/catalogue.
- Respect each catalogue's supported extras and required extras.
- Deduplicate only when identity is strong. An exact shared external ID is preferred. Otherwise use conservative title/year/type matching.
- Preserve each item's origin addon and origin metadata ID so the app can refetch metadata from the correct addon.
- If two entries are not confidently the same work, keep both.
- If one addon supplies missing artwork/description, only enrich after identity is verified.
- Prevent one malformed or slow addon response from discarding valid responses from other addons.

## 5.4 Metadata and episode mapping

Parse at minimum:

- `id`, `type`, `name`, `poster`, `background`, `logo`, `description`
- `releaseInfo`, `year`, `runtime`, `imdbRating`
- `genres`/`genre`, `cast`
- `videos[]`: `id`, `title`, `name`, `season`, `episode`, `number`, `released`, `thumbnail`, `overview`, `description`
- optional external identifiers when actually supplied by the addon.

For a series, preserve the exact selected season and episode. Never resolve all episodes using only the parent series ID if the CloudStream provider requires an episode-specific request.

## 5.5 Caching and networking

Use the existing repo's proven pattern as a starting point:

- Manifest cache: approximately 1 hour.
- Catalogue cache: approximately 15 minutes.
- Metadata cache: approximately 1 hour.
- Active search results: no long-lived cache; at most a short cache if measurements justify it.
- Stale cache: permitted for manifests/catalogues/metadata when network refresh fails; show that the result is stale.
- **Never cache playable stream URLs.** In the new design, Stremio stream URLs are not requested in the first place.

Other requirements:

- Bounded response body (initial target 2–4 MB; choose based on observed catalogue sizes and memory testing).
- Connect/read timeouts; per-addon overrides only if necessary.
- Redirect limit (e.g. 5), validate every redirect target, block HTTPS-to-HTTP downgrade by default and protect against redirects to unsafe private/reserved network destinations. Allow local/private addons only with an explicit user-controlled advanced exception if required.
- Close all streams/connections.
- Handle malformed JSON and partial item arrays gracefully.
- Redact URL credentials/query keys from all logs and diagnostic exports.
- Do not log response bodies or authorization headers.

## 5.6 Sample model

Use a normalized model independent of Stremio's JSON library:

```kotlin
data class CatalogItem(
    val contentType: ContentType,
    val title: String,
    val originalTitle: String?,
    val year: Int?,
    val synopsis: String?,
    val posterUrl: String?,
    val backgroundUrl: String?,
    val rating: Double?,
    val genres: List<String>,
    val imdbId: String?,
    val tmdbId: String?,
    val providerItemId: String,
    val sourceAddonId: String,
    val seasonEpisodes: List<CatalogEpisode>,
)

data class CatalogEpisode(
    val id: String,
    val season: Int?,
    val episode: Int?,
    val title: String?,
    val released: String?,
)
```

Do not assume `providerItemId` is a universal ID. Always qualify it with `sourceAddonId` and `contentType`.

---

# 6. CONTENT IDENTITY AND WRONG-ITEM PREVENTION

This is one of the most important Nuvio components. A title search can return the wrong movie or series. Never trust the first returned result simply because its title looks similar.

## 6.1 Canonical identity

Create one internal `ContentIdentity` model for every selected catalogue item:

```kotlin
data class ContentIdentity(
    val type: ContentType,
    val canonicalTitle: String,
    val originalTitle: String?,
    val alternateTitles: Set<String>,
    val year: Int?,
    val imdbId: String?,
    val tmdbId: String?,
    val originAddonId: String,
    val originItemId: String,
    val season: Int? = null,
    val episode: Int? = null,
    val episodeTitle: String? = null,
)
```

Identity rules:

1. Exact, verified IMDb/TMDB ID is strongest.
2. Type is mandatory when known. A movie must not match a series result; a series must not match a movie.
3. Year is a strong check. Sequels, remakes and old/new films with the same title must not be conflated.
4. Original and alternate titles improve matching, especially for translated/non-English titles.
5. Provider-local IDs are not interchangeable across providers.
6. For TV, season and episode must match the requested episode, not merely the series name.
7. Missing data lowers confidence. Absence of a year is not evidence of a year match.

If Stremio's selected metadata lacks a global external ID, keep the source addon ID and Stremio item ID. Do not invent a TMDB/IMDb value. An optional metadata enrichment adapter may be queried once for the selected content if the product requires it; do not call a separate metadata API once per CloudStream provider.

## 6.2 CloudStream provider search strategy

A normal CloudStream `MainAPI` provider commonly implements its own `search(query)` and expects a textual query. It then returns a provider-specific `SearchResponse` URL/data identifier, which must be passed through that provider's normal `load()` and `loadLinks()` flow.

Do not pass an IMDb ID as a generic query to every provider.

Default strategy:

- Provider explicitly declares an ID-based resolver and which ID types it accepts: pass only a supported ID.
- Standard CloudStream provider with no explicit ID declaration: search using `canonicalTitle + year` where year exists.
- Provider configured with a custom query template: honour the saved template.
- If no results, optionally retry a second title variant (original title or title without year) once. Do not fan out multiple title variants for every provider on every playback tap.
- Use provider-specific capability configuration cached at install/update time or supplied by a small Nuvio adapter registry. Never probe all providers live during playback just to discover their search behaviour.

## 6.3 Candidate validation

Score candidates from the provider's `SearchResponse` and, where needed, its `LoadResponse` metadata. Use a scoring model that is transparent, testable and conservative. Suggested initial weights:

- Title/original-title similarity: 45 points.
- Exact year: 25 points.
- Exact media type: 20 points.
- Additional metadata agreement (episode title, season/episode, known external ID, runtime or other reliable field): 10 points.

These are ranking points, not mathematical probabilities.

Hard rules:

- Exact known IMDb/TMDB ID match: eligible for automatic acceptance if type also agrees.
- Media type mismatch: reject.
- Known movie year mismatch greater than 1 year: reject unless a documented special case (e.g. release-year convention differences) is explicitly approved.
- TV season/episode mismatch: reject for that episode.
- Candidate below 60/100: reject.
- Candidate 60–91: manual confirmation required.
- Candidate 92+ may be auto-accepted only when all critical known fields agree and it leads the next candidate by at least 15 points.
- If the year/type/episode data needed for safety is missing, downgrade to manual confirmation even when title similarity is high.
- If two candidates are within 15 points, require manual selection.
- Never silently play the first candidate if a competing candidate is plausible.

A user-confirmed provider mapping may be remembered per provider and identity key, but it must be invalidated when the selected content's identity changes.

## 6.4 Match UI

When ambiguous, show:

- Requested catalogue item title/year/type and poster.
- Provider's result title/year/type and poster if available.
- The matching fields and mismatches.
- Confidence score and reason for manual review.
- Explicit **Use this result** and **Reject** actions.

Do not force a user to confirm every high-confidence exact-ID match. Do not auto-accept a weak title-only match.

## 6.5 Example

Requested catalogue item: `The Office (2005)` — Series. Provider returns:

- `The Office (2005)` — Series: likely match.
- `The Office (2001)` — Series: year mismatch; reject or manual-review only if the catalog's year convention is known to differ.
- `Office (2016)` — Movie: type mismatch; reject.

The same safeguards apply to remakes, sequels, anime adaptations, local-language titles and movies with shared names.

---

# 7. CLOUDSTREAM REPOSITORIES AND EXTENSION RUNTIME

This is the streaming-provider side of Nuvio.

## 7.1 Repository discovery workflow

CloudStream repository manifest commonly has this shape:

```json
{
  "name": "Repository Name",
  "description": "Repository description",
  "manifestVersion": 1,
  "pluginLists": [
    "https://example.org/plugins.json"
  ]
}
```

The user's repository uses this format in `repo.json`; its current `pluginLists` points to a generated `plugins.json` file in the `builds` branch.

Workflow:

1. User pastes a repository URL.
2. Normalize supported CloudStream repository URL forms using the pinned upstream format. Do not invent support for every URL shortener.
3. Fetch `repo.json`/repository manifest with bounded timeout and size limits.
4. Parse `name`, `description`, `iconUrl`, `manifestVersion`, `pluginLists`.
5. Fetch each declared plugin index.
6. Parse plugin entries defensively.
7. Merge duplicate plugin records by stable internal name plus repository origin, not by display name alone.
8. Show available extensions and metadata.
9. On install, ask for confirmation and show repository, extension, author, version and hash status.
10. Download to a temporary file, verify size and hash if supplied, then atomically move to the plugin directory.
11. Install/load through the actual CloudStream host plugin manager.
12. Show the providers registered by the extension and whether loading succeeded.

## 7.2 Plugin index fields

Support fields used by CloudStream `SitePlugin` metadata, including:

- `url`: `.cs3` download URL.
- `status`: repository status (the upstream code documents `0=Down`, `1=Ok`, `2=Slow`, `3=Beta-only`).
- `version`: integer plugin version.
- `apiVersion`.
- `name`.
- `internalName`.
- `authors[]`.
- `description`.
- `repositoryUrl`.
- `tvTypes[]`.
- `language`.
- `iconUrl`.
- `fileSize`.
- `fileHash` (often represented as a `sha256-...` value).

Unknown values must be handled safely. Keep the raw metadata only if it is bounded and useful for forward compatibility.

## 7.3 Secure download and installation

- Validate URL scheme and host.
- Reject malformed/unsupported URLs.
- Download with a bounded timeout and bounded file size; use repository-declared `fileSize` only as a hint, not the only size enforcement.
- Write to a temporary file in app-private storage.
- If `fileHash` exists, calculate SHA-256 and compare exactly before installation.
- If no hash exists, show **Unverified package — no repository hash supplied** and require explicit user consent.
- Never load a partial, zero-byte, oversized or hash-mismatched package.
- Atomically rename the verified file into the extension store.
- Keep repository origin, internal name, version, hash, install date and package path in local state.
- Do not commit downloaded plugin binaries to the app source repository.
- Provide uninstall and update.
- On update, preserve extension settings where possible and handle duplicate classloader/provider registrations safely.
- If the runtime cannot fully unload an extension safely, require an app restart after update/uninstall and explain this to the user.

## 7.4 Actual plugin execution

The runtime must use CloudStream's real API contract. The general path is:

```text
Repository manifest
   → plugins.json
   → verified .cs3 package
   → CloudStream PluginManager / class loader
   → Plugin.load(context)
   → Plugin.registerMainAPI(provider)
   → APIHolder provider registry
   → MainAPI.search(query)
   → MainAPI.load(searchResponse.url)
   → selected movie/episode data
   → MainAPI.loadLinks(data, ...)
   → ExtractorLink + subtitles
```

The exact method signatures and episode data path must come from the pinned CloudStream source version. Do not hardcode guessed signatures. Wrap the runtime APIs in a Nuvio facade so UI/domain code is not directly coupled to dozens of CloudStream classes.

Example from the user's own MultiStremio plugin, illustrating plugin registration (this is **not** the host loader):

```kotlin
@CloudstreamPlugin
class MultiStremioPlugin : Plugin() {
    override fun load(context: Context) {
        Config.init(context)
        registerMainAPI(MultiStremio())
        openSettings = { ctx -> SettingsUi.show(ctx) }
    }
}
```

Nuvio must load third-party plugins using the actual host runtime. Do not manually instantiate an extension class without the host's required setup, extractor registry, API globals and dependencies.

## 7.5 Runtime facade

Create a facade similar to:

```kotlin
interface CloudStreamRuntimeFacade {
    suspend fun installedProviders(): List<InstalledProviderInfo>
    suspend fun refreshRepositories(): RepositoryRefreshResult
    suspend fun installExtension(extension: ExtensionPackage): InstallResult
    suspend fun updateExtension(extensionId: String): UpdateResult
    suspend fun removeExtension(extensionId: String): RemoveResult
    suspend fun search(providerId: String, query: String): ProviderSearchResult
    suspend fun load(providerId: String, providerItemUrl: String): ProviderLoadResult
    suspend fun loadLinks(
        providerId: String,
        loadData: ProviderLoadData,
        onLink: suspend (CloudStreamSource) -> Unit,
        onSubtitle: suspend (CloudStreamSubtitle) -> Unit,
    ): ProviderResolveResult
}
```

This is a Nuvio boundary interface, not a replacement for the CloudStream API. Its implementation delegates to the actual CloudStream classes.

The facade must return explicit error categories, not `null` for every failure:

- `NOT_INSTALLED`
- `PLUGIN_LOAD_FAILED`
- `API_INCOMPATIBLE`
- `PROVIDER_DISABLED`
- `NO_SEARCH_RESULTS`
- `LOAD_FAILED`
- `NO_STREAMS`
- `RESOLVE_TIMEOUT`
- `NETWORK_ERROR`
- `UNKNOWN_ERROR`

## 7.6 Provider registry

For every registered `MainAPI`, collect when available:

- Stable provider identity/class name.
- Display name.
- Plugin internal name and plugin version.
- Main URL / domain (do not expose sensitive parts unnecessarily).
- Language.
- Supported media types.
- Has main page / quick search flags.
- Whether provider is enabled in Nuvio.
- User priority/order.
- Recent success/failure and latency statistics.

Do not assume that provider display names are unique. Use stable IDs based on plugin internal name + class identity.

## 7.7 Provider capability configuration

CloudStream does not provide one universal search-ID contract for all extensions. Most traditional scraper providers expect a textual query; some providers may explicitly support IMDb/TMDB IDs or custom URL-based loading.

Use a low-overhead declarative capability record:

```kotlin
enum class SearchMode { TITLE_YEAR, TITLE_ONLY, IMDB_ID, TMDB_ID, CUSTOM }

data class ProviderSearchConfig(
    val providerId: String,
    val searchMode: SearchMode = SearchMode.TITLE_YEAR,
    val customTemplate: String? = null,
    val enabled: Boolean = true,
    val timeoutMs: Long = 15_000,
)
```

- Store the capability choice once per installed provider.
- Default unknown providers to `TITLE_YEAR` if their search API is a normal CloudStream `search(query)` function.
- Only choose `IMDB_ID` or `TMDB_ID` when the provider is explicitly known to accept it.
- Do not run a live capability-detection waterfall on every movie tap.
- Let advanced users override the mode for unusual providers.

## 7.8 Extension security warning

CloudStream extensions are executable code. The official host uses dynamic code loading (including a `PathClassLoader` in its plugin manager) and extension code can execute with the app's granted process permissions. Treat installed extensions as trusted code, not as isolated sandboxed data.

Required UX/security:

- First-install warning that extensions are executable third-party code.
- Show repository owner/source, package hash verification and version before install.
- Never silently install from a newly added repository.
- Allow disabling a provider without uninstalling it.
- Do not request broad Android permissions for extension convenience.
- Do not claim that classloader loading creates a security sandbox.
- Consider a separate process only if it can preserve CloudStream API compatibility; do not assume that arbitrary extensions can safely run in another process without architecture changes.
- Only use sources/repositories the user has chosen and trusts.

---

# 8. STREAM RESOLUTION ORCHESTRATION

## 8.1 Resolution flow

When the user presses **Find Sources**:

1. Snapshot selected catalogue item and exact selected episode (if series).
2. Build `ContentIdentity` once.
3. Read enabled CloudStream providers from the registry.
4. Filter providers by supported media type and user selection.
5. Load cached provider search configuration. Do not probe capabilities live.
6. Create one appropriate query or ID request per provider.
7. Start provider searches through a bounded worker pool.
8. Emit provider results progressively.
9. Validate each `SearchResponse` against the selected content.
10. Auto-accept only clear high-confidence matches; route ambiguous candidates to the match UI.
11. For accepted matches, call the provider's real `load()` method.
12. For a movie, resolve the movie load data; for a series, select the exact season/episode object and corresponding provider data.
13. Call the provider's real `loadLinks()` method.
14. Convert callbacks into Nuvio's unified stream/subtitle model.
15. Validate direct URLs and headers, remove duplicates, apply filters and sort.
16. Display the first playable sources immediately; continue collecting results in the background while the source screen remains open.
17. Cancel remaining provider requests when the user leaves the resolution session or explicitly stops it.
18. Do not wait for every provider before letting the user play a valid first result.

## 8.2 Concurrency and timeouts

Mobile-safe starting settings:

- Default concurrent providers: 4.
- User configurable range: 1–6.
- Default per-provider timeout: 15 seconds; allow a reasonable override such as 8–30 seconds.
- Each provider must be isolated so one crash/error/timeout does not fail the whole resolution session.
- Use a `SupervisorJob` or equivalent supervisor scope.
- Cancellation must be propagated where the CloudStream call is cooperative. Clearly document calls that are not reliably cancellable.
- Never create one unbounded coroutine/thread per installed provider.

Reuse the scheduling ideas in `MultiStremio.kt`, `BoundedConcurrentMap.kt` and `StreamRequestScheduling.kt` but benchmark with actual CloudStream providers. The concurrency cap should be global, not a separate cap per provider category that accidentally multiplies the number of simultaneous requests.

## 8.3 Progressive first-source delivery

Track two independent timings:

- **Time to first accepted playable source.**
- **Time until all eligible provider jobs finish/cancel/time out.**

A starting policy may follow the user's MultiStremio approach:

- As soon as the first real playable link is accepted, start a short grace period of roughly 400 ms to collect other already-nearby responses.
- Cap the initial wait at approximately 1.8 seconds from resolver start.
- Emit the first batch and let the user play.
- Continue appending valid results as slower providers finish.

These values are initial hypotheses, not guaranteed performance. Measure on the target Android 12 device and add settings only if there is a real user need.

## 8.4 Error isolation

- A provider that throws must not cancel other provider jobs.
- A provider returning malformed data must be marked failed with a safe error category.
- A provider timeout should not block the UI.
- A provider with repeated failures can be temporarily deprioritized, but do not permanently disable it without user action.
- Do not repeatedly retry the same provider during one playback tap. A single configurable retry is enough for transient network errors.
- Never retry a user-cancelled operation.

## 8.5 Provider health and history

Record bounded rolling statistics:

- Last successful resolution time.
- Recent success/failure count.
- Median or moving-average response time.
- Timeout ratio.
- First-source contribution rate.
- Plugin version.

Use these for sorting or diagnostics, not to suppress results silently. Provider health data can expire/reset after a plugin update.

---

# 9. UNIFIED STREAM MODEL, FILTERING AND SORTING

Do not expose CloudStream's internal `ExtractorLink` object directly to Compose UI or persist it as-is. Convert it to an app-owned model.

```kotlin
data class PlayableSource(
    val id: String,
    val providerId: String,
    val providerName: String,
    val sourceName: String,
    val url: String,
    val headers: Map<String, String>,
    val referer: String?,
    val quality: Int?,
    val label: String?,
    val codec: String?,
    val hdr: String?,
    val sourceType: String?,
    val audioLanguages: Set<String>,
    val fileSizeBytes: Long?,
    val isExtractorResolved: Boolean,
    val receivedAtMs: Long,
)
```

The exact available fields depend on the `ExtractorLink` implementation and provider. Unknown values stay unknown; do not infer 4K, HDR, language or file size from nothing.

## 9.1 Parse and enrich source labels

Reuse `StreamLogic.kt` where possible for:

- Resolution parsing (2160/1440/1080/720/576/480/360 etc.).
- Codec detection (AV1/HEVC/AVC when present in the label).
- HDR detection (Dolby Vision/HDR10+/HDR10/HDR).
- Source-quality labels (REMUX/BluRay/WEB-DL/WEBRip/HDTV/DVD/CAM).
- Audio-language parsing (ISO tags, common names, flags and provider-specific labels).
- Size parsing (GB/MB when stated).
- Duplicate detection, filters and sort rules.

The parser must be bounded and tested against malformed/extreme input. Avoid catastrophic regex patterns. The user's current StreamLogic source uses a linear-time regex engine for some filter expressions; preserve that protection if user-configurable regex filters are supported.

## 9.2 Duplicate handling

- Normalize URL conservatively; do not strip query parameters if they may contain required signed tokens.
- Distinguish identical media URLs with different required headers.
- Do not log URL query secrets.
- Deduplicate exact duplicate source+header combinations.
- Preserve provider attribution when two sources point to the same stream.
- Prefer the more descriptive label when merging true duplicates.

## 9.3 Stream filters

Initial filters:

- Allowed/blocked resolutions.
- Preferred resolution.
- Exclude CAM/TS/low-quality releases.
- Allowed/blocked codecs.
- HDR preference or exclusion.
- Preferred audio languages.
- Minimum/maximum size when known.
- Provider allow-list/deny-list.
- Per-provider max link count.
- Source type (direct/extractor; torrent is out of scope for v1).

Unchecked filters must mean **no restriction**, not “hide everything”. Show a human-readable summary of active filters.

## 9.4 Sorting

Offer:

- Recommended (balanced quality + language + provider reliability).
- Highest resolution.
- Preferred language.
- Highest source quality.
- Smallest/largest file where size is known.
- Provider priority.
- Fastest provider/first returned.

Sorting is separate from filter logic. Do not silently filter away a stream because it is lower-ranked.

---

# 10. NUVIO PLAYER — MEDIA3 EXOPLAYER

Reuse the working player source from `nuvio-in-youtube`, but extract it into a standalone player module and remove all YouTube/Morphe-specific assumptions.

## 10.1 Player foundation

Use AndroidX Media3 ExoPlayer with a programmatic custom Nuvio UI. The existing player source uses:

- `ExoPlayer`
- `SurfaceView`
- `DefaultHttpDataSource.Factory`
- `DefaultMediaSourceFactory`
- `ResolvingDataSource.Factory`
- `DefaultLoadControl`
- `MediaItem` and subtitle configurations

Preserve the key behaviour while modernizing the architecture:

- Keep player instance in a lifecycle-aware controller/ViewModel/service boundary.
- Never create a new ExoPlayer on every Compose recomposition.
- Release the player when playback is truly closed, not on every temporary UI navigation.
- Attach/detach the video surface safely.
- Observe playback state and render UI only when relevant values change.
- Avoid per-frame object allocations and unnecessary recompositions.
- Handle background/foreground, audio focus, headphone unplug and noisy audio route changes.

## 10.2 Player controls and features

Required:

- Play/pause.
- Seek bar with current time, duration and buffered progress.
- Seek forward/backward (configurable, e.g. 10 seconds).
- Playback speed (0.5× to 2×, with sensible steps).
- Quality/track selection when multiple tracks are available.
- Audio track selection and preferred audio language.
- Subtitle selection, enable/disable, language, size and delay.
- Aspect ratio: Fit, Fill, Stretch; add Zoom only if stable.
- Lock controls.
- Fullscreen/immersive mode.
- Buffering indicator.
- Retry and clear error state.
- Open in external player (VLC/MX/mpv where installed) with compatible headers if the receiving player supports them.
- Save resume position and restore it on next play.
- Mark watched after a configurable completion threshold (the current source uses 92% as a starting example).

Series-specific:

- Episode title and season/episode number.
- Previous/next episode.
- Next episode banner/countdown, cancellable by the user.
- Automatically load next episode only when enabled.
- Save per-episode progress, not only per-series progress.

## 10.3 Headers and request security

CloudStream may return request headers/referer required by a source. Preserve them when constructing the Media3 data source.

- Use a per-source HTTP data-source configuration.
- Keep source headers separate from metadata and subtitle host requests.
- Do not leak cookies/authorization/referer to unrelated hostnames.
- Never log headers or signed stream URLs.
- Only forward headers according to the provider's `ExtractorLink`/source contract.
- Use HTTPS by default; if the provider returns HTTP, show a controlled warning or respect app policy.
- Redirects must not leak sensitive headers to a different host without an explicit allow policy.

## 10.4 Media3 source configuration example from the user's player

This is an abbreviated pattern copied from the user's existing `YouTubeStyledPlayerActivity.java`; adapt names and lifecycle rather than pasting the entire YouTube patch Activity unchanged.

```java
httpFactory = new DefaultHttpDataSource.Factory()
    .setUserAgent("TubeStream-Player/1.0")
    .setAllowCrossProtocolRedirects(true);

DefaultLoadControl loadControl = new DefaultLoadControl.Builder()
    .setBufferDurationsMs(
        minBufferMs,
        maxBufferMs,
        bufferForPlaybackMs,
        bufferAfterRebufferMs
    )
    .setTargetBufferBytes(targetBufferBytes)
    .setBackBuffer(0, false)
    .setPrioritizeTimeOverSizeThresholds(true)
    .build();

ExoPlayer.Builder playerBuilder = new ExoPlayer.Builder(this)
    .setLoadControl(loadControl)
    .setMediaSourceFactory(
        new DefaultMediaSourceFactory(
            new ResolvingDataSource.Factory(httpFactory, dataSpecResolver)
        )
    );
player = playerBuilder.build();
player.setVideoSurfaceView(videoSurface);
```

Source: [YouTubeStyledPlayerActivity.java](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/morphe-patch/extensions/stremio/src/main/java/app/tubestream/extension/stremio/YouTubeStyledPlayerActivity.java)

The current implementation uses a conservative custom `LoadControl` and no back buffer. Benchmark and retune for the standalone app. Do not copy large high-buffer values blindly.

## 10.5 Buffer profiles and memory

Provide three profiles:

- **Low memory:** low target buffer; minimal back buffer (prefer zero); suitable for older/low-RAM phones.
- **Balanced (default):** modest forward buffer, quick first playback, minimal unnecessary retention.
- **Stable playback:** larger forward buffer for unstable networks, only when the user selects it.

Use `ActivityManager.isLowRamDevice()` as one input, not the only device classifier. The profile must not reserve huge memory by default. Measure actual process memory, player buffer size and dropped frames on the target phone. Explain that ExoPlayer memory use also includes codec buffers and surfaces, so a single Java target-buffer number is not the app's total RAM use.

Recommended principles:

- No back buffer unless required.
- Avoid loading multiple video players simultaneously.
- Use one active player.
- Release decoders promptly.
- Do not prefetch full video files in the background.
- Use a small optional cache only for suitable media if later required; default off.
- Poster caching is separate from video caching.
- Ensure background refresh does not contend with active playback.

## 10.6 Formats and compatibility

Test actual stream formats and containers rather than claiming universal support. At minimum test:

- HLS.
- Progressive HTTP MP4.
- MKV containing supported video/audio codecs.
- DASH only if the source type and selected Media3 modules support it.
- External `.srt`, `.vtt` and supported SSA/ASS subtitle workflows.
- Multiple audio tracks.
- Header-protected streams.

A file extension does not guarantee codec support. Unsupported codecs should show a useful player error and the external-player fallback rather than crashing the app.

## 10.7 Subtitle processing

- Support embedded subtitles discovered by Media3.
- Support CloudStream `SubtitleFile` callbacks.
- Support `.srt` and `.vtt`; test SSA/ASS based on actual Media3/renderer support.
- Language preference and manual selection.
- Subtitle size, vertical position where stable, and sync delay.
- Keep subtitle HTTP requests separate from stream headers unless the provider explicitly requires matching authentication.
- Do not fetch subtitles from Stremio addon `/subtitles` endpoints under this architecture.

## 10.8 Player recovery

- Network timeout: retry button and return to source list.
- 403/expired URL: return to source list and offer resolve again; do not cache the expired URL.
- Unsupported container/codec: show error and offer external player.
- Missing headers: show a provider/source error, not a generic crash.
- Player initialization error: release partially created resources and show a stable fallback UI.
- App background/foreground: preserve position and state.

---

# 11. LIBRARY, HISTORY, AND PERSISTENCE

Persist:

- Stremio addon list, encrypted manifest URLs, enable flags and order.
- CloudStream repository list and installed extension metadata.
- Provider enable/disable, priority, timeouts and search mode overrides.
- User settings and player preferences.
- Watchlist.
- Watched state.
- Playback history.
- Per-item/episode resume position.
- User-selected canonical identity mapping when an ambiguous provider result is manually confirmed.
- Cache index and diagnostics summary (not private request content).

## 11.1 Database design

Suggested tables/entities:

- `StremioAddonEntity`
- `StremioCatalogDefinitionEntity`
- `ContentEntity`
- `ContentExternalIdEntity`
- `CatalogOriginEntity`
- `EpisodeEntity`
- `CloudStreamRepositoryEntity`
- `CloudStreamExtensionEntity`
- `InstalledProviderEntity`
- `ProviderConfigEntity`
- `WatchlistEntity`
- `PlaybackHistoryEntity`
- `EpisodeProgressEntity`
- `ConfirmedProviderMatchEntity`
- `DiagnosticsEventEntity`

Avoid storing live signed stream URLs in the database. Do not store headers in watch history. Save only the content identity and playback position.

## 11.2 Encryption and backups

Reuse the AES-GCM Android Keystore design in `AddonStore.java` for sensitive URLs/configs. Use a new Nuvio key alias and versioned ciphertext format. Include migration logic if encrypted data format changes.

Backup options:

- Preferences-only backup: excludes private addon/repository URLs and credentials.
- Full backup: may include addon URLs, repository addresses and configuration; warn the user and label it sensitive.
- Do not export signing keys, private app secrets or extension binary files.
- Validate backup schema/version before import.
- Import must show what will change before replacing settings.
- Create a recovery snapshot before a destructive restore/reset.
- Use Android Storage Access Framework; do not request broad file-system permissions merely to import/export one file.

---

# 12. PERFORMANCE TARGETS AND RESOURCE POLICY

These are engineering targets for measurement, not promises.

- Cold app launch to usable home shell: aim for under 2 seconds on the target device after build optimization; record actual measurements.
- Cached home content should render before network refresh completes.
- One slow catalogue addon must not block other catalogue rows.
- Search must cancel stale queries.
- Provider stream resolution must use bounded concurrency (default 4 providers).
- A first accepted source should become playable without waiting for all providers.
- No network request on the main thread.
- No repeated full-manifest fetch for each provider invocation when a valid cached manifest exists.
- No live capability probing on each playback tap.
- No stream URL caching.
- Poster cache should have a hard size limit and LRU eviction.
- JSON caches need TTL and max size.
- Diagnostics should be bounded; automatically trim old records.
- The player must not keep multiple ExoPlayer instances or decode pipelines alive.

Benchmark with real providers and the target Android 12 device. Report:

- App process PSS/RSS at idle, home, source resolution and playback.
- Cold/warm home load time.
- Time to first search result.
- Time to first accepted playable source.
- Time to all providers completed.
- CPU and memory under 4 and 6 concurrent providers.
- Playback rebuffer count and dropped frames for test streams.

---

# 13. NETWORKING, SECURITY, AND PRIVACY

## 13.1 URL validation

- Permit only HTTP/HTTPS for remote addon and repository URLs unless there is a documented native deep-link scheme that is normalized into a verified HTTP endpoint.
- Reject `javascript:`, `data:`, `file:`, `content:`, `intent:` and unknown schemes.
- Normalize and display hostnames safely.
- Protect against redirect-to-local-network abuse; if local addon servers are supported, make local access an explicit advanced setting.
- Enforce a redirect cap.
- Protect against oversized responses and files.

## 13.2 Secrets

- Manifest URLs may include tokens. Encrypt sensitive URLs.
- Do not put tokens into analytics, crash reports, logs or support exports.
- Do not include signed playable URLs in persistent records.
- Do not leak one provider's stream headers into another provider's request.
- Redact query strings/path tokens from diagnostics.

## 13.3 Third-party code

- A CloudStream `.cs3` package is executable code. Install only after explicit user confirmation.
- Verify declared hashes.
- Display warning if there is no hash.
- Show the source repository and author information.
- Do not promise sandboxing.
- Provide a way to disable providers and remove repositories/extensions.

## 13.4 Legal and source behaviour

- The app must not implement DRM circumvention or access-control bypass.
- Respect source provider terms and applicable laws.
- Do not bundle copyrighted video content.
- Stream links are third-party provider results; Nuvio should not claim ownership of them.
- Preserve all open-source licenses and notices for reused code and dependencies.

---

# 14. DIAGNOSTICS AND LOGGING

A real application needs diagnostics because CloudStream sources vary in quality and can break independently.

Each resolution run should capture:

- Run ID and timestamp.
- Content identity hash or redacted title identifier.
- Provider ID/version.
- Search mode used (not secrets/query token data).
- Search start/end/duration.
- Candidate count.
- Candidate match decisions and reasons.
- Load start/end/duration.
- LoadLinks start/end/duration.
- Source count returned.
- First playable accepted timestamp.
- Error category and exception class (not raw private messages).
- Cancellation/timeout state.

Never log:

- Full addon manifest URLs when they contain credentials.
- Full CloudStream repository URLs if private.
- Authorization/cookie headers.
- Signed stream URLs or URL query tokens.
- Entire API response bodies.
- User data unrelated to the diagnostic event.

Diagnostics UI should show a provider timeline and allow copying a redacted report. The report must be useful without disclosing secrets.

---

# 15. CODE EXCERPTS AND PORTING GUIDANCE

The following excerpts are deliberately small. They are implementation anchors from the user's own repositories, not a replacement for reading and adapting the complete source files.

## 15.1 Addon manifest URL normalization

Adapt the current pattern from `AddonStore.java`:

```java
public static String normalizeManifestUrl(String raw) {
    if (raw == null) return "";
    String trimmed = raw.trim().replaceFirst("^stremio://", "https://");
    if (trimmed.isEmpty()) return "";
    if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) return "";

    int qIdx = trimmed.indexOf('?');
    String pathPart = qIdx >= 0 ? trimmed.substring(0, qIdx) : trimmed;
    String queryPart = qIdx >= 0 ? trimmed.substring(qIdx) : "";

    if (!pathPart.endsWith("/manifest.json")) {
        pathPart = pathPart.replaceAll("/+$", "") + "/manifest.json";
    }
    return pathPart + queryPart;
}
```

Nuvio must add URI parsing, host validation and encoded path handling. The original is a useful baseline, not a complete security validator.

## 15.2 Stremio catalogue/meta endpoints

The user's `StremioClient.java` already has the essential request shapes:

```java
/catalog/{type}/{catalogId}.json?search={query}
/meta/{type}/{id}.json
```

The code also builds a catalogue URL with `genre` and `search` extras and avoids long-lived caching for active search. Port only the catalogue and metadata calls to the Nuvio universal catalogue module. Do not port `fetchHttpStreams()` into the new playback architecture.

Reference: [StremioClient.java](https://github.com/Rashedul0103/nuvio-in-youtube/blob/main/morphe-patch/extensions/stremio/src/main/java/app/tubestream/extension/stremio/StremioClient.java)

## 15.3 ExoPlayer load-control pattern

Adapt the `DefaultLoadControl`/`ExoPlayer.Builder` pattern shown in Section 10.4 from the user's `YouTubeStyledPlayerActivity.java`. Keep:

- Custom but conservative buffer profile.
- `setBackBuffer(0, false)` unless a measured feature requires it.
- Correct header injection at the data-source layer.
- Per-source player lifecycle.
- Explicit release/error handling.

Remove all YouTube-specific resource IDs, `HostUiBridge`, Morphe hooks, YouTube overlay reuse, and any reliance on an Activity embedded in YouTube.

## 15.4 Bounded concurrency helper from MultiStremio

The user's `MultiStremio.kt` uses this pattern:

```kotlin
private const val FIRST_BATCH_GRACE_MS = 400L
private const val FIRST_BATCH_MAX_WAIT_MS = 1_800L

private suspend fun <T, R> List<T>.boundedAmap(
    maxConcurrent: Int = 8,
    transform: suspend (T) -> R,
): List<R> = boundedConcurrentMap(
    Semaphore(maxConcurrent.coerceAtLeast(1)),
    transform,
)
```

Adapt the concept, not necessarily the exact default. Nuvio's target default is 4 concurrent CloudStream providers, with user configuration up to 6. The first-batch grace logic should be moved into Nuvio's resolver and measured against actual provider call behaviour.

## 15.5 MultiStremio's CloudStream contract

The user's `MultiStremio.kt` defines `class MultiStremio : MainAPI()` and overrides `search`, `load` and `loadLinks`. This is evidence that an extension registers a CloudStream `MainAPI`; it is not proof that the plugin can run without the CloudStream host.

Reference: [MultiStremio.kt](https://github.com/Rashedul0103/Cloudstream-extension-/blob/main/MultiStremio/src/main/kotlin/com/multistremio/MultiStremio.kt)

---

# 16. TESTING STRATEGY — NO MOCK SUCCESS CLAIMS

Use unit tests, integration tests, instrumentation tests and real device tests. Mock data is acceptable for deterministic test cases, but every UI/result must clearly distinguish test fixtures from live provider responses.

## 16.1 Unit tests — Stremio catalogue

- Manifest URL normalisation for HTTPS, HTTP, trailing slash, existing manifest path, query token and `stremio://` input.
- Invalid schemes are rejected.
- Manifest resources in string and object formats.
- Unsupported resource/type is not requested.
- Catalogue query extras are URL-encoded correctly.
- Pagination and skip values.
- Metadata parsing with missing/null/unknown fields.
- Oversized JSON rejection.
- Stale cache fallback behaviour.
- Redirect downgrade/private destination rejection.
- Addon duplicate detection and order persistence.

## 16.2 Unit tests — content identity

- Exact IMDb ID match.
- Exact TMDB ID match.
- Same title but different year.
- Same title but movie vs series.
- Remake vs original.
- Original title vs translated/local title.
- Sequel with similar name.
- Missing year.
- Missing type.
- Missing external ID.
- Two candidates with near-equal scores.
- TV season/episode mismatch.
- User-confirmed mapping stored and invalidated correctly.

## 16.3 Unit tests — repository and plugin packages

- Parse repo manifest with one and multiple plugin lists.
- Parse plugin index with missing optional metadata.
- Duplicate internal names across repositories.
- Invalid plugin URL.
- File-size limit.
- Valid SHA-256.
- Hash mismatch.
- Missing hash warning.
- Interrupted download does not replace working installation.
- Version comparison and update logic.
- Plugin status handling (down/slow/beta).

## 16.4 CloudStream runtime integration tests

Must use the actual pinned runtime, not a fake registry.

- Install one real `.cs3` extension from a repository.
- Load extension and register `MainAPI`.
- Show provider metadata in Nuvio.
- Run provider search for an accessible test title.
- Validate the returned item.
- Call provider load.
- Call provider loadLinks.
- Receive a real source callback or a genuine error/no-source result.
- Disable provider and verify it is not queried.
- Uninstall provider and verify registry state.
- Update package and confirm provider re-registration.
- Restart app and confirm persisted extension metadata and runtime loading.
- Test one extension with a required extractor dependency.
- Test a broken extension; it must not crash the entire app or block other providers.

## 16.5 Resolver tests

- 1, 4 and 6 concurrent providers.
- First source returned before the slowest provider finishes.
- Slow provider times out without cancelling other jobs.
- Cancellation when user leaves the resolver.
- Malformed candidate does not crash session.
- Low-confidence candidate is not auto-accepted.
- Ambiguous candidates show manual selection.
- Duplicate source links merge correctly.
- Source ordering changes after late responses only according to the documented policy; do not silently reorder a row while the user is touching it.

## 16.6 Player tests

Use accessible test media and provider-returned streams that the user is authorized to access.

- HLS playback.
- Progressive MP4 playback.
- MKV with known supported codecs.
- Header-protected stream.
- Audio track selection.
- Subtitle selection and delay.
- Resume and start-over.
- Player background/foreground.
- Headphone unplug/audio focus.
- Network interruption and retry.
- Expired source URL and re-resolve.
- Unsupported format external-player fallback.
- No provider headers leaked to subtitle host.
- Player releases correctly when playback ends.

## 16.7 UI and device tests

- Fresh install and first-run setup.
- Add/remove/reorder Stremio addons.
- Add/remove CloudStream repositories.
- Install/update/uninstall extension.
- Search and detail browsing.
- Multiple season/episode selection.
- Manual provider-result confirmation.
- Home partial loading and offline cache.
- Backup export/import.
- Android 12 device installation and upgrade.
- Rotation and process recreation where applicable.
- Accessibility: content descriptions, focus, contrast and font scaling.

## 16.8 Test reporting

The final handover must include a test report with:

- Tests executed.
- Tests passed/failed/skipped.
- Device/emulator and Android version.
- CloudStream host commit.
- Extension repository used for runtime testing.
- Extension name/version/hash result.
- Real source-resolution result (redacted).
- Player test results.
- Known limitations.

Never mark a live integration test as passed merely because a unit test passed.

---

# 17. BUILD, SIGNING AND APK HANDOVER

## 17.1 Build variants

- `debug`: quick installable build for development and smoke testing.
- `release`: minified/optimized build with R8 rules verified against dynamic CloudStream plugins and reflection.

Dynamic plugin loading may rely on reflection and classes referenced by name. R8 must not remove/rename required host API/plugin entrypoint classes. Add keep rules based on the pinned upstream runtime and validate a real `.cs3` package in the release build, not only debug.

## 17.2 CI

Set up GitHub Actions or equivalent:

- Checkout pinned source/dependencies.
- Configure JDK and Android SDK.
- Run formatting/lint.
- Run unit tests.
- Build debug APK.
- Build release APK only when signing secrets are available.
- Upload APKs and mapping files as build artifacts.
- Record commit SHA and dependency/runtime version.

## 17.3 Signing

- Never commit a private signing keystore or passwords into Git.
- If the user supplies a signing key, configure it through local environment variables or CI secrets.
- If no release key is supplied, build and deliver a clearly labelled debug APK rather than pretending an unsigned APK is a final release.
- If the agent creates a new signing keystore for the user, hand over the `.jks` and passwords securely and explain that future updates must use the same key. Do not discard it.
- Provide SHA-256 checksum of every delivered APK.

## 17.4 Required final artifacts

At minimum:

```text
artifacts/
├── nuvio-debug.apk
├── nuvio-release.apk              # only if properly signed
├── SHA256SUMS.txt
├── BUILD_INFO.txt
├── TEST_REPORT.md
└── SOURCE_AND_LICENSES.md
```

The agent must provide:

- APK direct link/artifact.
- Exact version/build number.
- Whether it is debug or release signed.
- SHA-256 checksum.
- Minimum Android version.
- Install instructions.
- Whether the real CloudStream runtime and at least one real `.cs3` extension were tested.
- Known limitations.

A screenshot or UI preview is not a substitute for the APK.

---

# 18. IMPLEMENTATION PHASES AND GATES

Use these phases in order. Do not skip gates to make progress appear faster.

## Phase 0 — Repository and licensing audit

Tasks:

- Clone and inspect `nuvio-in-youtube`.
- Clone and inspect `Cloudstream-extension-`.
- Clone and pin official `recloudstream/cloudstream` source.
- Review licenses and notices in each repository and all dependencies.
- Identify reusable files and dependencies.
- Create a dependency compatibility matrix.
- Record commit SHAs and the exact source paths reused.

Gate: written architecture decision explaining how `.cs3` will actually execute in the Nuvio APK.

## Phase 1 — CloudStream runtime proof of concept

Tasks:

- Build the minimal host from the pinned CloudStream source.
- Rebrand package/app name to Nuvio without breaking host APIs.
- Add repository and parse `repo.json` + `plugins.json`.
- Download and verify a real `.cs3` file.
- Install/load it through the real plugin manager.
- Enumerate registered providers.
- Run one provider search/load/loadLinks test.
- Produce a minimal APK and runtime test log.

Gate: real extension runs inside Nuvio APK. No mock providers. No UI expansion before this gate passes.

## Phase 2 — App foundation and Nuvio navigation

Tasks:

- Establish project/module structure.
- Build the standalone Nuvio theme, bottom navigation and screen scaffolds.
- Implement the Home visual shell using Section 4.1.1 and the user's `MobilePreview.tsx` / `StremioActivity.java` references: featured hero, overlaid header, poster shelf components, collection-row components and empty/loading/error states.
- Implement state management and lifecycle-safe navigation, including retained tab/shelf scroll state.
- Keep the final UI native Compose; do not ship the React preview or a WebView wrapper.
- Remove or hide CloudStream UI areas that are not part of the Nuvio product, while preserving host runtime functionality.
- Add app version/about page and build metadata.

Gate: Nuvio-branded app launches reliably; CloudStream runtime still loads the test extension.

## Phase 3 — Stremio universal catalogue

Tasks:

- Port Stremio `AddonStore` and `StremioClient` catalogue/meta logic.
- Add addon manager and manifest preview.
- Parse resources/catalogues and search extras.
- Wire the Home hero and catalogue shelf components to real Stremio catalogue results; remove all preview fixture data.
- Build home rows and search across addons.
- Build metadata/detail pages and episode selector.
- Implement safe caches, stale fallback, progressive home-row loading and the adapted `PosterLoader` image pipeline.
- Verify hero selection, watched filtering, pinned collections, refresh and scroll restoration.

Gate: live Stremio manifest, catalogue, metadata and episode data load from real addons. The catalogue layer makes no stream requests.

## Phase 4 — Canonical identity and matching

Tasks:

- Implement `ContentIdentity` and `CatalogItem` models.
- Add canonical IDs and provider-local origin IDs.
- Implement candidate scoring and hard rejection rules.
- Add ambiguity confirmation UI.
- Add series episode identity checks.
- Build tests for title/year/type/episode collisions.

Gate: tests prove that same-title different-year/type candidates are not silently accepted.

## Phase 5 — CloudStream repository manager and provider registry

Tasks:

- Implement repository screens and index refresh.
- Download/hash-check/install/update/uninstall packages through real host runtime.
- Enumerate providers and persist enable/order/settings.
- Add capability config defaults and advanced overrides.
- Add provider permission/trust warnings.

Gate: install, update, disable and uninstall lifecycle survives app restart and works with real extensions.

## Phase 6 — Search/load/loadLinks adapter and stream resolver

Tasks:

- Implement Nuvio `CloudStreamRuntimeFacade`.
- Implement provider search query strategy.
- Map SearchResponse/LoadResponse/episode data to Nuvio models.
- Validate candidates.
- Call real `loadLinks` and collect links/subtitles.
- Implement bounded concurrency and progressive emission.
- Implement provider health and diagnostics.

Gate: actual providers return real playable links progressively; low-confidence matches require confirmation; provider failure isolation works.

## Phase 7 — Unified stream pipeline

Tasks:

- Port/adapt `StreamLogic.kt` pure Kotlin logic.
- Map CloudStream `ExtractorLink` into `PlayableSource`.
- Implement deduplication, filters, sorting and provider priority.
- Add source selection UI.

Gate: stream rows show accurate metadata and can be passed to the player with request headers intact.

## Phase 8 — Nuvio Media3 player

Tasks:

- Extract/adapt `YouTubeStyledPlayerActivity` player logic.
- Remove YouTube/Morphe/host UI references.
- Build standalone Nuvio Player screen.
- Implement buffer profiles, track selection, subtitles, gestures, resume, episode navigation and external player fallback.
- Add error recovery and lifecycle handling.

Gate: actual CloudStream-returned links play on Android 12 device; audio/subtitle/headers and lifecycle tests pass.

## Phase 9 — Library, settings, backup, polish

Tasks:

- Watchlist, history and resume.
- Settings pages and provider controls.
- Backup/export/import.
- Diagnostics UI.
- Accessibility, animation, empty states and error copy.

Gate: full user workflow works from first launch through playback and resume.

## Phase 10 — Release candidate and APK delivery

Tasks:

- Run all test suites.
- Test clean install and upgrade.
- Test low-RAM mode and 4/6 provider concurrency.
- Run R8/release build with dynamic plugin load checks.
- Sign build correctly.
- Generate checksums and source/license notices.
- Produce final report and APK links.

Gate: APK installed and tested on Android 12; extension runtime test passes; no critical crashes or unresolved data-loss issues.

---

# 19. ACCEPTANCE CRITERIA — DEFINITION OF DONE

The app is not complete until all mandatory items below are true.

## Home page and visual fidelity

- [ ] The Home layout follows the Nuvio in YouTube reference described in Section 4.1.1.
- [ ] The native app has a featured hero, floating/overlaid header, poster shelves, pinned collections and fixed Home/Search/Library/Settings navigation.
- [ ] The visual structure is implemented natively; no WebView-wrapped React homepage is shipped.
- [ ] All homepage content is live catalogue/library data; no preview fixture content is present in release builds.
- [ ] Empty, loading, stale, retry and missing-art states are functional.
- [ ] The app preserves the relevant scroll positions and respects accessibility/font scaling.

## Catalogue

- [ ] User can add at least two Stremio addon manifest URLs.
- [ ] Manifest preview shows actual addon metadata and supported resources.
- [ ] Home shows live catalogues from enabled addons.
- [ ] Search returns real catalogue results.
- [ ] Metadata/details are loaded from real meta endpoints where supported.
- [ ] Series episode data is selectable and preserved.
- [ ] Pagination works where supported.
- [ ] Slow addon does not block all other catalogues.
- [ ] Cache/stale fallback works.
- [ ] No Stremio stream endpoint is called by the playback resolver.

## CloudStream runtime

- [ ] User can add a real CloudStream repository.
- [ ] Repository manifest and `plugins.json` are fetched and parsed.
- [ ] Available extensions are listed with version/source details.
- [ ] User can download and install a `.cs3` file.
- [ ] Hash is checked when supplied.
- [ ] Missing hash is clearly disclosed.
- [ ] Actual CloudStream host loads the plugin.
- [ ] Provider `MainAPI` appears in Nuvio registry.
- [ ] Provider can be enabled/disabled.
- [ ] Update and removal work.
- [ ] At least one independent real provider has passed search/load/loadLinks integration testing.

## Identity and matching

- [ ] Title/year/type are passed to normal title-search providers.
- [ ] IDs are passed only to providers configured to accept those IDs.
- [ ] Wrong year and wrong media type are not silently matched.
- [ ] Ambiguous candidates require user confirmation.
- [ ] Weak matches are rejected.
- [ ] TV season/episode is validated.
- [ ] No per-provider metadata search fan-out is performed by default.

## Resolver and streams

- [ ] Provider calls use bounded concurrency.
- [ ] One provider failure does not break others.
- [ ] First valid source can be played before all providers finish.
- [ ] Time-to-first-source and all-provider completion are measured separately.
- [ ] Stream URLs/headers are not written to ordinary logs or history.
- [ ] Valid URLs and required headers reach the player.
- [ ] Filters/sorting/deduplication work.

## Player

- [ ] Media3 ExoPlayer runs as standalone Nuvio player.
- [ ] HLS and progressive MP4 tests pass.
- [ ] Supported MKV/codec tests pass.
- [ ] Audio/subtitle selection works.
- [ ] Playback speed/aspect ratio/seek controls work.
- [ ] Resume position works.
- [ ] Next episode behaviour works.
- [ ] External-player fallback works where compatible.
- [ ] Error states do not crash the app.
- [ ] Player releases resources correctly.

## Delivery

- [ ] Debug APK produced.
- [ ] Release APK produced if signing is configured.
- [ ] SHA-256 checksums provided.
- [ ] Build and test report provided.
- [ ] Source code and license notices provided.
- [ ] APK installed and smoke-tested on Android 12.

---

# 20. RISKS AND HOW TO HANDLE THEM

| Risk | Why it matters | Required response |
|---|---|---|
| CloudStream runtime is not embedded | `.cs3` extensions cannot execute in a plain app | Make runtime proof-of-concept Phase 1 and block further work until it passes. |
| Upstream CloudStream changes | Plugin APIs/dependencies may change | Pin a commit; do not float on latest master for release builds. Upgrade intentionally with tests. |
| GPL-3.0 obligations | Host code is GPL-3.0 | Preserve notices and fulfil distribution/source obligations. Audit all licenses before APK release. |
| Plugin code executes in app process | Third-party extensions are not sandboxed | Trust warning, source display, hash verification, explicit opt-in, minimal app permissions. |
| Title search returns wrong work | Similar titles/remakes/reboots | Candidate scoring, hard type/year/episode checks and manual confirmation. |
| Provider API differences | Some providers have custom search behaviour | Cached capability modes and optional overrides; no live probing waterfall. |
| Slow/broken providers | One bad provider can delay playback | Bounded concurrency, timeout, cancellation and progressive results. |
| Expiring stream links | Cached URLs may stop working | Never persist/cache playable URLs; re-resolve on expiry. |
| Headers are source-specific | Wrong header forwarding can break or leak access | Per-source request headers and host-scoped forwarding; redact logs. |
| Media3/container limits | File extension does not guarantee codec support | Test actual streams, display errors and offer external player. |
| R8 breaks reflection | Dynamic plugin classes may be renamed/removed | Add keep rules and test actual `.cs3` loading in release build. |
| Code from user repos is host-coupled | Activities/classes may rely on Morphe or CloudStream globals | Extract domain logic; do not copy giant Activities blindly. |

---

# 21. INSTRUCTIONS TO THE AI CODING AGENT

Treat this document as the authoritative product and engineering specification.

1. Do the work in the dedicated `Rashedul0103/Nuvio-Android` repository (or the repository URL supplied by the owner). Do not modify `nuvio-in-youtube`, `Cloudstream-extension-`, or `NuvioMobile` as the new app repository. If the dedicated repository has not yet been created, stop before remote writes and ask the owner to create the empty repository; do not silently use an existing project as a substitute. Create a clean Nuvio Android project and document all reference-source commits used.
2. Inspect all reference repositories before coding. Use their latest default branches for inspection, but pin exact commits in the final app.
3. Start with Phase 0 and Phase 1. Prove real CloudStream `.cs3` execution in the new APK before building the complete UI.
4. Treat Section 4.1.1 as a mandatory product design requirement. Inspect the user's current `MobilePreview.tsx` and native `StremioActivity.java` homepage implementation before implementing Home; record the exact source commit SHA used.
5. Recreate the homepage natively in Compose. Do not ship `MobilePreview.tsx`, a WebView preview, mock showcase records or YouTube/Morphe host dependencies.
6. Use actual live Stremio addon manifest/catalogue/meta HTTP requests for the catalogue layer. Never return fake success or invented content.
7. Use the actual CloudStream plugin runtime for extensions. Never simulate installed providers or fake `loadLinks` callbacks.
8. Keep the architecture split strict: Stremio addons are catalogue/metadata only; CloudStream extensions are streaming providers.
9. Reuse code from the user's repositories where appropriate, but refactor dependencies and remove old host-specific assumptions. Record each reused file and modification.
10. Do not blindly copy complete 100–300 KB Activities. Extract the tested logic into clear modules and keep only required UI code.
11. Do not use `HostUiBridge`, Morphe patch hooks, YouTube Activity lifecycle hooks, YouTube drawable/resource IDs or host player injection in the standalone app.
12. Use Media3 ExoPlayer as Nuvio's standalone player.
13. Never trust a provider's first title-search result. Apply content identity validation before loading sources.
14. Do not perform a TMDB/IMDb lookup for every provider. Use the catalogue's known IDs and only invoke provider-specific ID modes when supported.
15. Use bounded concurrency and progressive first-source delivery. Do not run 20 network calls at once on a phone.
16. Do not cache expiring stream URLs or write secrets to logs.
17. Add tests with every major module. A test fixture is not a live integration test; label them accurately.
18. Do not stop after a mock UI, web preview or architecture diagram. The final task is an Android APK built by GitHub Actions and downloadable as a workflow artifact.
19. Build through the committed GitHub Actions workflow, inspect its logs and artifact, install and test the produced APK on an Android 12 device/emulator, and do not claim success based only on compilation.
20. If a real technical blocker prevents a requirement, document the exact blocker, affected feature and evidence. Do not replace it with a fake implementation.
21. Keep the app responsive and resource-conscious on Android 12. Measure memory and latency rather than guessing.
22. At handover, provide source, APK, checksums, build metadata, test report, licences/attributions and known limitations.
23. Use the dedicated `Nuvio-Android` repository and the GitHub Actions workflow specified in Section 23. Do not rely on the AI agent workstation for Android SDK/Android Studio builds.
24. Commit the Gradle Wrapper and `.github/workflows/android-ci.yml`; verify a real workflow run and download/install its APK artifact before handover.
25. Keep signing keys and all credentials out of Git history. Use repository secrets only for an owner-approved release signing workflow.

The agent should make sensible implementation decisions without repeatedly asking the user to approve routine technical details. However, it must not silently make a licensing, signing-key, privacy or extension-trust decision that materially changes user rights or security.

---

# 22. REFERENCE INDEX

## User-owned repositories

- Nuvio / TubeStream: https://github.com/Rashedul0103/nuvio-in-youtube
- MultiStremio CloudStream extension: https://github.com/Rashedul0103/Cloudstream-extension-

## Official CloudStream host

- Repository: https://github.com/recloudstream/cloudstream
- Plugin manager: https://github.com/recloudstream/cloudstream/blob/master/app/src/main/java/com/lagradost/cloudstream3/plugins/PluginManager.kt
- Plugin base: https://github.com/recloudstream/cloudstream/blob/master/app/src/main/java/com/lagradost/cloudstream3/plugins/Plugin.kt
- Repository manager: https://github.com/recloudstream/cloudstream/blob/master/app/src/main/java/com/lagradost/cloudstream3/plugins/RepositoryManager.kt
- Base plugin API: https://github.com/recloudstream/cloudstream/blob/master/library/src/commonMain/kotlin/com/lagradost/cloudstream3/plugins/BasePlugin.kt
- CloudStream plugin annotation: https://github.com/recloudstream/cloudstream/blob/master/library/src/commonMain/kotlin/com/lagradost/cloudstream3/plugins/CloudstreamPlugin.kt
- License: https://github.com/recloudstream/cloudstream/blob/master/LICENSE

## Important architectural reminder

**Do not confuse these three things:**

- A Stremio addon is a remote HTTP service with a manifest and resources.
- A CloudStream repository is a metadata/index source that points to downloadable plugin packages.
- A CloudStream `.cs3` extension is executable code loaded by the CloudStream host runtime.

Nuvio must implement the proper client/host for each one. The catalogue can be built directly from the Stremio protocol. The streaming extension system must be backed by a genuine CloudStream-compatible runtime. The player consumes the final validated sources from that runtime.



---

# 23. DEDICATED GITHUB REPOSITORY AND GITHUB ACTIONS BUILD PIPELINE

This app must be developed in its own GitHub repository and built by GitHub-hosted runners. The coding agent's local machine is not assumed to have Android Studio, the Android SDK, emulator images, or sufficient disk space. **A green GitHub Actions build and a downloadable APK artifact are the primary build-delivery path.**

## 23.1 Repository identity and separation

Proposed repository:

- Owner: `Rashedul0103`
- Repository: `Nuvio-Android`
- URL after creation: `https://github.com/Rashedul0103/Nuvio-Android`
- Default branch: `main`
- Development branch: `develop` (create when the first app skeleton is ready)
- Initial visibility: Private during active development. The owner can make it public later after checking licences, source disclosures, signing and distribution implications.

Keep this repository independent from the reference projects:

- `Rashedul0103/nuvio-in-youtube` remains the reference for Nuvio's existing catalogue/UI/player implementation. Do not change its code to build the standalone app.
- `Rashedul0103/Cloudstream-extension-` remains the reference for MultiStremio/provider logic. Do not merge the CloudStream extension repository into the new app as though it were a host runtime.
- `Rashedul0103/NuvioMobile` is a separate existing project. Do not overwrite it or assume it is the new repository.

The app repository should contain the new standalone Android project, refactored source code, documentation, tests, Gradle wrapper, GitHub Actions workflows and license notices. It should not copy the complete old YouTube patch or include generated APKs in Git history.

## 23.2 Create the empty repository once

The available GitHub connection can inspect repositories and create/update files inside an existing repository, but it does not expose a create-repository operation. The owner must create the remote repository once through GitHub:

1. Open `https://github.com/new` while signed in as `Rashedul0103`.
2. Set the repository name to `Nuvio-Android`.
3. Choose **Private** initially.
4. Do not initialise it with a README, `.gitignore`, or licence if the starter bundle below will be pushed as the first commit. This avoids an unrelated initial-history merge.
5. Create the empty repository, then give the coding agent write access to this repository only.

If the owner has already created it, the agent must inspect its default branch and existing files first. Never force-push or replace existing content to make the repository match this specification.

The provided bootstrap archive contains the master plan, a starter README, `.gitignore`, Dependabot configuration, and the Android CI workflow. Extract it into the empty repository, commit and push it, or let the coding agent perform the equivalent setup after it receives repository access.

## 23.3 Required repository layout

The exact module paths may vary, but the repository must contain at least:

```text
Nuvio-Android/
├── .github/
│   ├── workflows/
│   │   └── android-ci.yml
│   └── dependabot.yml
├── app/                         # Native Android application module
├── core/
│   ├── model/
│   ├── common/
│   └── network/
├── data/
│   ├── local/
│   └── remote/
├── catalog/stremio/             # Stremio catalogue/metadata only
├── identity/                    # Content identity and candidate matching
├── cloudstream/                 # Genuine CloudStream runtime/host integration
├── resolver/                    # Bounded provider orchestration
├── streams/                     # Normalised sources and filtering
├── player/                      # Standalone Media3 player
├── feature/                      # Compose screens and navigation
├── docs/
│   ├── ARCHITECTURE.md
│   ├── SOURCE_REUSE.md
│   ├── CLOUDSTREAM_RUNTIME.md
│   ├── BUILDING.md
│   └── TESTING.md
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties
├── gradlew
├── gradlew.bat
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── README.md
├── LICENSES/                    # Third-party notices and licences
├── .gitignore
└── NUVIO_MASTER_BUILD_PLAN.md
```

Keep the project modular, but do not create empty modules just to match this tree. Add a module only when it contains real source/configuration or is required for the build graph.

## 23.4 Gradle and Android project requirements for CI

Before the first real CI build, the agent must commit all of the following:

- A working Gradle Wrapper: `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, and `gradle-wrapper.properties`.
- `settings.gradle.kts` including the real Android app module (normally `:app`).
- Root and module Gradle build files with pinned Android Gradle Plugin, Kotlin, Compose, Media3 and dependency versions.
- Version catalog `gradle/libs.versions.toml` where appropriate.
- A stable `applicationId`, `versionCode`, `versionName`, `minSdk`, `targetSdk`, and `compileSdk`.
- Unit tests for identity scoring, Stremio URL/resource handling, provider orchestration, stream filtering/deduplication and persistence logic.
- Android lint configured without blanket suppression of genuine issues.
- No dependency that requires a developer's local `local.properties` secret or an absolute filesystem path.

The current Nuvio reference patch used Java 17 and compile SDK 35. Those are starting reference values, **not permission to ignore the pinned CloudStream host's actual toolchain requirements**. The agent must inspect the exact CloudStream commit and Gradle/AGP requirements it pins, then synchronise `JAVA_VERSION`, `ANDROID_COMPILE_SDK`, and `ANDROID_BUILD_TOOLS` in the workflow with the project. Never make a random version upgrade just to get CI green.

Commit the Gradle Wrapper JAR and set executable mode on `gradlew` (`chmod +x gradlew`). Do not commit `local.properties`, `.gradle/`, `build/`, APKs, keystores, signing property files, access tokens, cookies or API credentials.

## 23.5 Mandatory Android CI workflow

Create `.github/workflows/android-ci.yml`. The workflow must run on:

- Pushes to `main` and `develop`.
- Pull requests targeting `main` and `develop`.
- Manual `workflow_dispatch` runs from the GitHub Actions tab.

It must use GitHub-hosted `ubuntu-latest` runners, provision a compatible JDK, install/accept the required Android SDK packages, validate/use the Gradle Wrapper, run unit tests and lint, assemble the debug APK, verify that the APK exists and is a valid archive, and upload the APK plus test/lint reports as workflow artifacts.

Starter workflow (the coding agent must keep it aligned with the actual module name and SDK/JDK versions):

```yaml
name: Android CI

on:
  push:
    branches: [main, develop]
  pull_request:
    branches: [main, develop]
  workflow_dispatch:

permissions:
  contents: read

concurrency:
  group: nuvio-android-${{ github.workflow }}-${{ github.ref }}
  cancel-in-progress: true

# Synchronise these versions with the pinned CloudStream host and Gradle build.
env:
  JAVA_VERSION: '17'
  ANDROID_COMPILE_SDK: '35'
  ANDROID_BUILD_TOOLS: '35.0.0'

jobs:
  debug-apk:
    name: Test and build debug APK
    runs-on: ubuntu-latest
    timeout-minutes: 60

    steps:
      - name: Checkout source
        uses: actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # actions/checkout v7.0.1

      - name: Set up JDK
        uses: actions/setup-java@77dd5b2ce225ea11469928ac317850245a74ae78 # actions/setup-java v6.2.0
        with:
          distribution: temurin
          java-version: ${{ env.JAVA_VERSION }}

      - name: Set up Gradle and restore dependency cache
        uses: gradle/actions/setup-gradle@50e97c2cd7a37755bbfafc9c5b7cafaece252f6e # gradle/actions v6.1.0
        with:
          # Uses the basic open-source cache provider; avoids the enhanced
          # caching component's separate proprietary terms.
          cache-provider: basic

      - name: Install Android SDK packages and accept licences
        run: |
          # Keep pipefail disabled only for the yes-to-sdkmanager licence pipe:
          # sdkmanager may exit before yes finishes writing, which is a harmless SIGPIPE.
          set -eu
          yes | sdkmanager --licenses >/dev/null
          set -o pipefail
          sdkmanager \
            "platform-tools" \
            "platforms;android-${ANDROID_COMPILE_SDK}" \
            "build-tools;${ANDROID_BUILD_TOOLS}"

      - name: Validate Gradle Wrapper
        run: |
          set -euo pipefail
          test -f ./gradlew
          test -f gradle/wrapper/gradle-wrapper.jar
          test -f gradle/wrapper/gradle-wrapper.properties
          chmod +x ./gradlew
          ./gradlew --version

      - name: Run unit tests, lint and assemble debug APK
        run: |
          set -euo pipefail
          ./gradlew --no-daemon --stacktrace \
            clean \
            testDebugUnitTest \
            lintDebug \
            assembleDebug

      - name: Verify APK output
        env:
          BUILD_TOOLS_VERSION: ${{ env.ANDROID_BUILD_TOOLS }}
        run: |
          set -euo pipefail
          mapfile -t apks < <(find . -type f \
            -path '*/build/outputs/apk/debug/*.apk' \
            -not -path '*/build/outputs/apk/androidTest/*' | sort)
          if [ "${#apks[@]}" -eq 0 ]; then
            echo 'No debug APK was produced. Check the Gradle module and assembleDebug task.' >&2
            find . -path '*/build/outputs/*' -type f -print || true
            exit 1
          fi
          SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
          if [ -z "${SDK_ROOT}" ]; then
            echo 'ANDROID_HOME and ANDROID_SDK_ROOT are both unset.' >&2
            exit 1
          fi
          for apk in "${apks[@]}"; do
            echo "Verifying: ${apk}"
            unzip -t "${apk}"
            "${SDK_ROOT}/build-tools/${BUILD_TOOLS_VERSION}/apksigner" verify --verbose "${apk}"
          done

      - name: Upload debug APK artifact
        uses: actions/upload-artifact@cf430e030ddbb5b0abf93d22962f4752f3646cd9 # actions/upload-artifact v7.0.2
        with:
          name: nuvio-debug-apk-${{ github.run_number }}
          path: '**/build/outputs/apk/debug/*.apk'
          if-no-files-found: error
          retention-days: 14

      - name: Upload test and lint reports
        if: always()
        uses: actions/upload-artifact@cf430e030ddbb5b0abf93d22962f4752f3646cd9 # actions/upload-artifact v7.0.2
        with:
          name: nuvio-ci-reports-${{ github.run_number }}
          path: |
            **/build/reports/tests/**
            **/build/reports/lint-results*
            **/build/test-results/testDebugUnitTest/**
          if-no-files-found: warn
          retention-days: 14

      - name: Add build hand-off instructions
        if: success()
        run: |
          {
            echo '## Nuvio debug APK'
            echo ''
            echo 'The debug build passed tests/lint and the APK was uploaded as a workflow artifact.'
            echo ''
            echo 'Open this workflow run and download the `nuvio-debug-apk` artifact.'
            echo 'Install the APK on the Android 12 test device and complete the manual smoke-test checklist.'
          } >> "$GITHUB_STEP_SUMMARY"
```

Important workflow notes:

- The workflow above is the first-build template. If the pinned CloudStream host requires JDK 21 (or another value), update the workflow and Gradle toolchain together. The build must use one tested, documented JDK configuration.
- If the app module is not named `app`, update output paths and tasks accordingly. Do not alter the architecture merely to fit the sample YAML.
- If an Android SDK package is already installed on the runner, `sdkmanager` may report it as already present. That is acceptable. Keep the requested SDK/build-tools versions synchronised with Gradle.
- Do not add `continue-on-error` to tests, lint, wrapper validation or APK verification. A broken test/build must fail the workflow.
- Do not let a workflow report success when no APK exists. `if-no-files-found: error` and the explicit APK search are mandatory.
- Do not run release signing on pull requests. Fork PRs must not receive signing credentials.
- The action references are pinned to full commit SHAs. Renovate/Dependabot may propose action updates; review changes instead of using mutable `@main` or `@master` references.

## 23.6 How the owner downloads the APK

After a successful run:

1. Open `https://github.com/Rashedul0103/Nuvio-Android`.
2. Open the **Actions** tab.
3. Select the latest **Android CI** workflow run for the commit/branch.
4. Confirm the test/build job is green.
5. In the run summary, scroll to **Artifacts** and download `nuvio-debug-apk-<run number>`.
6. Extract the ZIP and install the `.apk` on the Android test phone. Android may ask the user to allow installation from the chosen file manager/browser.
7. Keep the matching CI report artifact if investigating a crash or build failure.

The APK is not attached to the repository source automatically. It is a workflow artifact. GitHub retains artifacts for a limited period, configured above to 14 days. Re-run the workflow when a fresh artifact is required. GitHub distinguishes artifacts (deliverable build outputs) from caches (reusable downloaded dependencies and Gradle state); do not use the cache as APK storage.

## 23.7 Release APK signing — do not lose the signing identity

A debug APK from CI is sufficient for early testing and is signed with the Android debug key generated by the build environment. It is not a long-term release identity.

Before distributing a stable release APK:

1. Generate a dedicated release keystore securely outside the repository.
2. Back it up in at least two secure locations controlled by the owner.
3. Store the Base64-encoded keystore and passwords as GitHub Actions repository secrets, for example `NUVIO_KEYSTORE_BASE64`, `NUVIO_KEYSTORE_PASSWORD`, `NUVIO_KEY_ALIAS`, and `NUVIO_KEY_PASSWORD`.
4. Configure the Gradle `release` signing config to read only environment variables or injected Gradle properties. Never write credentials into committed Gradle files.
5. Add a tag-triggered `android-release.yml` workflow after the debug workflow is proven. It must run only on trusted tag pushes or explicit owner dispatch, decode the keystore into `$RUNNER_TEMP`, build `assembleRelease`, verify the APK signature with `apksigner`, and upload the signed APK artifact.
6. Do not expose secrets to PR workflows. Never print, upload, cache or commit the keystore or signing properties.

The app must remain buildable in debug mode when release secrets are absent. A missing release secret must not block ordinary development CI.

## 23.8 Recommended CI quality gates and future jobs

Initial required PR gate:

- Gradle Wrapper validation.
- `testDebugUnitTest` for unit tests.
- `lintDebug` for Android lint.
- `assembleDebug` to compile/package the real app.
- APK existence, ZIP integrity and signature verification.
- Upload of APK and test/lint reports.

Add these jobs once the app architecture has stabilised:

- Instrumented UI tests on an Android emulator. Include API 31 to represent the owner's Android 12 target; add a current supported API level as a second matrix entry.
- Runtime integration test proving a genuine CloudStream `.cs3` extension installs, loads, registers a provider and completes `search → load → loadLinks`.
- Stremio catalogue integration tests against live manifests/catalogue/meta resources, with separate deterministic fixture tests.
- A release job that builds signed APKs only on trusted tags.
- Dependency review, Dependabot alerts, Gradle dependency verification/locking, and an SBOM/licence report.

Do not make CI depend on private provider credentials or unreliable third-party streaming hosts for every pull request. Keep deterministic offline unit tests in PR CI. Put live provider smoke tests behind a manual or scheduled workflow with controlled test targets and no secret exposure to forked PRs.

## 23.9 GitHub settings and agent permissions

Recommended repository settings:

- Keep default workflow token permissions read-only.
- Allow GitHub Actions for the repository.
- Require pull requests for changes to `main`; keep `develop` as the integration branch if the owner wants it.
- Do not permit the coding agent to change repository visibility, secrets, branch protections or billing settings unless the owner explicitly authorises it.
- Give the coding agent write access to the Nuvio-Android repository only. It does not need admin access to the user's other repositories.
- Use pull requests for large or security-sensitive changes. Require CI to pass before merging when branch protection is configured.
- Enable Dependabot updates for Gradle dependencies and GitHub Actions.
- Keep app runtime data, API keys and user credentials out of GitHub Actions logs and Git history.

## 23.10 Definition of done for GitHub-based delivery

The GitHub build setup is not complete until all of these are true:

- [ ] Dedicated `Nuvio-Android` repository exists and the coding agent can clone/push a branch or open a PR.
- [ ] Gradle Wrapper and complete Android project are committed.
- [ ] `.github/workflows/android-ci.yml` is active on the default branch.
- [ ] A push and a pull request each trigger the expected CI workflow.
- [ ] A successful workflow runs tests, lint and the real Android Gradle build.
- [ ] A debug APK artifact is attached to each successful build.
- [ ] The owner can download and install the artifact on Android 12.
- [ ] Build reports are attached even when a build/test fails.
- [ ] The release keystore is safely backed up before a signed release pipeline is enabled.
- [ ] No secrets, keystores, generated binaries or private local configuration files are committed.

## 23.11 Official CI references

The workflow structure and action versions were checked against official documentation and repositories on 2026-12-25. Recheck their release notes before upgrading:

- GitHub workflow artifacts: https://docs.github.com/en/actions/concepts/workflows-and-actions/workflow-artifacts
- GitHub build and test with Gradle: https://docs.github.com/en/actions/tutorials/build-and-test-code/java-with-gradle
- Gradle's GitHub Actions integration: https://docs.gradle.org/current/userguide/github-actions.html
- Gradle setup action and cache-provider choices: https://github.com/gradle/actions/blob/main/docs/setup-gradle.md
- `actions/checkout` v7.0.1: https://github.com/actions/checkout/releases
- `actions/setup-java` v6.2.0: https://github.com/actions/setup-java/releases
- `gradle/actions/setup-gradle` v6.1.0: https://github.com/gradle/actions/releases
- `actions/upload-artifact` v7.0.2: https://github.com/actions/upload-artifact/releases

---

# 24. BOOTSTRAP BUNDLE AND FIRST HAND-OFF

The companion bootstrap ZIP is a starter package for the new repository. It includes:

- This complete master plan.
- `README.md` explaining the project and CI download path.
- `.gitignore` excluding Android build output, local SDK paths and signing material.
- `.github/workflows/android-ci.yml` with the pinned, least-privilege debug APK workflow.
- `.github/dependabot.yml` for Gradle and GitHub Actions updates.

The bootstrap bundle is not an Android application yet; it intentionally does not contain placeholder Activities, fake CloudStream APIs, an invented Gradle project, or a non-functional APK. The coding agent must create the real Android source project and Gradle Wrapper, then push those files. The first meaningful CI build must compile the actual Nuvio app and produce its APK.
