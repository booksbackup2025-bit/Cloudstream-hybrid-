# Nuvio Android Architecture

## Non-Negotiable Ecosystem Split

```text
Stremio Addon Manifests
        │
        ▼
catalog/stremio (manifest / catalog / meta ONLY — never /stream or /subtitles)
        │
        ▼
identity (ContentIdentity + CandidateScorer + hard rejection rules)
        │
        ▼
cloudstream/runtime (pinned recloudstream/cloudstream host facade)
        │
        ▼
resolver (bounded semaphore 1–6 default 4, SupervisorJob, 400ms grace / 1800ms cap)
        │
        ▼
streams (PlayableSource normalization, StreamLogic parser, dedupe, filter, sort)
        │
        ▼
player (standalone AndroidX Media3 ExoPlayer, per-source headers, backBuffer = 0)
```

## Module Dependency Rules

- `:catalog:stremio` MUST NOT depend on `:cloudstream:runtime` or `:streams`.
- `:cloudstream:runtime` MUST NOT call Stremio HTTP endpoints to execute native providers.
- `:player` receives only a validated `PlayableSource` model, never raw provider JSON or `ExtractorLink`.
- `:core:model` contains pure Kotlin models shared across modules with zero Android framework dependencies.
- Sensitive addon manifest URLs and repository URLs are encrypted via Android Keystore AES-GCM in `:data:local`.
- Playable stream URLs and request headers are never persisted to Room, ordinary logs, or diagnostic exports.
