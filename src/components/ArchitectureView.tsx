import React, { useMemo, useState } from 'react';
import { ArrowRight } from 'lucide-react';
import { evaluateCandidateBatch, type ContentIdentity, type ProviderCandidate } from '../utils/identityMatcher';
import { parseStreamLabel } from '../utils/streamLogic';
import type { ContentType } from '../utils/safeUrl';

const PIPELINE = [
  {
    step: '01',
    title: 'Stremio Catalogue Addons',
    role: 'Manifest, catalogues, search, posters, and episode metadata only. Never calls /stream or /subtitles.',
  },
  {
    step: '02',
    title: 'ContentIdentity & Matcher',
    role: 'Validates exact IMDb/TMDB IDs, media type, year (±1), and TV season/episode before loading streams.',
  },
  {
    step: '03',
    title: 'CloudStream Host Runtime',
    role: 'Verifies SHA-256 hashes on .cs3 extensions and invokes MainAPI search → load → loadLinks via facade.',
  },
  {
    step: '04',
    title: 'Resolver & StreamLogic',
    role: 'Bounded semaphore (1–6, default 4), 400ms first-batch grace, linear-safe label parsing, header-aware dedupe.',
  },
  {
    step: '05',
    title: 'Media3 ExoPlayer',
    role: 'Standalone player with Low/Balanced/Stable buffer profiles, backBuffer=0, scoped headers, and external fallback.',
  },
];

export function ArchitectureView() {
  const [targetTitle, setTargetTitle] = useState('The Office');
  const [targetYear, setTargetYear] = useState('2005');
  const [targetType, setTargetType] = useState<ContentType>('SERIES');
  const [targetImdb, setTargetImdb] = useState('tt0386676');

  const [candTitle, setCandTitle] = useState('The Office');
  const [candYear, setCandYear] = useState('2001');
  const [candType, setCandType] = useState<ContentType>('SERIES');
  const [candImdb, setCandImdb] = useState('');

  const [sampleLabel, setSampleLabel] = useState(
    '2160p WEB-DL HEVC Dolby Vision Dual Audio English Hindi 14.5 GB',
  );

  const matchResults = useMemo(() => {
    const identity: ContentIdentity = {
      type: targetType,
      canonicalTitle: targetTitle,
      year: targetYear ? Number.parseInt(targetYear, 10) : null,
      imdbId: targetImdb || null,
    };
    const candidates: ProviderCandidate[] = [
      {
        id: 'custom',
        providerId: 'test-provider',
        title: candTitle,
        year: candYear ? Number.parseInt(candYear, 10) : null,
        contentType: candType,
        imdbId: candImdb || null,
      },
    ];
    return evaluateCandidateBatch(identity, candidates);
  }, [targetTitle, targetYear, targetType, targetImdb, candTitle, candYear, candType, candImdb]);

  const parsedStream = useMemo(() => parseStreamLabel(sampleLabel), [sampleLabel]);
  const res = matchResults[0];

  const fieldCls =
    'h-10 w-full rounded-xl border border-[var(--md-sys-color-outline-variant)] bg-[var(--md-sys-color-surface-container-lowest)] px-3 text-xs text-[var(--md-sys-color-on-surface)] outline-none focus:border-[var(--md-sys-color-primary)]';

  return (
    <div className="mx-auto max-w-7xl space-y-8 px-6 py-8">
      <div className="border-b border-[var(--md-sys-color-outline-variant)] pb-5">
        <h1 className="font-display text-2xl font-bold tracking-tight text-[var(--md-sys-color-on-surface)]">
          Architecture & Core Rule Sandboxes
        </h1>
        <p className="mt-1 max-w-2xl text-sm text-[var(--md-sys-color-on-surface-variant)]">
          Strict ecosystem separation mirrored in both the Kotlin Android modules and the unit-tested TypeScript validators below.
        </p>
      </div>

      {/* Material 3 Tonal Step Cards */}
      <section className="grid grid-cols-1 gap-4 md:grid-cols-5">
        {PIPELINE.map((node, idx) => (
          <div
            key={node.step}
            className="flex flex-col justify-between rounded-[22px] bg-[var(--md-sys-color-surface-container)] p-5"
          >
            <div>
              <span className="font-mono text-xs font-semibold tabular-nums text-[var(--md-sys-color-primary)]">
                {node.step}
              </span>
              <h2 className="mt-2 font-display text-sm font-semibold text-[var(--md-sys-color-on-surface)]">
                {node.title}
              </h2>
              <p className="mt-1.5 text-xs leading-relaxed text-[var(--md-sys-color-on-surface-variant)]">
                {node.role}
              </p>
            </div>
            {idx < PIPELINE.length - 1 && (
              <ArrowRight className="mt-3 hidden h-4 w-4 text-[var(--md-sys-color-outline)] md:block" aria-hidden="true" />
            )}
          </div>
        ))}
      </section>

      {/* Live Sandboxes */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <section className="space-y-5 rounded-[24px] bg-[var(--md-sys-color-surface-container)] p-6">
          <div>
            <h2 className="font-display text-lg font-semibold text-[var(--md-sys-color-on-surface)]">
              Identity Match Validator
            </h2>
            <p className="mt-1 text-xs text-[var(--md-sys-color-on-surface-variant)]">
              Runs <code className="font-mono">evaluateCandidateBatch()</code> matching{' '}
              <code className="font-mono">CandidateScorer.kt</code> (45 title · 25 year · 20 type · 10 extra).
            </p>
          </div>

          <div className="grid grid-cols-2 gap-4">
            <div className="space-y-2.5">
              <span className="block text-xs font-medium text-[var(--md-sys-color-on-surface-variant)]">
                Requested Catalogue Item
              </span>
              <input
                aria-label="Target title"
                value={targetTitle}
                onChange={(e) => setTargetTitle(e.target.value)}
                className={fieldCls}
                placeholder="Title"
              />
              <div className="grid grid-cols-2 gap-2">
                <input
                  aria-label="Target year"
                  value={targetYear}
                  onChange={(e) => setTargetYear(e.target.value)}
                  className={`${fieldCls} tabular-nums`}
                  placeholder="Year"
                />
                <select
                  aria-label="Target media type"
                  value={targetType}
                  onChange={(e) => setTargetType(e.target.value as ContentType)}
                  className={fieldCls}
                >
                  <option value="SERIES">Series</option>
                  <option value="MOVIE">Movie</option>
                  <option value="ANIME">Anime</option>
                </select>
              </div>
              <input
                aria-label="Target IMDb ID"
                value={targetImdb}
                onChange={(e) => setTargetImdb(e.target.value)}
                className={`${fieldCls} font-mono`}
                placeholder="IMDb ID (optional)"
              />
            </div>

            <div className="space-y-2.5">
              <span className="block text-xs font-medium text-[var(--md-sys-color-on-surface-variant)]">
                Provider Candidate
              </span>
              <input
                aria-label="Candidate title"
                value={candTitle}
                onChange={(e) => setCandTitle(e.target.value)}
                className={fieldCls}
                placeholder="Title"
              />
              <div className="grid grid-cols-2 gap-2">
                <input
                  aria-label="Candidate year"
                  value={candYear}
                  onChange={(e) => setCandYear(e.target.value)}
                  className={`${fieldCls} tabular-nums`}
                  placeholder="Year"
                />
                <select
                  aria-label="Candidate media type"
                  value={candType}
                  onChange={(e) => setCandType(e.target.value as ContentType)}
                  className={fieldCls}
                >
                  <option value="SERIES">Series</option>
                  <option value="MOVIE">Movie</option>
                  <option value="ANIME">Anime</option>
                </select>
              </div>
              <input
                aria-label="Candidate IMDb ID"
                value={candImdb}
                onChange={(e) => setCandImdb(e.target.value)}
                className={`${fieldCls} font-mono`}
                placeholder="IMDb ID (optional)"
              />
            </div>
          </div>

          <div className="border-t border-[var(--md-sys-color-outline-variant)] pt-4">
            <div className="flex items-baseline justify-between">
              <span className="text-sm font-semibold text-[var(--md-sys-color-on-surface)]">
                {res.decision === 'AUTO_ACCEPT'
                  ? 'Auto-accept'
                  : res.decision === 'MANUAL_CONFIRMATION_REQUIRED'
                    ? 'Manual confirmation required'
                    : 'Rejected'}
              </span>
              <span className="font-mono text-lg font-semibold tabular-nums text-[var(--md-sys-color-primary)]">
                {res.score}/100
              </span>
            </div>
            <p className="mt-1 text-xs text-[var(--md-sys-color-on-surface-variant)]">{res.reason}</p>
            {(res.matchedFields.length > 0 || res.mismatches.length > 0) && (
              <p className="mt-2 text-xs text-[var(--md-sys-color-outline)]">
                {[...res.matchedFields.map((m) => `+ ${m}`), ...res.mismatches.map((m) => `− ${m}`)].join(' · ')}
              </p>
            )}
          </div>
        </section>

        <section className="space-y-5 rounded-[24px] bg-[var(--md-sys-color-surface-container)] p-6">
          <div>
            <h2 className="font-display text-lg font-semibold text-[var(--md-sys-color-on-surface)]">
              Stream Label Parser
            </h2>
            <p className="mt-1 text-xs text-[var(--md-sys-color-on-surface-variant)]">
              Runs <code className="font-mono">parseStreamLabel()</code> matching{' '}
              <code className="font-mono">StreamLogic.kt</code> (bounded 512-char linear-safe parsing).
            </p>
          </div>
          <textarea
            aria-label="Stream label text"
            rows={3}
            value={sampleLabel}
            onChange={(e) => setSampleLabel(e.target.value)}
            className="w-full rounded-[16px] border border-[var(--md-sys-color-outline-variant)] bg-[var(--md-sys-color-surface-container-lowest)] p-3.5 font-mono text-xs text-[var(--md-sys-color-on-surface)] outline-none focus:border-[var(--md-sys-color-primary)]"
          />
          <dl className="grid grid-cols-2 gap-x-6 gap-y-4 border-t border-[var(--md-sys-color-outline-variant)] pt-4 text-xs sm:grid-cols-3">
            <div>
              <dt className="text-[var(--md-sys-color-outline)]">Resolution</dt>
              <dd className="mt-0.5 font-mono tabular-nums text-[var(--md-sys-color-on-surface)]">
                {parsedStream.quality ? `${parsedStream.quality}p` : 'Unknown'}
              </dd>
            </div>
            <div>
              <dt className="text-[var(--md-sys-color-outline)]">Source Type</dt>
              <dd className="mt-0.5 font-mono text-[var(--md-sys-color-on-surface)]">
                {parsedStream.sourceType ?? 'Unknown'}
              </dd>
            </div>
            <div>
              <dt className="text-[var(--md-sys-color-outline)]">Codec</dt>
              <dd className="mt-0.5 font-mono text-[var(--md-sys-color-on-surface)]">
                {parsedStream.codec ?? 'Unknown'}
              </dd>
            </div>
            <div>
              <dt className="text-[var(--md-sys-color-outline)]">HDR</dt>
              <dd className="mt-0.5 font-mono text-[var(--md-sys-color-on-surface)]">
                {parsedStream.hdr ?? 'None / Unknown'}
              </dd>
            </div>
            <div>
              <dt className="text-[var(--md-sys-color-outline)]">Languages</dt>
              <dd className="mt-0.5 font-mono text-[var(--md-sys-color-on-surface)]">
                {parsedStream.audioLanguages.length ? parsedStream.audioLanguages.join(', ') : 'Unknown'}
              </dd>
            </div>
            <div>
              <dt className="text-[var(--md-sys-color-outline)]">Size</dt>
              <dd className="mt-0.5 font-mono tabular-nums text-[var(--md-sys-color-on-surface)]">
                {parsedStream.fileSizeBytes
                  ? `${(parsedStream.fileSizeBytes / 1024 ** 3).toFixed(2)} GB`
                  : 'Unknown'}
              </dd>
            </div>
          </dl>
        </section>
      </div>
    </div>
  );
}
