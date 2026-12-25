import type { ContentType } from './safeUrl';

export interface ContentIdentity {
  type: ContentType;
  canonicalTitle: string;
  originalTitle?: string;
  alternateTitles?: string[];
  year?: number | null;
  imdbId?: string | null;
  tmdbId?: string | null;
  season?: number | null;
  episode?: number | null;
  episodeTitle?: string | null;
}

export interface ProviderCandidate {
  id: string;
  providerId: string;
  title: string;
  originalTitle?: string;
  year?: number | null;
  contentType?: ContentType | null;
  imdbId?: string | null;
  tmdbId?: string | null;
  season?: number | null;
  episode?: number | null;
  episodeTitle?: string | null;
}

export type MatchDecision = 'AUTO_ACCEPT' | 'MANUAL_CONFIRMATION_REQUIRED' | 'REJECT';

export interface MatchResult {
  candidate: ProviderCandidate;
  score: number;
  decision: MatchDecision;
  matchedFields: string[];
  mismatches: string[];
  reason: string;
}

export const AUTO_ACCEPT_MIN_SCORE = 92;
export const MANUAL_REVIEW_MIN_SCORE = 60;
export const MIN_LEAD_MARGIN = 15;

export function normalizeTitle(value: string): string {
  return value
    .toLowerCase()
    .replace(/[^a-z0-9\s]/g, ' ')
    .replace(/\b(the|a|an)\b/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

function levenshtein(a: string, b: string): number {
  const prev = Array.from({ length: b.length + 1 }, (_, i) => i);
  const curr = new Array<number>(b.length + 1).fill(0);
  for (let i = 1; i <= a.length; i++) {
    curr[0] = i;
    for (let j = 1; j <= b.length; j++) {
      const cost = a[i - 1] === b[j - 1] ? 0 : 1;
      curr[j] = Math.min(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost);
    }
    for (let j = 0; j <= b.length; j++) prev[j] = curr[j];
  }
  return prev[b.length];
}

export function titleSimilarity(a: string, b: string): number {
  const na = normalizeTitle(a);
  const nb = normalizeTitle(b);
  if (!na || !nb) return 0;
  if (na === nb) return 1;
  const tokensA = new Set(na.split(' '));
  const tokensB = new Set(nb.split(' '));
  let overlap = 0;
  tokensA.forEach((t) => {
    if (tokensB.has(t)) overlap++;
  });
  const union = new Set([...tokensA, ...tokensB]).size;
  const jaccard = overlap / union;
  const edit = 1 - levenshtein(na, nb) / Math.max(na.length, nb.length);
  return Math.max(jaccard, edit);
}

function validateEpisode(
  identity: ContentIdentity,
  candidate: ProviderCandidate,
  matched: string[],
  mismatches: string[],
): boolean {
  if (identity.season != null && candidate.season != null && identity.season !== candidate.season) {
    mismatches.push(`Season mismatch (S${identity.season} vs S${candidate.season})`);
    return false;
  }
  if (identity.episode != null && candidate.episode != null && identity.episode !== candidate.episode) {
    mismatches.push(`Episode mismatch (E${identity.episode} vs E${candidate.episode})`);
    return false;
  }
  if (
    identity.season != null &&
    candidate.season === identity.season &&
    identity.episode != null &&
    candidate.episode === identity.episode
  ) {
    matched.push(`Exact episode S${identity.season}E${identity.episode}`);
  }
  return true;
}

export function scoreCandidate(identity: ContentIdentity, candidate: ProviderCandidate): MatchResult {
  const matched: string[] = [];
  const mismatches: string[] = [];

  const typeMatches =
    candidate.contentType == null || identity.type === 'OTHER' || candidate.contentType === identity.type;

  if (!typeMatches) {
    return {
      candidate,
      score: 0,
      decision: 'REJECT',
      matchedFields: [],
      mismatches: [`Media type mismatch (${identity.type} vs ${candidate.contentType})`],
      reason: 'Rejected: media type mismatch',
    };
  }

  const exactImdb =
    Boolean(identity.imdbId?.trim()) &&
    Boolean(candidate.imdbId?.trim()) &&
    identity.imdbId!.trim().toLowerCase() === candidate.imdbId!.trim().toLowerCase();
  const exactTmdb =
    Boolean(identity.tmdbId?.trim()) &&
    Boolean(candidate.tmdbId?.trim()) &&
    identity.tmdbId!.trim() === candidate.tmdbId!.trim();

  if ((exactImdb || exactTmdb) && candidate.contentType === identity.type) {
    const idLabel = exactImdb ? 'Exact IMDb ID' : 'Exact TMDB ID';
    const epOk = validateEpisode(identity, candidate, matched, mismatches);
    return epOk
      ? {
          candidate,
          score: 100,
          decision: 'AUTO_ACCEPT',
          matchedFields: [idLabel, 'Exact media type', ...matched],
          mismatches,
          reason: 'Auto-accepted on verified external ID and media type',
        }
      : {
          candidate,
          score: 0,
          decision: 'REJECT',
          matchedFields: [idLabel],
          mismatches,
          reason: 'Rejected: TV season/episode mismatch',
        };
  }

  if (identity.year != null && candidate.year != null && Math.abs(identity.year - candidate.year) > 1) {
    return {
      candidate,
      score: 0,
      decision: 'REJECT',
      matchedFields: [],
      mismatches: [`Year mismatch (${identity.year} vs ${candidate.year})`],
      reason: 'Rejected: year differs by more than 1 year',
    };
  }

  if (!validateEpisode(identity, candidate, matched, mismatches)) {
    return {
      candidate,
      score: 0,
      decision: 'REJECT',
      matchedFields: [],
      mismatches,
      reason: 'Rejected: TV season/episode mismatch',
    };
  }

  let score = 0;
  const refTitles = [identity.canonicalTitle, identity.originalTitle, ...(identity.alternateTitles ?? [])].filter(
    (v): v is string => Boolean(v?.trim()),
  );
  const candTitles = [candidate.title, candidate.originalTitle].filter((v): v is string => Boolean(v?.trim()));

  let bestSim = 0;
  for (const r of refTitles) {
    for (const c of candTitles) {
      bestSim = Math.max(bestSim, titleSimilarity(r, c));
    }
  }
  score += Math.floor(bestSim * 45);
  if (bestSim >= 0.92) matched.push('Title match');
  else if (bestSim < 0.65) mismatches.push('Weak title similarity');

  let missingCritical = false;
  if (identity.year != null && candidate.year != null && identity.year === candidate.year) {
    score += 25;
    matched.push(`Exact year (${identity.year})`);
  } else if (identity.year != null && candidate.year != null && Math.abs(identity.year - candidate.year) === 1) {
    score += 18;
    matched.push(`Adjacent release year (${candidate.year})`);
  } else {
    missingCritical = true;
    mismatches.push('Year unavailable');
  }

  if (candidate.contentType != null && candidate.contentType === identity.type) {
    score += 20;
    matched.push(`Media type (${identity.type})`);
  } else {
    missingCritical = true;
    mismatches.push('Media type unavailable');
  }

  if (
    identity.episodeTitle &&
    candidate.episodeTitle &&
    titleSimilarity(identity.episodeTitle, candidate.episodeTitle) >= 0.85
  ) {
    score += 10;
    matched.push('Episode title match');
  }

  const finalScore = Math.max(0, Math.min(100, score));
  let decision: MatchDecision;
  let reason: string;
  if (finalScore < MANUAL_REVIEW_MIN_SCORE) {
    decision = 'REJECT';
    reason = `Score ${finalScore}/100 below safety threshold (${MANUAL_REVIEW_MIN_SCORE})`;
  } else if (finalScore >= AUTO_ACCEPT_MIN_SCORE && !missingCritical) {
    decision = 'AUTO_ACCEPT';
    reason = `High-confidence match (${finalScore}/100) with critical fields verified`;
  } else {
    decision = 'MANUAL_CONFIRMATION_REQUIRED';
    reason = missingCritical
      ? `Missing critical metadata — downgraded to manual confirmation (${finalScore}/100)`
      : `Ambiguous match (${finalScore}/100) — user confirmation required`;
  }

  return { candidate, score: finalScore, decision, matchedFields: matched, mismatches, reason };
}

export function evaluateCandidateBatch(identity: ContentIdentity, candidates: ProviderCandidate[]): MatchResult[] {
  const ranked = candidates.map((c) => scoreCandidate(identity, c)).sort((a, b) => b.score - a.score);
  if (ranked.length >= 2 && ranked[0].decision === 'AUTO_ACCEPT') {
    const runnerUp = ranked[1];
    if (runnerUp.decision !== 'REJECT' && ranked[0].score - runnerUp.score < MIN_LEAD_MARGIN) {
      ranked[0] = {
        ...ranked[0],
        decision: 'MANUAL_CONFIRMATION_REQUIRED',
        reason: `Close runner-up within ${MIN_LEAD_MARGIN} points — manual confirmation required`,
      };
    }
  }
  return ranked;
}
