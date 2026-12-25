import React, { useCallback, useEffect, useRef, useState } from 'react';
import { Download, Moon, Plus, RefreshCw, Sun, Trash2 } from 'lucide-react';
import { NuvioPhonePreview } from './components/NuvioPhonePreview';
import { ProjectFilesView } from './components/ProjectFilesView';
import { ArchitectureView } from './components/ArchitectureView';
import { BuildCiView } from './components/BuildCiView';
import { normalizeSha256Hash, normalizeStremioManifestUrl } from './utils/safeUrl';
import type {
  CloudStreamExtensionMeta,
  CloudStreamRepoState,
  LoadedAddon,
  NuvioThemeMode,
  PhoneWidth,
  StremioCatalogItem,
  StremioCatalogShelf,
} from './types/nuvio';

type WorkspaceTab = 'preview' | 'files' | 'architecture' | 'ci';

const DEFAULT_ADDON_URL = 'https://v3-cinemeta.strem.io/manifest.json';

function M3Switch({
  checked,
  label,
  onChange,
}: {
  checked: boolean;
  label: string;
  onChange: (next: boolean) => void;
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      onClick={() => onChange(!checked)}
      className="flex min-h-[44px] w-full items-center justify-between gap-4 rounded-[16px] px-4 py-2 text-left transition-colors hover:bg-[var(--md-sys-color-surface-container-high)]"
    >
      <span className="text-sm text-[var(--md-sys-color-on-surface)]">{label}</span>
      <span
        className={`relative inline-flex h-7 w-12 shrink-0 items-center rounded-full border-2 transition-colors duration-200 ${
          checked
            ? 'border-[var(--md-sys-color-primary)] bg-[var(--md-sys-color-primary)]'
            : 'border-[var(--md-sys-color-outline)] bg-[var(--md-sys-color-surface-container-highest)]'
        }`}
      >
        <span
          className={`inline-block rounded-full transition-all duration-200 ${
            checked
              ? 'h-5 w-5 translate-x-[22px] bg-[var(--md-sys-color-on-primary)]'
              : 'h-3.5 w-3.5 translate-x-[4px] bg-[var(--md-sys-color-outline)]'
          }`}
        />
      </span>
    </button>
  );
}

function parseStremioMetas(rawMetas: unknown[], addonId: string): StremioCatalogItem[] {
  const out: StremioCatalogItem[] = [];
  for (const m of rawMetas) {
    if (!m || typeof m !== 'object') continue;
    const obj = m as Record<string, unknown>;
    const id = typeof obj.id === 'string' ? obj.id.trim() : '';
    const name = typeof obj.name === 'string' ? obj.name.trim() : '';
    if (!id || !name) continue;
    const rawType = typeof obj.type === 'string' ? obj.type.toLowerCase() : 'other';
    const type =
      rawType === 'movie' ? 'MOVIE' : rawType === 'series' ? 'SERIES' : rawType === 'anime' ? 'ANIME' : 'OTHER';
    const releaseStr = typeof obj.releaseInfo === 'string' ? obj.releaseInfo : '';
    const yearMatch = /\b(19|20)\d{2}\b/.exec(releaseStr);
    const year =
      typeof obj.year === 'number'
        ? obj.year
        : yearMatch
          ? Number.parseInt(yearMatch[0], 10)
          : null;
    const ratingNum =
      typeof obj.imdbRating === 'string'
        ? Number.parseFloat(obj.imdbRating)
        : typeof obj.imdbRating === 'number'
          ? obj.imdbRating
          : null;

    out.push({
      id,
      type,
      name,
      year,
      rating: ratingNum && !Number.isNaN(ratingNum) ? ratingNum : null,
      poster: typeof obj.poster === 'string' ? obj.poster : null,
      background: typeof obj.background === 'string' ? obj.background : null,
      description: typeof obj.description === 'string' ? obj.description : null,
      imdbId: id.startsWith('tt') ? id.split(':')[0] : null,
      sourceAddonId: addonId,
    });
  }
  return out;
}

export default function App() {
  const [activeTab, setActiveTab] = useState<WorkspaceTab>('preview');
  const [appDark, setAppDark] = useState<boolean>(() => {
    const saved = localStorage.getItem('nuvio_app_dark');
    return saved === 'false' ? false : true;
  });
  const [theme, setTheme] = useState<NuvioThemeMode>(() => {
    const saved = localStorage.getItem('nuvio_theme');
    return saved === 'amoled' || saved === 'light' || saved === 'catppuccin' || saved === 'material-you'
      ? saved
      : 'dark';
  });
  const [phoneWidth, setPhoneWidth] = useState<PhoneWidth>(393);
  const [fontScale, setFontScale] = useState<1 | 1.3>(1);
  const [gridMode, setGridMode] = useState(false);
  const [showLabels, setShowLabels] = useState(true);
  const [hideWatched, setHideWatched] = useState(false);

  const [addonUrls, setAddonUrls] = useState<string[]>([DEFAULT_ADDON_URL]);
  const [addonInput, setAddonInput] = useState('');
  const [addonError, setAddonError] = useState<string | null>(null);
  const [addons, setAddons] = useState<LoadedAddon[]>([]);
  const [shelves, setShelves] = useState<StremioCatalogShelf[]>([]);
  const [loadingCatalogs, setLoadingCatalogs] = useState(false);

  const [repoInput, setRepoInput] = useState('');
  const [repoError, setRepoError] = useState<string | null>(null);
  const [loadingRepo, setLoadingRepo] = useState(false);
  const [repos, setRepos] = useState<CloudStreamRepoState[]>([]);

  const [watchlist, setWatchlist] = useState<StremioCatalogItem[]>(() => {
    try {
      const raw = localStorage.getItem('nuvio_watchlist');
      return raw ? (JSON.parse(raw) as StremioCatalogItem[]) : [];
    } catch {
      return [];
    }
  });
  const [watchedIds, setWatchedIds] = useState<Set<string>>(() => {
    try {
      const raw = localStorage.getItem('nuvio_watched');
      return raw ? new Set(JSON.parse(raw) as string[]) : new Set();
    } catch {
      return new Set();
    }
  });

  const addonSectionRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    document.documentElement.classList.toggle('dark', appDark);
    localStorage.setItem('nuvio_app_dark', String(appDark));
  }, [appDark]);

  useEffect(() => {
    localStorage.setItem('nuvio_theme', theme);
  }, [theme]);

  useEffect(() => {
    localStorage.setItem('nuvio_watchlist', JSON.stringify(watchlist));
  }, [watchlist]);

  useEffect(() => {
    localStorage.setItem('nuvio_watched', JSON.stringify([...watchedIds]));
  }, [watchedIds]);

  const handleToggleAppTheme = () => {
    setAppDark((prev) => {
      const next = !prev;
      setTheme(next ? 'dark' : 'light');
      return next;
    });
  };

  const loadAllAddons = useCallback(async (urls: string[]) => {
    if (urls.length === 0) {
      setAddons([]);
      setShelves([]);
      return;
    }
    setLoadingCatalogs(true);
    const nextAddons: LoadedAddon[] = [];
    const nextShelves: StremioCatalogShelf[] = [];

    for (const url of urls) {
      try {
        const res = await fetch(`/api/stremio/fetch?url=${encodeURIComponent(url)}`);
        const payload = (await res.json()) as {
          ok: boolean;
          data?: {
            id?: string;
            name?: string;
            version?: string;
            resources?: unknown[];
            catalogs?: { type: string; id: string; name?: string; extra?: { name: string }[] }[];
          };
          error?: string;
        };
        if (!payload.ok || !payload.data) {
          throw new Error(payload.error ?? 'Manifest request failed');
        }
        const m = payload.data;
        const addonId = m.id ?? url;
        const addonName = m.name ?? 'Stremio Addon';
        const resources = (m.resources ?? [])
          .map((r) =>
            typeof r === 'string'
              ? r
              : typeof r === 'object' && r && 'name' in r
                ? String((r as { name: unknown }).name)
                : '',
          )
          .filter(Boolean);
        const catalogs = (m.catalogs ?? []).slice(0, 4).map((c) => ({
          type: c.type,
          id: c.id,
          name: c.name ?? c.id,
          supportsSearch: Array.isArray(c.extra) && c.extra.some((e) => e.name === 'search'),
        }));
        nextAddons.push({
          id: addonId,
          name: addonName,
          version: m.version ?? '0.0.0',
          manifestUrl: url,
          resources,
          catalogs,
          enabled: true,
        });

        const base = url.replace(/\/manifest\.json(\?.*)?$/i, '');
        for (const cat of catalogs.slice(0, 3)) {
          const typeLabel =
            cat.type === 'movie' ? 'Movies' : cat.type === 'series' ? 'Series' : cat.type;
          const shelfTitle = cat.name.toLowerCase().includes(cat.type.toLowerCase())
            ? cat.name
            : `${cat.name} ${typeLabel}`;
          const catUrl = `${base}/catalog/${encodeURIComponent(cat.type)}/${encodeURIComponent(cat.id)}.json`;
          try {
            const cRes = await fetch(`/api/stremio/fetch?url=${encodeURIComponent(catUrl)}`);
            const cPayload = (await cRes.json()) as {
              ok: boolean;
              data?: { metas?: unknown[] };
              error?: string;
            };
            if (!cPayload.ok) throw new Error(cPayload.error ?? 'Catalogue fetch failed');
            const items = parseStremioMetas(cPayload.data?.metas ?? [], addonId);
            nextShelves.push({
              key: `${addonId}:${cat.type}:${cat.id}`,
              title: shelfTitle,
              addonName,
              items,
            });
          } catch (err) {
            nextShelves.push({
              key: `${addonId}:${cat.type}:${cat.id}`,
              title: shelfTitle,
              addonName,
              items: [],
              error: err instanceof Error ? err.message : 'Failed to load shelf',
            });
          }
        }
      } catch (err) {
        nextAddons.push({
          id: url,
          name: new URL(url).hostname,
          version: '—',
          manifestUrl: url,
          resources: [],
          catalogs: [],
          enabled: true,
          error: err instanceof Error ? err.message : 'Unavailable',
        });
      }
    }

    setAddons(nextAddons);
    setShelves(nextShelves);
    setLoadingCatalogs(false);
  }, []);

  useEffect(() => {
    void loadAllAddons(addonUrls);
  }, [addonUrls, loadAllAddons]);

  const handleAddAddon = (e: React.FormEvent) => {
    e.preventDefault();
    setAddonError(null);
    const norm = normalizeStremioManifestUrl(addonInput);
    if (!norm.isValid || !norm.normalizedUrl) {
      setAddonError(norm.reason ?? 'Enter a valid Stremio manifest URL');
      return;
    }
    if (addonUrls.includes(norm.normalizedUrl)) {
      setAddonError('That addon is already added.');
      return;
    }
    setAddonUrls((prev) => [...prev, norm.normalizedUrl!]);
    setAddonInput('');
  };

  const handleRemoveAddon = (url: string) => {
    setAddonUrls((prev) => prev.filter((u) => u !== url));
  };

  const handleAddRepo = async (e: React.FormEvent) => {
    e.preventDefault();
    setRepoError(null);
    const raw = repoInput.trim();
    if (!raw) {
      setRepoError('Enter a CloudStream repo.json URL');
      return;
    }
    setLoadingRepo(true);
    try {
      const res = await fetch(`/api/cloudstream/repo?url=${encodeURIComponent(raw)}`);
      const payload = (await res.json()) as {
        ok: boolean;
        manifest?: { name?: string; description?: string };
        extensions?: CloudStreamExtensionMeta[];
        errors?: string[];
        error?: string;
      };
      if (!payload.ok || !payload.manifest) {
        throw new Error(payload.error ?? 'Failed to parse repository');
      }
      setRepos((prev) => [
        ...prev.filter((r) => r.url !== raw),
        {
          url: raw,
          name: payload.manifest!.name ?? 'CloudStream Repository',
          description: payload.manifest!.description,
          extensions: payload.extensions ?? [],
          errors: payload.errors ?? [],
        },
      ]);
      setRepoInput('');
    } catch (err) {
      setRepoError(err instanceof Error ? err.message : 'Repository fetch failed');
    } finally {
      setLoadingRepo(false);
    }
  };

  const toggleWatchlist = (item: StremioCatalogItem) => {
    setWatchlist((prev) =>
      prev.some((i) => i.id === item.id) ? prev.filter((i) => i.id !== item.id) : [item, ...prev],
    );
  };

  const toggleWatched = (id: string) => {
    setWatchedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const scrollToAddons = () => {
    setActiveTab('preview');
    setTimeout(() => addonSectionRef.current?.scrollIntoView({ behavior: 'smooth', block: 'center' }), 80);
  };

  return (
    <div className="min-h-screen bg-[var(--md-sys-color-background)] text-[var(--md-sys-color-on-surface)]">
      {/* Material 3 Top App Bar (Clean 3-Zone Contract) */}
      <header className="sticky top-0 z-40 border-b border-[var(--md-sys-color-outline-variant)] bg-[var(--md-sys-color-surface-container-low)]/95 backdrop-blur-md">
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-4 sm:gap-8 sm:px-6">
          <button
            type="button"
            onClick={() => setActiveTab('preview')}
            className="font-display text-lg font-bold tracking-tight text-[var(--md-sys-color-on-surface)] whitespace-nowrap shrink-0"
          >
            Nuvio
          </button>

          <nav aria-label="Workspace sections" className="flex items-center gap-1 sm:gap-2">
            {(
              [
                { id: 'preview', label: 'Preview', short: 'Preview' },
                { id: 'files', label: 'Files', short: 'Files' },
                { id: 'architecture', label: 'Architecture', short: 'Arch' },
                { id: 'ci', label: 'Build & CI', short: 'CI' },
              ] as const
            ).map(({ id, label, short }) => {
              const active = activeTab === id;
              return (
                <button
                  key={id}
                  type="button"
                  onClick={() => setActiveTab(id)}
                  aria-current={active ? 'page' : undefined}
                  className={`min-h-[38px] rounded-full px-3 text-[13px] font-medium transition-colors whitespace-nowrap shrink-0 sm:px-4 ${
                    active
                      ? 'bg-[var(--md-sys-color-primary-container)] text-[var(--md-sys-color-on-primary-container)]'
                      : 'text-[var(--md-sys-color-on-surface-variant)] hover:bg-[var(--md-sys-color-surface-container-high)] hover:text-[var(--md-sys-color-on-surface)]'
                  }`}
                >
                  <span className="sm:hidden">{short}</span>
                  <span className="hidden sm:inline">{label}</span>
                </button>
              );
            })}
          </nav>

          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={handleToggleAppTheme}
              aria-label={appDark ? 'Switch to light Material 3 theme' : 'Switch to dark Material 3 theme'}
              className="flex h-10 w-10 items-center justify-center rounded-full bg-[var(--md-sys-color-secondary-container)] text-[var(--md-sys-color-on-secondary-container)] transition-opacity hover:opacity-90"
            >
              {appDark ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
            </button>
            <a
              href="/api/project/download"
              className="hidden min-h-[40px] items-center gap-2 rounded-full bg-[var(--md-sys-color-primary)] px-5 text-xs font-semibold text-[var(--md-sys-color-on-primary)] transition-opacity hover:opacity-90 whitespace-nowrap shrink-0 sm:flex"
            >
              <Download className="h-3.5 w-3.5" />
              Download ZIP
            </a>
          </div>
        </div>
      </header>

      <main>
        {activeTab === 'preview' && (
          <div className="mx-auto grid max-w-7xl grid-cols-1 items-start gap-8 px-4 py-8 sm:px-6 lg:grid-cols-[minmax(360px,450px)_1fr]">
            {/* Left Column: Faithful Nuvio Mobile Preview */}
            <div className="w-full">
              <NuvioPhonePreview
                theme={theme}
                width={phoneWidth}
                fontScale={fontScale}
                gridMode={gridMode}
                showLabels={showLabels}
                hideWatched={hideWatched}
                addons={addons}
                shelves={shelves}
                isLoading={loadingCatalogs}
                watchlist={watchlist}
                watchedIds={watchedIds}
                repos={repos}
                onToggleWatchlist={toggleWatchlist}
                onToggleWatched={toggleWatched}
                onRefresh={() => void loadAllAddons(addonUrls)}
                onOpenAddonsPanel={scrollToAddons}
              />
            </div>

            {/* Right Column: Material 3 Tonal Control Cards */}
            <div className="space-y-6">
              <div>
                <h1 className="font-display text-2xl font-bold tracking-tight text-[var(--md-sys-color-on-surface)]">
                  Nuvio Android Companion
                </h1>
                <p className="mt-1.5 max-w-xl text-sm leading-relaxed text-[var(--md-sys-color-on-surface-variant)]">
                  Material Design 3 workspace paired with the full modular Kotlin, Jetpack Compose, Media3, and GitHub Actions repository.
                </p>
              </div>

              {/* Appearance & Layout Card */}
              <section className="space-y-4 rounded-[24px] bg-[var(--md-sys-color-surface-container)] p-5">
                <h2 className="font-display text-base font-semibold text-[var(--md-sys-color-on-surface)]">
                  Appearance & Layout
                </h2>

                <div className="flex flex-wrap items-center gap-2">
                  {(
                    [
                      { id: 'dark', label: 'Dark' },
                      { id: 'amoled', label: 'AMOLED' },
                      { id: 'light', label: 'Light' },
                      { id: 'catppuccin', label: 'Catppuccin' },
                      { id: 'material-you', label: 'Material You' },
                    ] as const
                  ).map((t) => (
                    <button
                      key={t.id}
                      type="button"
                      onClick={() => {
                        setTheme(t.id);
                        setAppDark(t.id !== 'light');
                      }}
                      className={`min-h-[38px] rounded-full border px-4 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                        theme === t.id
                          ? 'border-transparent bg-[var(--md-sys-color-primary-container)] text-[var(--md-sys-color-on-primary-container)]'
                          : 'border-[var(--md-sys-color-outline-variant)] text-[var(--md-sys-color-on-surface-variant)] hover:bg-[var(--md-sys-color-surface-container-high)]'
                      }`}
                    >
                      {t.label}
                    </button>
                  ))}
                </div>

                <div className="flex flex-wrap gap-6 pt-1 text-xs">
                  <div className="flex items-center gap-2">
                    <span className="text-[var(--md-sys-color-outline)]">Width</span>
                    <div className="inline-flex overflow-hidden rounded-full border border-[var(--md-sys-color-outline-variant)]">
                      {([360, 393, 432] as const).map((w) => (
                        <button
                          key={w}
                          type="button"
                          onClick={() => setPhoneWidth(w)}
                          className={`min-h-[34px] px-3 font-mono tabular-nums transition-colors ${
                            phoneWidth === w
                              ? 'bg-[var(--md-sys-color-secondary-container)] text-[var(--md-sys-color-on-secondary-container)] font-semibold'
                              : 'text-[var(--md-sys-color-on-surface-variant)] hover:bg-[var(--md-sys-color-surface-container-high)]'
                          }`}
                        >
                          {w}dp
                        </button>
                      ))}
                    </div>
                  </div>
                  <div className="flex items-center gap-2">
                    <span className="text-[var(--md-sys-color-outline)]">Font</span>
                    <div className="inline-flex overflow-hidden rounded-full border border-[var(--md-sys-color-outline-variant)]">
                      {([1, 1.3] as const).map((sc) => (
                        <button
                          key={sc}
                          type="button"
                          onClick={() => setFontScale(sc)}
                          className={`min-h-[34px] px-3 font-mono tabular-nums transition-colors ${
                            fontScale === sc
                              ? 'bg-[var(--md-sys-color-secondary-container)] text-[var(--md-sys-color-on-secondary-container)] font-semibold'
                              : 'text-[var(--md-sys-color-on-surface-variant)] hover:bg-[var(--md-sys-color-surface-container-high)]'
                          }`}
                        >
                          {sc.toFixed(1)}×
                        </button>
                      ))}
                    </div>
                  </div>
                </div>

                <div className="divide-y divide-[var(--md-sys-color-outline-variant)]/50 border-t border-[var(--md-sys-color-outline-variant)]/60 pt-2">
                  <M3Switch checked={gridMode} label="Grid shelf layout" onChange={setGridMode} />
                  <M3Switch checked={showLabels} label="Show poster labels" onChange={setShowLabels} />
                  <M3Switch checked={hideWatched} label="Hide watched items" onChange={setHideWatched} />
                </div>
              </section>

              {/* Stremio Catalogue Addons Card */}
              <section
                ref={addonSectionRef}
                className="space-y-4 rounded-[24px] bg-[var(--md-sys-color-surface-container)] p-5"
              >
                <div className="flex items-center justify-between gap-3">
                  <div>
                    <h2 className="font-display text-base font-semibold text-[var(--md-sys-color-on-surface)]">
                      Stremio Catalogue Addons
                    </h2>
                    <p className="mt-0.5 text-xs text-[var(--md-sys-color-on-surface-variant)]">
                      Manifest, catalogue, and metadata only. Stream endpoints are blocked.
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => void loadAllAddons(addonUrls)}
                    disabled={loadingCatalogs}
                    className="flex min-h-[38px] items-center gap-1.5 rounded-full bg-[var(--md-sys-color-secondary-container)] px-4 text-xs font-medium text-[var(--md-sys-color-on-secondary-container)] hover:opacity-90 whitespace-nowrap shrink-0"
                  >
                    <RefreshCw className={`h-3.5 w-3.5 ${loadingCatalogs ? 'animate-spin' : ''}`} />
                    Refresh
                  </button>
                </div>

                <form onSubmit={handleAddAddon} className="flex gap-2">
                  <input
                    type="text"
                    aria-label="Stremio addon manifest URL"
                    value={addonInput}
                    onChange={(e) => setAddonInput(e.target.value)}
                    placeholder="https://v3-cinemeta.strem.io/manifest.json"
                    className="h-11 flex-1 rounded-full border border-[var(--md-sys-color-outline-variant)] bg-[var(--md-sys-color-surface-container-lowest)] px-4 font-mono text-xs text-[var(--md-sys-color-on-surface)] outline-none focus:border-[var(--md-sys-color-primary)]"
                  />
                  <button
                    type="submit"
                    className="flex h-11 items-center gap-1.5 rounded-full bg-[var(--md-sys-color-primary)] px-5 text-xs font-semibold text-[var(--md-sys-color-on-primary)] whitespace-nowrap shrink-0"
                  >
                    <Plus className="h-4 w-4" />
                    Add
                  </button>
                </form>
                {addonError && <p className="text-xs text-[var(--md-sys-color-error)]">{addonError}</p>}

                <ul className="divide-y divide-[var(--md-sys-color-outline-variant)]/50 rounded-[18px] bg-[var(--md-sys-color-surface-container-low)]">
                  {addons.length === 0 ? (
                    <li className="px-4 py-3.5 text-xs text-[var(--md-sys-color-on-surface-variant)]">
                      No catalogue addons configured.
                    </li>
                  ) : (
                    addons.map((a) => (
                      <li key={a.manifestUrl} className="flex items-start justify-between gap-3 px-4 py-3.5">
                        <div className="min-w-0">
                          <div className="text-sm font-medium text-[var(--md-sys-color-on-surface)]">
                            {a.name}
                            <span className="ml-2 text-xs font-normal text-[var(--md-sys-color-outline)]">
                              {a.version}
                            </span>
                          </div>
                          <div className="mt-0.5 truncate text-xs text-[var(--md-sys-color-on-surface-variant)]">
                            {a.error
                              ? `Unavailable: ${a.error}`
                              : `${a.catalogs.length} catalogues · ${a.resources.join(', ') || 'manifest only'}`}
                          </div>
                        </div>
                        <button
                          type="button"
                          aria-label={`Remove ${a.name}`}
                          onClick={() => handleRemoveAddon(a.manifestUrl)}
                          className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-[var(--md-sys-color-on-surface-variant)] hover:bg-[var(--md-sys-color-error-container)] hover:text-[var(--md-sys-color-on-error-container)]"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </li>
                    ))
                  )}
                </ul>
              </section>

              {/* CloudStream Repository Inspector Card */}
              <section className="space-y-4 rounded-[24px] bg-[var(--md-sys-color-surface-container)] p-5">
                <div>
                  <h2 className="font-display text-base font-semibold text-[var(--md-sys-color-on-surface)]">
                    CloudStream Repository Inspector
                  </h2>
                  <p className="mt-0.5 text-xs text-[var(--md-sys-color-on-surface-variant)]">
                    Inspects real <code className="font-mono">repo.json</code> and{' '}
                    <code className="font-mono">plugins.json</code> indexes. Executing{' '}
                    <code className="font-mono">.cs3</code> extensions requires the Android host runtime.
                  </p>
                </div>

                <form onSubmit={handleAddRepo} className="flex gap-2">
                  <input
                    type="text"
                    aria-label="CloudStream repository URL"
                    value={repoInput}
                    onChange={(e) => setRepoInput(e.target.value)}
                    placeholder="https://raw.githubusercontent.com/.../repo.json"
                    className="h-11 flex-1 rounded-full border border-[var(--md-sys-color-outline-variant)] bg-[var(--md-sys-color-surface-container-lowest)] px-4 font-mono text-xs text-[var(--md-sys-color-on-surface)] outline-none focus:border-[var(--md-sys-color-primary)]"
                  />
                  <button
                    type="submit"
                    disabled={loadingRepo}
                    className="h-11 rounded-full bg-[var(--md-sys-color-secondary-container)] px-5 text-xs font-semibold text-[var(--md-sys-color-on-secondary-container)] hover:opacity-90 whitespace-nowrap shrink-0"
                  >
                    {loadingRepo ? 'Checking…' : 'Inspect'}
                  </button>
                </form>
                {repoError && <p className="text-xs text-[var(--md-sys-color-error)]">{repoError}</p>}

                {repos.length > 0 && (
                  <div className="space-y-3">
                    {repos.map((repo) => (
                      <div
                        key={repo.url}
                        className="rounded-[18px] bg-[var(--md-sys-color-surface-container-low)] p-4"
                      >
                        <div className="flex items-baseline justify-between gap-2">
                          <h3 className="text-xs font-semibold text-[var(--md-sys-color-on-surface)]">
                            {repo.name}
                          </h3>
                          <span className="text-[11px] tabular-nums text-[var(--md-sys-color-outline)]">
                            {repo.extensions.length} extensions
                          </span>
                        </div>
                        {repo.extensions.slice(0, 6).map((ext) => {
                          const hasValidHash = Boolean(normalizeSha256Hash(ext.fileHash));
                          return (
                            <div
                              key={`${repo.url}:${ext.internalName}`}
                              className="mt-2.5 flex items-center justify-between border-t border-[var(--md-sys-color-outline-variant)]/50 pt-2 text-[11px]"
                            >
                              <span className="truncate font-medium text-[var(--md-sys-color-on-surface)]">
                                {ext.name} v{ext.version}
                              </span>
                              <span
                                className={
                                  hasValidHash
                                    ? 'text-[var(--md-sys-color-on-tertiary-container)]'
                                    : 'text-[var(--md-sys-color-primary)]'
                                }
                              >
                                {hasValidHash ? 'SHA-256 present' : 'No hash supplied'}
                              </span>
                            </div>
                          );
                        })}
                      </div>
                    ))}
                  </div>
                )}
              </section>
            </div>
          </div>
        )}

        {activeTab === 'files' && <ProjectFilesView />}
        {activeTab === 'architecture' && <ArchitectureView />}
        {activeTab === 'ci' && <BuildCiView />}
      </main>
    </div>
  );
}
