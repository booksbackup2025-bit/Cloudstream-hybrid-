import React, { useMemo, useState } from 'react';
import {
  ArrowLeft,
  Bookmark,
  BookmarkCheck,
  Home,
  Play,
  RefreshCw,
  Search,
  Settings,
  ShieldAlert,
  Library,
  X,
} from 'lucide-react';
import type {
  CloudStreamRepoState,
  LoadedAddon,
  NuvioThemeMode,
  PhoneTab,
  PhoneWidth,
  StremioCatalogItem,
  StremioCatalogShelf,
} from '../types/nuvio';

interface Props {
  theme: NuvioThemeMode;
  width: PhoneWidth;
  fontScale: 1 | 1.3;
  gridMode: boolean;
  showLabels: boolean;
  hideWatched: boolean;
  addons: LoadedAddon[];
  shelves: StremioCatalogShelf[];
  isLoading: boolean;
  watchlist: StremioCatalogItem[];
  watchedIds: Set<string>;
  repos: CloudStreamRepoState[];
  onToggleWatchlist: (item: StremioCatalogItem) => void;
  onToggleWatched: (id: string) => void;
  onRefresh: () => void;
  onOpenAddonsPanel: () => void;
}

function PosterFallback({ title }: { title: string }) {
  return (
    <div
      className="flex h-full w-full items-end p-2"
      style={{
        background: 'linear-gradient(155deg, var(--nv-surface-alt), var(--nv-surface))',
      }}
    >
      <span className="line-clamp-3 text-[11px] font-medium leading-tight" style={{ color: 'var(--nv-text-secondary)' }}>
        {title}
      </span>
    </div>
  );
}

function PosterCard({
  item,
  showLabel,
  className,
  onClick,
}: {
  item: StremioCatalogItem;
  showLabel: boolean;
  className?: string;
  onClick: () => void;
}) {
  const [imgFailed, setImgFailed] = useState(false);

  return (
    <button
      type="button"
      onClick={onClick}
      className={`group flex flex-col text-left focus-visible:outline-2 focus-visible:outline-offset-2 ${className ?? 'w-[92px] shrink-0'}`}
    >
      <div
        className="relative aspect-[2/3] w-full overflow-hidden rounded-[10px]"
        style={{ backgroundColor: 'var(--nv-surface-alt)' }}
      >
        {item.poster && !imgFailed ? (
          <img
            src={item.poster}
            alt={item.name}
            referrerPolicy="no-referrer"
            onError={() => setImgFailed(true)}
            className="h-full w-full object-cover transition-transform duration-200 group-hover:scale-[1.03]"
          />
        ) : (
          <PosterFallback title={item.name} />
        )}
      </div>
      {showLabel && (
        <span
          className="mt-1.5 truncate text-[11px] leading-snug"
          style={{ color: 'var(--nv-text)' }}
        >
          {item.name}
        </span>
      )}
    </button>
  );
}

export function NuvioPhonePreview({
  theme,
  width,
  fontScale,
  gridMode,
  showLabels,
  hideWatched,
  addons,
  shelves,
  isLoading,
  watchlist,
  watchedIds,
  repos,
  onToggleWatchlist,
  onToggleWatched,
  onRefresh,
  onOpenAddonsPanel,
}: Props) {
  const [tab, setTab] = useState<PhoneTab>('home');
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedItem, setSelectedItem] = useState<StremioCatalogItem | null>(null);
  const [showSourcesNotice, setShowSourcesNotice] = useState(false);
  const [heroImgFailed, setHeroImgFailed] = useState(false);

  const visibleShelves = useMemo(() => {
    return shelves.map((s) => ({
      ...s,
      items: hideWatched ? s.items.filter((i) => !watchedIds.has(i.id)) : s.items,
    }));
  }, [shelves, hideWatched, watchedIds]);

  const heroItem = useMemo(() => {
    const candidates = visibleShelves.flatMap((s) => s.items);
    const withBackdrop = candidates.find((c) => Boolean(c.background));
    return withBackdrop ?? candidates[0] ?? null;
  }, [visibleShelves]);

  const searchResults = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    const seen = new Set<string>();
    const all: StremioCatalogItem[] = [];
    for (const s of shelves) {
      for (const item of s.items) {
        if (seen.has(item.id)) continue;
        if (!q || item.name.toLowerCase().includes(q)) {
          seen.add(item.id);
          all.push(item);
        }
      }
    }
    return all.slice(0, 30);
  }, [shelves, searchQuery]);

  const savedSet = useMemo(() => new Set(watchlist.map((i) => i.id)), [watchlist]);
  const totalExtensions = repos.reduce((acc, r) => acc + r.extensions.length, 0);

  return (
    <div
      data-nuvio-theme={theme}
      data-testid="nuvio-phone-frame"
      className="relative mx-auto flex h-[740px] flex-col overflow-hidden rounded-[28px] border transition-colors duration-200"
      style={{
        width: `min(100%, ${width}px)`,
        backgroundColor: 'var(--nv-bg)',
        borderColor: 'var(--nv-border)',
        color: 'var(--nv-text)',
        fontSize: fontScale === 1.3 ? '18px' : '14px',
      }}
    >
      {/* Scrollable Screen Body */}
      <div className="relative flex-1 overflow-y-auto no-scrollbar pb-[80px]">
        {selectedItem ? (
          <div className="min-h-full">
            <div className="relative h-[220px] w-full overflow-hidden" style={{ backgroundColor: 'var(--nv-surface-alt)' }}>
              {(selectedItem.background || selectedItem.poster) && (
                <img
                  src={selectedItem.background ?? selectedItem.poster ?? ''}
                  alt={selectedItem.name}
                  referrerPolicy="no-referrer"
                  className="h-full w-full object-cover"
                />
              )}
              <div
                className="absolute inset-0"
                style={{
                  background: 'linear-gradient(180deg, rgba(0,0,0,0.5) 0%, transparent 45%, var(--nv-bg) 100%)',
                }}
              />
              <button
                type="button"
                aria-label="Back"
                onClick={() => {
                  setSelectedItem(null);
                  setShowSourcesNotice(false);
                }}
                className="absolute left-3 top-3 flex h-11 w-11 items-center justify-center rounded-full bg-black/50 text-white"
              >
                <ArrowLeft className="h-5 w-5" />
              </button>
            </div>
            <div className="space-y-4 px-4 pb-6">
              <div>
                <h3 className="font-display text-xl font-bold leading-tight" style={{ color: 'var(--nv-text)' }}>
                  {selectedItem.name}
                </h3>
                <p className="mt-1 text-xs" style={{ color: 'var(--nv-text-secondary)' }}>
                  {[selectedItem.type === 'SERIES' ? 'Series' : 'Movie', selectedItem.year, selectedItem.rating?.toFixed(1)]
                    .filter(Boolean)
                    .join(' · ')}
                  {selectedItem.imdbId ? ` · ${selectedItem.imdbId}` : ''}
                </p>
              </div>
              <div className="flex items-center gap-2.5">
                <button
                  type="button"
                  onClick={() => setShowSourcesNotice(true)}
                  className="flex min-h-[44px] flex-1 items-center justify-center gap-2 rounded-xl px-4 text-sm font-semibold whitespace-nowrap shrink-0"
                  style={{ backgroundColor: 'var(--nv-accent)', color: 'var(--nv-accent-fg)' }}
                >
                  <Play className="h-4 w-4 fill-current" />
                  Find Sources
                </button>
                <button
                  type="button"
                  aria-label={savedSet.has(selectedItem.id) ? 'Remove from watchlist' : 'Save to watchlist'}
                  onClick={() => onToggleWatchlist(selectedItem)}
                  className="flex min-h-[44px] min-w-[44px] items-center justify-center rounded-xl border px-3"
                  style={{ borderColor: 'var(--nv-border)', backgroundColor: 'var(--nv-surface)' }}
                >
                  {savedSet.has(selectedItem.id) ? (
                    <BookmarkCheck className="h-4 w-4" style={{ color: 'var(--nv-accent)' }} />
                  ) : (
                    <Bookmark className="h-4 w-4" />
                  )}
                </button>
              </div>
              {showSourcesNotice && (
                <div
                  className="rounded-xl border p-3.5 text-xs leading-relaxed"
                  style={{ borderColor: 'var(--nv-border)', backgroundColor: 'var(--nv-surface)', color: 'var(--nv-text-secondary)' }}
                >
                  <div className="mb-1 flex items-center gap-1.5 font-semibold" style={{ color: 'var(--nv-text)' }}>
                    <ShieldAlert className="h-4 w-4" style={{ color: 'var(--nv-accent)' }} />
                    Android Runtime Required
                  </div>
                  Nuvio never calls Stremio <code className="font-mono">/stream</code> endpoints. On Android,{' '}
                  <code className="font-mono">StreamResolver</code> dispatches this item&apos;s{' '}
                  <code className="font-mono">ContentIdentity</code> to installed CloudStream <code className="font-mono">.cs3</code>{' '}
                  providers ({totalExtensions} indexed from {repos.length} repo{repos.length === 1 ? '' : 's'}) and sends verified links to Media3 ExoPlayer.
                </div>
              )}
              {selectedItem.description && (
                <p className="text-[13px] leading-relaxed" style={{ color: 'var(--nv-text-secondary)' }}>
                  {selectedItem.description}
                </p>
              )}
              <button
                type="button"
                onClick={() => onToggleWatched(selectedItem.id)}
                className="text-xs font-medium underline underline-offset-4"
                style={{ color: 'var(--nv-text-secondary)' }}
              >
                {watchedIds.has(selectedItem.id) ? 'Mark as unwatched' : 'Mark as watched'}
              </button>
            </div>
          </div>
        ) : tab === 'home' ? (
          <div>
            {/* Floating Header over Hero or Solid Header when no hero */}
            <div
              className={`z-20 flex h-14 items-center justify-between px-4 ${heroItem ? 'absolute inset-x-0 top-0' : 'sticky top-0 border-b'}`}
              style={{
                background: heroItem
                  ? 'linear-gradient(180deg, rgba(0,0,0,0.68) 0%, rgba(0,0,0,0) 100%)'
                  : 'var(--nv-surface)',
                borderColor: 'var(--nv-border)',
              }}
            >
              <span
                className="font-display text-lg font-bold tracking-tight"
                style={{ color: heroItem ? '#ffffff' : 'var(--nv-text)' }}
              >
                Nuvio
              </span>
              <div className="flex items-center gap-1">
                <button
                  type="button"
                  aria-label="Refresh catalogues"
                  onClick={onRefresh}
                  disabled={isLoading}
                  className="flex h-11 w-11 items-center justify-center rounded-full"
                  style={{ color: heroItem ? '#ffffff' : 'var(--nv-text)' }}
                >
                  <RefreshCw className={`h-4 w-4 ${isLoading ? 'animate-spin' : ''}`} />
                </button>
                <button
                  type="button"
                  aria-label="Open search"
                  onClick={() => setTab('search')}
                  className="flex h-11 w-11 items-center justify-center rounded-full"
                  style={{ color: heroItem ? '#ffffff' : 'var(--nv-text)' }}
                >
                  <Search className="h-4 w-4" />
                </button>
              </div>
            </div>

            {heroItem ? (
              <div
                className="relative h-[268px] w-full overflow-hidden"
                style={{ backgroundColor: 'var(--nv-surface-alt)' }}
              >
                {(heroItem.background || heroItem.poster) && !heroImgFailed ? (
                  <img
                    src={heroItem.background ?? heroItem.poster ?? ''}
                    alt={heroItem.name}
                    referrerPolicy="no-referrer"
                    onError={() => setHeroImgFailed(true)}
                    className="h-full w-full object-cover"
                  />
                ) : (
                  <div className="h-full w-full" style={{ background: 'linear-gradient(145deg, #1b2230, #0d1016)' }} />
                )}
                <div
                  className="absolute inset-0"
                  style={{
                    background: 'linear-gradient(180deg, rgba(0,0,0,0.42) 0%, rgba(0,0,0,0.28) 48%, var(--nv-bg) 100%)',
                  }}
                />
                <div className="absolute inset-x-0 bottom-0 px-4 pb-3.5">
                  <button type="button" onClick={() => setSelectedItem(heroItem)} className="text-left">
                    <h2 className="font-display text-[22px] font-bold leading-tight text-white">
                      {heroItem.name}
                    </h2>
                  </button>
                  <p className="mt-1 text-xs text-white/80">
                    {[heroItem.type === 'SERIES' ? 'Series' : 'Movie', heroItem.year, heroItem.rating?.toFixed(1)]
                      .filter(Boolean)
                      .join(' · ')}
                  </p>
                  <div className="mt-2.5 flex items-center gap-2.5">
                    <button
                      type="button"
                      onClick={() => {
                        setSelectedItem(heroItem);
                        setShowSourcesNotice(true);
                      }}
                      className="flex min-h-[40px] items-center gap-1.5 rounded-full px-5 text-xs font-semibold whitespace-nowrap shrink-0"
                      style={{ backgroundColor: 'var(--nv-accent)', color: 'var(--nv-accent-fg)' }}
                    >
                      <Play className="h-3.5 w-3.5 fill-current" />
                      Watch
                    </button>
                    <button
                      type="button"
                      onClick={() => onToggleWatchlist(heroItem)}
                      className="flex min-h-[40px] items-center gap-1.5 rounded-full border border-white/30 bg-black/40 px-4 text-xs font-medium text-white whitespace-nowrap shrink-0"
                    >
                      {savedSet.has(heroItem.id) ? (
                        <BookmarkCheck className="h-3.5 w-3.5" />
                      ) : (
                        <Bookmark className="h-3.5 w-3.5" />
                      )}
                      {savedSet.has(heroItem.id) ? 'Saved' : 'Save'}
                    </button>
                  </div>
                </div>
              </div>
            ) : (
              <div className="px-4 pt-5">
                <div
                  className="rounded-2xl border p-5"
                  style={{ backgroundColor: 'var(--nv-surface)', borderColor: 'var(--nv-border)' }}
                >
                  <h2 className="font-display text-base font-semibold" style={{ color: 'var(--nv-text)' }}>
                    {isLoading ? 'Loading Stremio catalogues…' : 'No live catalogue loaded yet'}
                  </h2>
                  <p className="mt-1.5 text-xs leading-relaxed" style={{ color: 'var(--nv-text-secondary)' }}>
                    This preview only displays real Stremio addon responses — never fake movies. Add or refresh a Stremio addon on the right panel to populate the featured hero and poster shelves.
                  </p>
                  <div className="mt-4 flex items-center gap-2">
                    <button
                      type="button"
                      onClick={onRefresh}
                      className="min-h-[40px] rounded-xl px-4 text-xs font-semibold whitespace-nowrap shrink-0"
                      style={{ backgroundColor: 'var(--nv-accent)', color: 'var(--nv-accent-fg)' }}
                    >
                      {isLoading ? 'Loading…' : 'Retry Load'}
                    </button>
                    <button
                      type="button"
                      onClick={onOpenAddonsPanel}
                      className="min-h-[40px] rounded-xl border px-4 text-xs font-medium whitespace-nowrap shrink-0"
                      style={{ borderColor: 'var(--nv-border)', color: 'var(--nv-text)' }}
                    >
                      Manage Addons
                    </button>
                  </div>
                </div>
              </div>
            )}

            {/* Catalogue Shelves */}
            <div className="mt-4 space-y-5">
              {visibleShelves.map((shelf) => (
                <section key={shelf.key}>
                  <div className="mb-2 flex items-center justify-between px-4">
                    <h3 className="truncate text-[13px] font-semibold" style={{ color: 'var(--nv-text)' }}>
                      {shelf.title}
                    </h3>
                    <span className="shrink-0 text-[11px]" style={{ color: 'var(--nv-text-muted)' }}>
                      {shelf.isStale ? 'Offline cache' : shelf.addonName}
                    </span>
                  </div>
                  {shelf.error ? (
                    <div className="flex items-center justify-between px-4 text-xs" style={{ color: 'var(--nv-text-secondary)' }}>
                      <span className="truncate">{shelf.error}</span>
                      <button
                        type="button"
                        onClick={onRefresh}
                        className="ml-3 shrink-0 font-semibold"
                        style={{ color: 'var(--nv-accent)' }}
                      >
                        Retry
                      </button>
                    </div>
                  ) : gridMode ? (
                    <div className="grid grid-cols-3 gap-2.5 px-4">
                      {shelf.items.slice(0, 9).map((item) => (
                        <PosterCard
                          key={`${shelf.key}:${item.id}`}
                          item={item}
                          showLabel={showLabels}
                          className="w-full"
                          onClick={() => setSelectedItem(item)}
                        />
                      ))}
                    </div>
                  ) : (
                    <div className="flex gap-2.5 overflow-x-auto px-4 no-scrollbar">
                      {shelf.items.slice(0, 14).map((item) => (
                        <PosterCard
                          key={`${shelf.key}:${item.id}`}
                          item={item}
                          showLabel={showLabels}
                          onClick={() => setSelectedItem(item)}
                        />
                      ))}
                    </div>
                  )}
                </section>
              ))}

              {/* Pinned Collections (rendered independently per Section 4.1.1) */}
              {watchlist.length > 0 && (
                <section>
                  <div className="mb-2 flex items-center justify-between px-4">
                    <h3 className="text-[13px] font-semibold" style={{ color: 'var(--nv-text)' }}>
                      Pinned Watchlist
                    </h3>
                    <span className="text-[11px]" style={{ color: 'var(--nv-text-muted)' }}>
                      Collection
                    </span>
                  </div>
                  <div className="flex gap-2.5 overflow-x-auto px-4 no-scrollbar">
                    {watchlist.map((item) => (
                      <PosterCard
                        key={`pin:${item.id}`}
                        item={item}
                        showLabel={showLabels}
                        onClick={() => setSelectedItem(item)}
                      />
                    ))}
                  </div>
                </section>
              )}
            </div>
          </div>
        ) : tab === 'search' ? (
          <div className="px-4 pt-4">
            <div className="relative flex items-center">
              <Search className="pointer-events-none absolute left-3 h-4 w-4" style={{ color: 'var(--nv-text-muted)' }} />
              <input
                type="search"
                aria-label="Search loaded catalogues"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Search Stremio catalogues…"
                className="h-11 w-full rounded-xl border pl-9 pr-9 text-sm outline-none"
                style={{
                  backgroundColor: 'var(--nv-surface)',
                  borderColor: 'var(--nv-border)',
                  color: 'var(--nv-text)',
                }}
              />
              {searchQuery && (
                <button
                  type="button"
                  aria-label="Clear search"
                  onClick={() => setSearchQuery('')}
                  className="absolute right-2 flex h-8 w-8 items-center justify-center"
                >
                  <X className="h-4 w-4" style={{ color: 'var(--nv-text-muted)' }} />
                </button>
              )}
            </div>
            <p className="mt-2.5 text-[11px]" style={{ color: 'var(--nv-text-muted)' }}>
              Searches enabled Stremio catalogue items only. CloudStream providers run after you open a title.
            </p>
            <div className="mt-4 grid grid-cols-3 gap-2.5">
              {searchResults.map((item) => (
                <PosterCard
                  key={`sr:${item.id}`}
                  item={item}
                  showLabel={true}
                  className="w-full"
                  onClick={() => setSelectedItem(item)}
                />
              ))}
            </div>
            {searchResults.length === 0 && (
              <p className="mt-10 text-center text-xs" style={{ color: 'var(--nv-text-secondary)' }}>
                {shelves.length === 0 ? 'Load a catalogue addon first to search items.' : 'No matching catalogue items.'}
              </p>
            )}
          </div>
        ) : tab === 'library' ? (
          <div className="space-y-5 px-4 pt-5">
            <h2 className="font-display text-lg font-bold" style={{ color: 'var(--nv-text)' }}>
              Library
            </h2>
            <section>
              <h3 className="mb-2 text-[13px] font-semibold" style={{ color: 'var(--nv-text)' }}>
                Continue Watching
              </h3>
              <p className="rounded-xl border p-3.5 text-xs" style={{ borderColor: 'var(--nv-border)', backgroundColor: 'var(--nv-surface)', color: 'var(--nv-text-secondary)' }}>
                Continue Watching stays at the top of Library per Section 4.1.1. Resume positions are stored in Room on Android without signed URLs.
              </p>
            </section>
            <section>
              <h3 className="mb-2 text-[13px] font-semibold" style={{ color: 'var(--nv-text)' }}>
                Watchlist · {watchlist.length}
              </h3>
              {watchlist.length === 0 ? (
                <p className="text-xs" style={{ color: 'var(--nv-text-muted)' }}>
                  Tap Save on any title to pin it here.
                </p>
              ) : (
                <div className="grid grid-cols-3 gap-2.5">
                  {watchlist.map((item) => (
                    <PosterCard
                      key={`lib:${item.id}`}
                      item={item}
                      showLabel={true}
                      className="w-full"
                      onClick={() => setSelectedItem(item)}
                    />
                  ))}
                </div>
              )}
            </section>
          </div>
        ) : (
          <div className="space-y-4 px-4 pt-5">
            <h2 className="font-display text-lg font-bold" style={{ color: 'var(--nv-text)' }}>
              Settings
            </h2>
            <div className="divide-y rounded-2xl border" style={{ borderColor: 'var(--nv-border)', backgroundColor: 'var(--nv-surface)' }}>
              <div className="flex items-center justify-between px-4 py-3 text-xs">
                <span>Catalogue Addons</span>
                <span className="tabular-nums" style={{ color: 'var(--nv-text-secondary)' }}>{addons.length}</span>
              </div>
              <div className="flex items-center justify-between px-4 py-3 text-xs">
                <span>CloudStream Repos</span>
                <span className="tabular-nums" style={{ color: 'var(--nv-text-secondary)' }}>{repos.length}</span>
              </div>
              <div className="flex items-center justify-between px-4 py-3 text-xs">
                <span>Theme Variant</span>
                <span className="capitalize" style={{ color: 'var(--nv-text-secondary)' }}>{theme}</span>
              </div>
              <div className="flex items-center justify-between px-4 py-3 text-xs">
                <span>Layout</span>
                <span style={{ color: 'var(--nv-text-secondary)' }}>{gridMode ? 'Grid' : 'Horizontal Rail'}</span>
              </div>
              <div className="flex items-center justify-between px-4 py-3 text-xs">
                <span>Concurrency Cap</span>
                <span className="tabular-nums" style={{ color: 'var(--nv-text-secondary)' }}>4 providers</span>
              </div>
            </div>
          </div>
        )}
      </div>

      {/* Material 3 Navigation Bar with tonal pill active indicator */}
      <nav
        aria-label="Nuvio mobile navigation"
        className="absolute inset-x-0 bottom-0 z-30 grid h-[72px] grid-cols-4 items-center border-t"
        style={{ backgroundColor: 'var(--nv-nav)', borderColor: 'var(--nv-border)' }}
      >
        {(
          [
            { id: 'home', label: 'Home', Icon: Home },
            { id: 'search', label: 'Search', Icon: Search },
            { id: 'library', label: 'Library', Icon: Library },
            { id: 'settings', label: 'Settings', Icon: Settings },
          ] as const
        ).map(({ id, label, Icon }) => {
          const active = tab === id;
          return (
            <button
              key={id}
              type="button"
              onClick={() => {
                setSelectedItem(null);
                setTab(id);
              }}
              aria-current={active ? 'page' : undefined}
              className="flex min-h-[48px] flex-col items-center justify-center gap-1 transition-colors"
              style={{ color: active ? 'var(--nv-text)' : 'var(--nv-text-muted)' }}
            >
              <span
                className="flex h-8 w-14 items-center justify-center rounded-full transition-colors duration-200"
                style={{
                  backgroundColor: active ? 'var(--nv-accent-container)' : 'transparent',
                  color: active ? 'var(--nv-on-accent-container)' : 'var(--nv-text-muted)',
                }}
              >
                <Icon className="h-[18px] w-[18px]" strokeWidth={active ? 2.25 : 1.75} />
              </span>
              <span className={`text-[11px] leading-none ${active ? 'font-semibold' : 'font-medium'}`}>
                {label}
              </span>
            </button>
          );
        })}
      </nav>
    </div>
  );
}
