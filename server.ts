import express from 'express';
import fs from 'fs';
import path from 'path';
import JSZip from 'jszip';
import { createServer as createViteServer } from 'vite';
import {
  isForbiddenStremioEndpoint,
  validateRemoteUrl,
} from './src/utils/safeUrl.ts';

const PORT = Number(process.env.PORT ?? 3000);
const ROOT_DIR = process.cwd();
const ALLOWED_ROOTS = ['Nuvio-Android', '.github'];
const MAX_FETCH_BYTES = 4 * 1024 * 1024;
const MAX_REDIRECTS = 5;

interface ProjectFileEntry {
  path: string;
  module: string;
  size: number;
  lines: number;
}

function classifyModule(relPath: string): string {
  if (relPath.startsWith('.github/')) return 'GitHub CI';
  const parts = relPath.split('/');
  if (parts.length <= 2) return 'Root & Gradle';
  if (parts[1] === 'gradle') return 'Root & Gradle';
  if (parts[1] === 'docs' || parts[1] === 'LICENSES') return 'Docs & Licenses';
  if (parts[1] === 'core' || parts[1] === 'data' || parts[1] === 'catalog' || parts[1] === 'cloudstream') {
    return `${parts[1]}/${parts[2] ?? ''}`;
  }
  return parts[1];
}

function walkProjectFiles(baseDir: string, prefix: string, out: ProjectFileEntry[]): void {
  if (!fs.existsSync(baseDir)) return;
  const entries = fs.readdirSync(baseDir, { withFileTypes: true });
  for (const entry of entries) {
    if (entry.name === 'node_modules' || entry.name === 'build' || entry.name === '.gradle') continue;
    const full = path.join(baseDir, entry.name);
    const rel = path.posix.join(prefix, entry.name);
    if (entry.isDirectory()) {
      walkProjectFiles(full, rel, out);
    } else if (entry.isFile()) {
      const stat = fs.statSync(full);
      let lines = 0;
      if (stat.size <= 512 * 1024) {
        const text = fs.readFileSync(full, 'utf8');
        lines = text.split('\n').length;
      }
      out.push({ path: rel, module: classifyModule(rel), size: stat.size, lines });
    }
  }
}

function resolveSafeProjectPath(rawPath: string): string | null {
  const cleaned = rawPath.replace(/\\/g, '/').replace(/^\/+/, '');
  if (!ALLOWED_ROOTS.some((r) => cleaned === r || cleaned.startsWith(`${r}/`))) {
    return null;
  }
  const abs = path.resolve(ROOT_DIR, cleaned);
  const allowed = ALLOWED_ROOTS.some((r) => {
    const rootAbs = path.resolve(ROOT_DIR, r);
    return abs === rootAbs || abs.startsWith(rootAbs + path.sep);
  });
  if (!allowed || !fs.existsSync(abs) || !fs.statSync(abs).isFile()) {
    return null;
  }
  return abs;
}

async function safeRemoteFetch(initialUrl: string, checkForbiddenStremio = false): Promise<string> {
  let current = initialUrl;
  let redirects = 0;

  while (true) {
    const check = validateRemoteUrl(current, { allowHttp: true, allowPrivateNetwork: false });
    if (!check.isValid || !check.normalizedUrl) {
      throw new Error(check.reason ?? 'Invalid remote URL');
    }
    const parsed = new URL(check.normalizedUrl);
    if (checkForbiddenStremio && isForbiddenStremioEndpoint(parsed.pathname)) {
      throw new Error('Forbidden Stremio endpoint: Nuvio never calls /stream or /subtitles');
    }

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 10_000);
    let resp: Response;
    try {
      resp = await fetch(check.normalizedUrl, {
        method: 'GET',
        redirect: 'manual',
        signal: controller.signal,
        headers: { 'User-Agent': 'Nuvio-Android-Studio/0.1' },
      });
    } finally {
      clearTimeout(timer);
    }

    if (resp.status >= 300 && resp.status < 400) {
      if (redirects >= MAX_REDIRECTS) {
        throw new Error(`Redirect limit exceeded (${MAX_REDIRECTS})`);
      }
      const loc = resp.headers.get('location');
      if (!loc) throw new Error('Redirect missing Location header');
      const nextUrl = new URL(loc, check.normalizedUrl);
      if (parsed.protocol === 'https:' && nextUrl.protocol === 'http:') {
        throw new Error('HTTPS-to-HTTP redirect downgrade blocked');
      }
      current = nextUrl.toString();
      redirects++;
      continue;
    }

    if (!resp.ok) {
      throw new Error(`Remote server returned HTTP ${resp.status}`);
    }

    const lenHeader = Number(resp.headers.get('content-length') ?? '0');
    if (lenHeader > MAX_FETCH_BYTES) {
      throw new Error('Remote response exceeds 4 MB safety limit');
    }
    const text = await resp.text();
    if (Buffer.byteLength(text, 'utf8') > MAX_FETCH_BYTES) {
      throw new Error('Remote response exceeds 4 MB safety limit');
    }
    return text;
  }
}

async function startServer(): Promise<void> {
  const app = express();
  app.use(express.json({ limit: '1mb' }));

  app.get('/api/project/files', (_req, res) => {
    const files: ProjectFileEntry[] = [];
    for (const root of ALLOWED_ROOTS) {
      walkProjectFiles(path.join(ROOT_DIR, root), root, files);
    }
    files.sort((a, b) => a.path.localeCompare(b.path));
    res.json({
      files,
      totalFiles: files.length,
      totalLines: files.reduce((sum, f) => sum + f.lines, 0),
    });
  });

  app.get('/api/project/file', (req, res) => {
    const rawPath = typeof req.query.path === 'string' ? req.query.path : '';
    const abs = resolveSafeProjectPath(rawPath);
    if (!abs) {
      res.status(404).json({ error: 'File not found or outside allowed project directories' });
      return;
    }
    const content = fs.readFileSync(abs, 'utf8');
    res.json({ path: rawPath, content, lines: content.split('\n').length });
  });

  app.get('/api/project/download', async (_req, res) => {
    try {
      const zip = new JSZip();
      const files: ProjectFileEntry[] = [];
      for (const root of ALLOWED_ROOTS) {
        walkProjectFiles(path.join(ROOT_DIR, root), root, files);
      }
      for (const entry of files) {
        const abs = resolveSafeProjectPath(entry.path);
        if (abs) {
          zip.file(entry.path, fs.readFileSync(abs));
        }
      }
      const buffer = await zip.generateAsync({ type: 'nodebuffer', compression: 'DEFLATE' });
      res.setHeader('Content-Type', 'application/zip');
      res.setHeader('Content-Disposition', 'attachment; filename="Nuvio-Android-repo.zip"');
      res.send(buffer);
    } catch (err) {
      res.status(500).json({ error: err instanceof Error ? err.message : 'ZIP generation failed' });
    }
  });

  app.get('/api/stremio/fetch', async (req, res) => {
    const target = typeof req.query.url === 'string' ? req.query.url : '';
    try {
      const raw = await safeRemoteFetch(target, true);
      const data = JSON.parse(raw);
      res.json({ ok: true, data });
    } catch (err) {
      res.status(502).json({
        ok: false,
        error: err instanceof Error ? err.message : 'Failed to fetch Stremio resource',
      });
    }
  });

  app.get('/api/cloudstream/repo', async (req, res) => {
    const repoUrl = typeof req.query.url === 'string' ? req.query.url : '';
    try {
      const manifestRaw = await safeRemoteFetch(repoUrl, false);
      const manifest = JSON.parse(manifestRaw) as {
        name?: string;
        description?: string;
        manifestVersion?: number;
        pluginLists?: string[];
      };
      const pluginLists = Array.isArray(manifest.pluginLists) ? manifest.pluginLists : [];
      const extensions: unknown[] = [];
      const errors: string[] = [];

      for (const listUrl of pluginLists.slice(0, 6)) {
        try {
          const listRaw = await safeRemoteFetch(listUrl, false);
          const parsedList = JSON.parse(listRaw);
          if (Array.isArray(parsedList)) {
            extensions.push(...parsedList);
          }
        } catch (err) {
          errors.push(err instanceof Error ? err.message : 'Plugin list failed');
        }
      }

      res.json({ ok: true, manifest, extensions, errors });
    } catch (err) {
      res.status(502).json({
        ok: false,
        error: err instanceof Error ? err.message : 'Failed to fetch CloudStream repository',
      });
    }
  });

  if (process.env.NODE_ENV === 'production') {
    const distDir = path.join(ROOT_DIR, 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  } else {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`Nuvio Android Studio running at http://localhost:${PORT}`);
  });
}

startServer().catch((err) => {
  console.error('Failed to start server:', err);
  process.exit(1);
});
