import test from 'node:test';
import assert from 'node:assert/strict';
import {
  isForbiddenStremioEndpoint,
  normalizeSha256Hash,
  normalizeStremioManifestUrl,
  redactUrlForLogs,
  validateRemoteUrl,
} from './safeUrl';
import { evaluateCandidateBatch, scoreCandidate } from './identityMatcher';
import { parseStreamLabel } from './streamLogic';

test('normalizes stremio:// manifest URL and preserves query tokens', () => {
  const res = normalizeStremioManifestUrl('stremio://v3-cinemeta.strem.io/');
  assert.equal(res.isValid, true);
  assert.equal(res.normalizedUrl, 'https://v3-cinemeta.strem.io/manifest.json');

  const withToken = normalizeStremioManifestUrl('https://addon.example.org/base?key=abc');
  assert.equal(withToken.isValid, true);
  assert.equal(withToken.normalizedUrl, 'https://addon.example.org/base/manifest.json?key=abc');
});

test('blocks unsafe schemes, private hosts, and forbidden stream endpoints', () => {
  assert.equal(validateRemoteUrl('javascript:alert(1)').isValid, false);
  assert.equal(validateRemoteUrl('file:///etc/passwd').isValid, false);
  assert.equal(validateRemoteUrl('http://127.0.0.1:7000/manifest.json').isValid, false);
  assert.equal(validateRemoteUrl('http://192.168.0.10/manifest.json').isValid, false);
  assert.equal(isForbiddenStremioEndpoint('/stream/movie/tt0111161.json'), true);
  assert.equal(isForbiddenStremioEndpoint('/catalog/movie/top.json'), false);
});

test('redacts tokens and normalizes sha256 plugin hashes', () => {
  assert.equal(
    redactUrlForLogs('https://addon.example.org/abcdef1234567890abcdef12/manifest.json?token=secret'),
    'https://addon.example.org/<redacted>/manifest.json?<redacted>',
  );
  const digest = 'a'.repeat(64);
  assert.equal(normalizeSha256Hash(`sha256-${digest}`), digest);
  assert.equal(normalizeSha256Hash('bad-hash'), null);
});

test('identity matcher rejects wrong year/type and auto-accepts exact IMDb match', () => {
  const office2005 = {
    type: 'SERIES' as const,
    canonicalTitle: 'The Office',
    year: 2005,
    imdbId: 'tt0386676',
    season: 2,
    episode: 1,
  };
  assert.equal(
    scoreCandidate(office2005, {
      id: '1',
      providerId: 'p1',
      title: 'The Office',
      year: 2001,
      contentType: 'SERIES',
    }).decision,
    'REJECT',
  );
  assert.equal(
    scoreCandidate(office2005, {
      id: '2',
      providerId: 'p1',
      title: 'Office',
      year: 2016,
      contentType: 'MOVIE',
    }).decision,
    'REJECT',
  );
  assert.equal(
    scoreCandidate(office2005, {
      id: '3',
      providerId: 'p1',
      title: 'The Office',
      year: 2005,
      contentType: 'SERIES',
      imdbId: 'tt0386676',
      season: 2,
      episode: 1,
    }).decision,
    'AUTO_ACCEPT',
  );

  const tied = evaluateCandidateBatch(
    { type: 'MOVIE', canonicalTitle: 'Dune', year: 2021 },
    [
      { id: 'a', providerId: 'p1', title: 'Dune', year: 2021, contentType: 'MOVIE' },
      { id: 'b', providerId: 'p1', title: 'Dune Part One', year: 2021, contentType: 'MOVIE' },
    ],
  );
  assert.equal(tied[0].decision, 'MANUAL_CONFIRMATION_REQUIRED');
});

test('parses stream metadata labels accurately', () => {
  const meta = parseStreamLabel('2160p WEB-DL HEVC Dolby Vision English Hindi 14.5 GB');
  assert.equal(meta.quality, 2160);
  assert.equal(meta.sourceType, 'WEB-DL');
  assert.equal(meta.codec, 'HEVC');
  assert.equal(meta.hdr, 'DV');
  assert.deepEqual(meta.audioLanguages.sort(), ['en', 'hi']);
  assert.ok(meta.fileSizeBytes && meta.fileSizeBytes > 14_000_000_000);
});
