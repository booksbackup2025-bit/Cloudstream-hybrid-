export type ContentType = 'MOVIE' | 'SERIES' | 'ANIME' | 'OTHER';

export interface UrlValidationResult {
  isValid: boolean;
  normalizedUrl?: string;
  reason?: string;
}

const BLOCKED_SCHEMES = new Set(['javascript:', 'data:', 'file:', 'content:', 'intent:', 'ftp:']);

export function validateRemoteUrl(
  raw: string | null | undefined,
  options?: { allowHttp?: boolean; allowPrivateNetwork?: boolean },
): UrlValidationResult {
  const allowHttp = options?.allowHttp ?? true;
  const allowPrivateNetwork = options?.allowPrivateNetwork ?? false;

  if (!raw || !raw.trim()) {
    return { isValid: false, reason: 'URL is empty' };
  }
  let parsed: URL;
  try {
    parsed = new URL(raw.trim());
  } catch {
    return { isValid: false, reason: 'Malformed URL syntax' };
  }

  const scheme = parsed.protocol.toLowerCase();
  if (BLOCKED_SCHEMES.has(scheme)) {
    return { isValid: false, reason: `Blocked URL scheme: ${scheme.replace(':', '')}` };
  }
  if (scheme !== 'https:' && !(allowHttp && scheme === 'http:')) {
    return { isValid: false, reason: `Unsupported URL scheme: ${scheme.replace(':', '')}` };
  }

  const host = parsed.hostname.toLowerCase();
  if (!host) {
    return { isValid: false, reason: 'Missing host' };
  }
  if (!allowPrivateNetwork && isPrivateOrReservedHost(host)) {
    return { isValid: false, reason: 'Private or loopback host blocked' };
  }

  return { isValid: true, normalizedUrl: parsed.toString() };
}

export function isPrivateOrReservedHost(hostRaw: string): boolean {
  const host = hostRaw.toLowerCase().replace(/^\[|\]$/g, '');
  if (host === 'localhost' || host.endsWith('.local') || host === '::1' || host === '0.0.0.0') {
    return true;
  }
  const ipv4 = /^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/.exec(host);
  if (ipv4) {
    const octets = ipv4.slice(1).map((n) => Number.parseInt(n, 10));
    if (octets.some((o) => Number.isNaN(o) || o > 255)) return true;
    const [a, b] = octets;
    return (
      a === 10 ||
      a === 127 ||
      a === 0 ||
      (a === 169 && b === 254) ||
      (a === 172 && b >= 16 && b <= 31) ||
      (a === 192 && b === 168) ||
      (a === 100 && b >= 64 && b <= 127)
    );
  }
  return host.startsWith('fc') || host.startsWith('fd') || host.startsWith('fe80:');
}

export function normalizeStremioManifestUrl(
  raw: string | null | undefined,
  allowPrivateNetwork = false,
): UrlValidationResult {
  if (!raw || !raw.trim()) {
    return { isValid: false, reason: 'Manifest URL is empty' };
  }
  const upgraded = raw.trim().replace(/^stremio:\/\//i, 'https://');
  const validated = validateRemoteUrl(upgraded, { allowHttp: true, allowPrivateNetwork });
  if (!validated.isValid || !validated.normalizedUrl) return validated;

  const parsed = new URL(validated.normalizedUrl);
  if (!parsed.pathname.endsWith('/manifest.json')) {
    parsed.pathname = `${parsed.pathname.replace(/\/+$/, '')}/manifest.json`;
  }
  return { isValid: true, normalizedUrl: parsed.toString() };
}

export function isForbiddenStremioEndpoint(pathname: string): boolean {
  const clean = pathname.toLowerCase();
  return clean.includes('/stream/') || clean.includes('/subtitles/');
}

export function redactUrlForLogs(raw: string | null | undefined): string {
  if (!raw || !raw.trim()) return '';
  try {
    const parsed = new URL(raw.trim());
    const tokenRe = /^[A-Za-z0-9_-]{20,}$/;
    const segments = parsed.pathname
      .split('/')
      .filter(Boolean)
      .map((s) => (tokenRe.test(s) ? '<redacted>' : s))
      .join('/');
    const query = parsed.search ? '?<redacted>' : '';
    return `${parsed.protocol}//${parsed.host}/${segments}${query}`;
  } catch {
    return '<invalid-url>';
  }
}

export function normalizeSha256Hash(raw: string | null | undefined): string | null {
  if (!raw || !raw.trim()) return null;
  const cleaned = raw.trim().replace(/^sha256[-:]/i, '').toLowerCase();
  return /^[0-9a-f]{64}$/.test(cleaned) ? cleaned : null;
}
