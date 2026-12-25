export interface ParsedStreamMeta {
  quality: number | null;
  codec: string | null;
  hdr: string | null;
  sourceType: string | null;
  fileSizeBytes: number | null;
  audioLanguages: string[];
}

const RES_RE = /\b(2160|1440|1080|720|576|480|360)[pi]?\b|\b(4k|uhd)\b/i;
const CODEC_RE = /\b(av1|hevc|x265|h\.?265|avc|x264|h\.?264)\b/i;
const HDR_RE = /\b(dolby\s*vision|dovi|dv|hdr10\+|hdr10|hdr)\b/i;
const SRC_RE = /\b(remux|blu-?ray|bdrip|web-?dl|webrip|hdtv|dvdrip|cam|ts|hdcam|telesync)\b/i;
const SIZE_RE = /\b(\d+(?:\.\d{1,2})?)\s*(gb|mb)\b/i;
const LANG_RE = /\b(english|eng|hindi|hin|bengali|ben|spanish|spa|french|fre|fra|german|ger|deu|japanese|jpn|korean|kor|italian|ita|portuguese|por|dual\s*audio|multi)\b/gi;

const LANG_MAP: Record<string, string> = {
  english: 'en',
  eng: 'en',
  hindi: 'hi',
  hin: 'hi',
  bengali: 'bn',
  ben: 'bn',
  spanish: 'es',
  spa: 'es',
  french: 'fr',
  fre: 'fr',
  fra: 'fr',
  german: 'de',
  ger: 'de',
  deu: 'de',
  japanese: 'ja',
  jpn: 'ja',
  korean: 'ko',
  kor: 'ko',
  italian: 'it',
  ita: 'it',
  portuguese: 'pt',
  por: 'pt',
  'dual audio': 'dual',
  multi: 'multi',
};

export function parseStreamLabel(raw: string): ParsedStreamMeta {
  const text = raw.slice(0, 512);
  const resM = RES_RE.exec(text);
  const quality = resM ? (resM[1] ? Number.parseInt(resM[1], 10) : 2160) : null;

  const codecM = CODEC_RE.exec(text)?.[0].toLowerCase();
  const codec =
    codecM === 'av1'
      ? 'AV1'
      : codecM === 'hevc' || codecM === 'x265' || codecM === 'h265' || codecM === 'h.265'
        ? 'HEVC'
        : codecM === 'avc' || codecM === 'x264' || codecM === 'h264' || codecM === 'h.264'
          ? 'AVC'
          : null;

  const hdrM = HDR_RE.exec(text)?.[0].toLowerCase();
  const hdr = !hdrM
    ? null
    : hdrM.includes('dolby') || hdrM === 'dovi' || hdrM === 'dv'
      ? 'DV'
      : hdrM === 'hdr10+'
        ? 'HDR10+'
        : hdrM === 'hdr10'
          ? 'HDR10'
          : 'HDR';

  const srcM = SRC_RE.exec(text)?.[0].toLowerCase();
  const sourceType = !srcM
    ? null
    : srcM === 'remux'
      ? 'REMUX'
      : srcM.startsWith('blu') || srcM === 'bdrip'
        ? 'BluRay'
        : srcM.startsWith('web-d') || srcM === 'webdl'
          ? 'WEB-DL'
          : srcM === 'webrip'
            ? 'WEBRip'
            : srcM === 'hdtv'
              ? 'HDTV'
              : srcM === 'dvdrip'
                ? 'DVD'
                : 'CAM';

  const sizeM = SIZE_RE.exec(text);
  const fileSizeBytes = sizeM
    ? Math.floor(Number.parseFloat(sizeM[1]) * (sizeM[2].toLowerCase() === 'gb' ? 1024 ** 3 : 1024 ** 2))
    : null;

  const langs = new Set<string>();
  const matches = text.matchAll(LANG_RE);
  for (const m of matches) {
    const key = m[0].toLowerCase().replace(/\s+/g, ' ');
    langs.add(LANG_MAP[key] ?? key);
  }

  return { quality, codec, hdr, sourceType, fileSizeBytes, audioLanguages: [...langs] };
}
