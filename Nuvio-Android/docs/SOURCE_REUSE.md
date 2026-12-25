# Source Reuse & Reference Tracking

This repository is structured to adapt proven domain logic from the owner's reference repositories without carrying over YouTube/Morphe host hooks or mock fixtures.

| Reference repository | Source path | Nuvio target | Status / Note |
|---|---|---|---|
| `nuvio-in-youtube` | `src/components/MobilePreview.tsx` | `:app` `HomeScreen.kt` | Recreated natively in Compose (no WebView, no fixture data). |
| `nuvio-in-youtube` | `src/index.css` | `:app` `NuvioTheme.kt` | Palette tokens translated (`dark`, `amoled`, `light`, `catppuccin`, `material-you`). |
| `nuvio-in-youtube` | `StremioClient.java` | `:catalog:stremio` | Catalogue/meta/manifest only; `/stream` calls removed. |
| `nuvio-in-youtube` | `AddonStore.java` | `:data:local` `EncryptedAddonStore.kt` | AES-GCM Keystore pattern ported with Nuvio key alias. |
| `nuvio-in-youtube` | `PosterLoader.java` | `:data:local` `PosterCache.kt` | Memory LRU + bounded disk cache strategy. |
| `nuvio-in-youtube` | `YouTubeStyledPlayerActivity.java` | `:player` `NuvioPlayerController.kt` & `NuvioPlayerActivity.kt` | Standalone Media3 ExoPlayer; all YouTube/Morphe hooks removed. |
| `Cloudstream-extension-` | `StreamLogic.kt` | `:streams` `StreamLogic.kt` | Pure Kotlin parsing, filtering, dedupe, and sorting adapted to `PlayableSource`. |
| `Cloudstream-extension-` | `BoundedConcurrentMap.kt` | `:core:common` `BoundedConcurrency.kt` | Global semaphore scheduling (default 4, range 1–6). |
| `recloudstream/cloudstream` | `PluginManager.kt`, `RepositoryManager.kt` | `:cloudstream:runtime` | Pinned commit SHA to be recorded upon Phase 0/1 local clone. |

> Note: `Rashedul0103/nuvio-in-youtube` and `Rashedul0103/Cloudstream-extension-` were not publicly reachable during automated workspace generation. Pin their exact commit SHAs and diff any ported logic once pushed into GitHub.
