import React, { useEffect, useMemo, useState } from 'react';
import { Check, Copy, FileCode2, FolderTree, Search } from 'lucide-react';

interface FileEntry {
  path: string;
  module: string;
  size: number;
  lines: number;
}

export function ProjectFilesView() {
  const [files, setFiles] = useState<FileEntry[]>([]);
  const [totalLines, setTotalLines] = useState(0);
  const [selectedModule, setSelectedModule] = useState('All');
  const [query, setQuery] = useState('');
  const [activePath, setActivePath] = useState<string>('');
  const [content, setContent] = useState<string>('');
  const [loadingList, setLoadingList] = useState(true);
  const [loadingFile, setLoadingFile] = useState(false);
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    let cancelled = false;
    fetch('/api/project/files')
      .then((r) => r.json())
      .then((data: { files: FileEntry[]; totalLines: number }) => {
        if (cancelled) return;
        setFiles(data.files ?? []);
        setTotalLines(data.totalLines ?? 0);
        const preferred =
          data.files?.find((f) => f.path.endsWith('CandidateScorer.kt'))?.path ??
          data.files?.[0]?.path ??
          '';
        if (preferred) setActivePath(preferred);
      })
      .finally(() => {
        if (!cancelled) setLoadingList(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (!activePath) return;
    let cancelled = false;
    setLoadingFile(true);
    fetch(`/api/project/file?path=${encodeURIComponent(activePath)}`)
      .then((r) => r.json())
      .then((data: { content?: string; error?: string }) => {
        if (!cancelled) setContent(data.content ?? data.error ?? '');
      })
      .finally(() => {
        if (!cancelled) setLoadingFile(false);
      });
    return () => {
      cancelled = true;
    };
  }, [activePath]);

  const modules = useMemo(() => {
    const unique = Array.from(new Set(files.map((f) => f.module))).sort();
    return ['All', ...unique];
  }, [files]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return files.filter((f) => {
      if (selectedModule !== 'All' && f.module !== selectedModule) return false;
      if (q && !f.path.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [files, selectedModule, query]);

  const handleCopy = async () => {
    if (!content) return;
    await navigator.clipboard.writeText(content);
    setCopied(true);
    setTimeout(() => setCopied(false), 1600);
  };

  return (
    <div className="mx-auto max-w-7xl px-6 py-8">
      <div className="mb-6 flex flex-wrap items-end justify-between gap-4 border-b border-[var(--md-sys-color-outline-variant)] pb-5">
        <div>
          <h1 className="font-display text-2xl font-bold tracking-tight text-[var(--md-sys-color-on-surface)]">
            Repository Source Files
          </h1>
          <p className="mt-1 text-sm text-[var(--md-sys-color-on-surface-variant)] tabular-nums">
            {files.length} files · {totalLines.toLocaleString()} lines · Nuvio-Android and GitHub CI workflow
          </p>
        </div>
        <div className="relative w-full sm:w-80">
          <Search className="pointer-events-none absolute left-4 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--md-sys-color-outline)]" />
          <input
            type="search"
            aria-label="Filter project files"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Filter by file path…"
            className="h-11 w-full rounded-full border border-[var(--md-sys-color-outline-variant)] bg-[var(--md-sys-color-surface-container-low)] pl-11 pr-4 text-sm text-[var(--md-sys-color-on-surface)] outline-none focus:border-[var(--md-sys-color-primary)]"
          />
        </div>
      </div>

      {/* Material 3 Filter Chips */}
      <div className="mb-5 flex flex-wrap gap-2">
        {modules.map((mod) => {
          const active = selectedModule === mod;
          return (
            <button
              key={mod}
              type="button"
              onClick={() => setSelectedModule(mod)}
              className={`min-h-[34px] rounded-full border px-3.5 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                active
                  ? 'border-transparent bg-[var(--md-sys-color-primary-container)] text-[var(--md-sys-color-on-primary-container)]'
                  : 'border-[var(--md-sys-color-outline-variant)] bg-transparent text-[var(--md-sys-color-on-surface-variant)] hover:bg-[var(--md-sys-color-surface-container)]'
              }`}
            >
              {mod}
            </button>
          );
        })}
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-[320px_1fr]">
        {/* Material 3 Tonal File List */}
        <div className="max-h-[620px] overflow-y-auto rounded-[24px] bg-[var(--md-sys-color-surface-container-low)] border border-[var(--md-sys-color-outline-variant)]">
          {loadingList ? (
            <p className="p-5 text-sm text-[var(--md-sys-color-on-surface-variant)]">Loading project tree…</p>
          ) : filtered.length === 0 ? (
            <p className="p-5 text-sm text-[var(--md-sys-color-on-surface-variant)]">No files match the current filter.</p>
          ) : (
            <ul className="divide-y divide-[var(--md-sys-color-outline-variant)]/50 p-2">
              {filtered.map((f) => {
                const selected = f.path === activePath;
                const fileName = f.path.split('/').pop() ?? f.path;
                return (
                  <li key={f.path}>
                    <button
                      type="button"
                      onClick={() => setActivePath(f.path)}
                      className={`flex w-full items-start justify-between gap-2 rounded-[16px] px-3.5 py-2.5 text-left transition-colors ${
                        selected
                          ? 'bg-[var(--md-sys-color-secondary-container)] text-[var(--md-sys-color-on-secondary-container)]'
                          : 'text-[var(--md-sys-color-on-surface-variant)] hover:bg-[var(--md-sys-color-surface-container)] hover:text-[var(--md-sys-color-on-surface)]'
                      }`}
                    >
                      <div className="min-w-0">
                        <div className="flex items-center gap-2 truncate text-xs font-medium">
                          <FileCode2 className="h-3.5 w-3.5 shrink-0 text-[var(--md-sys-color-primary)]" />
                          <span className="truncate">{fileName}</span>
                        </div>
                        <div className="mt-0.5 truncate pl-5 text-[11px] opacity-75">{f.path}</div>
                      </div>
                      <span className="shrink-0 font-mono text-[11px] tabular-nums opacity-70">
                        {f.lines}
                      </span>
                    </button>
                  </li>
                );
              })}
            </ul>
          )}
        </div>

        {/* Material 3 Code Viewer Surface */}
        <div className="flex min-h-[420px] flex-col overflow-hidden rounded-[24px] border border-[var(--md-sys-color-outline-variant)] bg-[var(--md-sys-color-surface-container-lowest)]">
          <div className="flex items-center justify-between border-b border-[var(--md-sys-color-outline-variant)] bg-[var(--md-sys-color-surface-container)] px-5 py-3">
            <div className="flex min-w-0 items-center gap-2 text-xs text-[var(--md-sys-color-on-surface)]">
              <FolderTree className="h-4 w-4 shrink-0 text-[var(--md-sys-color-primary)]" />
              <span className="truncate font-mono">{activePath || 'Select a file'}</span>
            </div>
            <button
              type="button"
              onClick={handleCopy}
              className="ml-3 flex min-h-[34px] items-center gap-1.5 rounded-full bg-[var(--md-sys-color-secondary-container)] px-3.5 text-xs font-medium text-[var(--md-sys-color-on-secondary-container)] transition-opacity hover:opacity-90 whitespace-nowrap shrink-0"
            >
              {copied ? <Check className="h-3.5 w-3.5" /> : <Copy className="h-3.5 w-3.5" />}
              {copied ? 'Copied' : 'Copy'}
            </button>
          </div>
          <pre className="max-h-[568px] flex-1 overflow-auto p-5 font-mono text-xs leading-relaxed text-[var(--md-sys-color-on-surface)]">
            {loadingFile ? 'Loading file contents…' : content}
          </pre>
        </div>
      </div>
    </div>
  );
}
