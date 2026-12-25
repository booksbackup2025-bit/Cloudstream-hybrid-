# CloudStream Runtime Integration Guide

## Why a `.cs3` file requires the real host runtime

A CloudStream `.cs3` package is compiled Android DEX plugin code loaded dynamically via `PathClassLoader` inside the CloudStream host environment. It is **not** JSON metadata and **not** executable by copying `MultiStremio.kt` or adding a `compileOnly` API artifact.

## Phase 1 Gate (Required before release)

1. Pin a specific commit SHA from `https://github.com/recloudstream/cloudstream` and record it here.
2. Integrate the pinned host runtime module (`PluginManager.kt`, `Plugin.kt`, `RepositoryManager.kt`, `BasePlugin.kt`, `MainAPI`, `APIHolder`, extractor APIs, HTTP host services).
3. Wire `CloudStreamHostAdapter` in `:cloudstream:runtime` to delegate directly to the pinned host classes:
   - `installExtension()` → `PackageVerifier.verifyAndStage()` → `PluginManager.loadPlugin(...)`
   - `installedProviders()` → `APIHolder.allProviders`
   - `search()` → `MainAPI.search(query)`
   - `load()` → `MainAPI.load(url)`
   - `loadLinks()` → `MainAPI.loadLinks(data, isCasting, subtitleCallback, callback)`
4. Install and verify at least one real third-party `.cs3` extension on an Android 12 (API 31) device/emulator completing `search → load → loadLinks`.
5. Test dynamic `.cs3` loading in a **release (R8 minified)** build, not only debug.

## Current status

This scaffold provides the real `CloudStreamRepositoryManager`, `PackageVerifier` (SHA-256 + bounded download + atomic staging), `ProviderCapabilityStore`, and `CloudStreamRuntimeFacade` boundary interface with explicit error categories (`NOT_INSTALLED`, `PLUGIN_LOAD_FAILED`, `API_INCOMPATIBLE`, `PROVIDER_DISABLED`, `NO_SEARCH_RESULTS`, `LOAD_FAILED`, `NO_STREAMS`, `RESOLVE_TIMEOUT`, `NETWORK_ERROR`, `UNKNOWN_ERROR`).

It intentionally refuses to fake installed providers or simulate `loadLinks` responses. Until the pinned `recloudstream/cloudstream` host runtime is attached in Phase 1, `CloudStreamHostAdapter` returns `NOT_INSTALLED` / `PLUGIN_LOAD_FAILED` honestly.

## Security & Trust Model

- Extensions execute in the app process with the app's granted permissions — classloader loading is **not** a sandbox.
- Always show the first-install executable-code warning, repository source, version, and SHA-256 verification status.
- Unhashed packages require explicit user opt-in.
- Keep GPL-3.0 compliance notices intact (see `LICENSES/GPL-3.0-NOTICE.md`).
