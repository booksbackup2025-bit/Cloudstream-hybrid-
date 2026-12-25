import React, { useEffect, useState } from 'react';
import { Check, Copy, Download } from 'lucide-react';

const GIT_COMMANDS = `git init
git checkout -b main
git add .
git commit -m "chore: initial Nuvio-Android scaffold and GitHub Actions CI"
git remote add origin https://github.com/Rashedul0103/Nuvio-Android.git
git push -u origin main`;

const CHECKLIST = [
  {
    status: 'Ready',
    label: 'Modular Gradle project graph (13 modules in Nuvio-Android/)',
    detail: 'app, core:model, core:common, data:network, data:local, catalog:stremio, identity, cloudstream:runtime, resolver, streams, player, diagnostics, backup',
  },
  {
    status: 'Ready',
    label: 'Material 3 Compose screens (Home, Search, Library, Detail, Settings)',
    detail: 'Dynamic Android 12+ color scheme support, tonal surface containers, Shapes, Typography, NavigationBar with pill indicator, Switches, and FilterChips.',
  },
  {
    status: 'Ready',
    label: 'GitHub Actions workflow (.github/workflows/android-ci.yml)',
    detail: 'JDK 17, Gradle 8.11.1, Android SDK 35, unit tests, lint, assembleDebug, apksigner verify, SHA-256 checksum, and artifact uploads.',
  },
  {
    status: 'Owner step',
    label: 'Attach GitHub repository and push source',
    detail: 'Create an empty private Rashedul0103/Nuvio-Android repo or attach your GitHub account to trigger Android CI.',
  },
  {
    status: 'Owner step',
    label: 'Generate official gradle-wrapper.jar (optional when CI uses setup-gradle)',
    detail: 'Run `gradle wrapper --gradle-version 8.11.1` on a machine with Java/Gradle installed and commit the wrapper JAR.',
  },
  {
    status: 'Phase 1 gate',
    label: 'Pin recloudstream/cloudstream host commit & verify real .cs3 execution',
    detail: 'CloudStreamHostAdapter refuses to simulate providers. Attach the pinned GPL-3.0 host module and verify search → load → loadLinks on Android 12.',
  },
  {
    status: 'Pending',
    label: 'Remaining Compose screens & live API 31 device validation',
    detail: 'Onboarding, Addons manager, Extensions manager, SourcesSheet with manual candidate confirmation, and NuvioPlayerActivity controls UI.',
  },
];

export function BuildCiView() {
  const [workflowYaml, setWorkflowYaml] = useState('');
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    fetch('/api/project/file?path=.github/workflows/android-ci.yml')
      .then((r) => r.json())
      .then((data: { content?: string }) => setWorkflowYaml(data.content ?? ''))
      .catch(() => setWorkflowYaml('Unable to load workflow file.'));
  }, []);

  const copyGit = async () => {
    await navigator.clipboard.writeText(GIT_COMMANDS);
    setCopied(true);
    setTimeout(() => setCopied(false), 1600);
  };

  return (
    <div className="mx-auto max-w-7xl space-y-8 px-6 py-8">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-[var(--md-sys-color-outline-variant)] pb-5">
        <div>
          <h1 className="font-display text-2xl font-bold tracking-tight text-[var(--md-sys-color-on-surface)]">
            GitHub Actions Build & Handover
          </h1>
          <p className="mt-1 max-w-2xl text-sm text-[var(--md-sys-color-on-surface-variant)]">
            Android APKs are built exclusively on GitHub-hosted runners via{' '}
            <code className="font-mono">.github/workflows/android-ci.yml</code> — never fabricated locally without the Android SDK.
          </p>
        </div>
        <a
          href="/api/project/download"
          className="flex min-h-[42px] items-center gap-2 rounded-full bg-[var(--md-sys-color-primary)] px-5 text-xs font-semibold text-[var(--md-sys-color-on-primary)] transition-opacity hover:opacity-90 whitespace-nowrap shrink-0"
        >
          <Download className="h-4 w-4" />
          Download Nuvio-Android ZIP
        </a>
      </div>

      {/* Checklist Table */}
      <section className="overflow-hidden rounded-[24px] bg-[var(--md-sys-color-surface-container)]">
        <table className="w-full text-left text-xs">
          <thead>
            <tr className="border-b border-[var(--md-sys-color-outline-variant)] text-[var(--md-sys-color-outline)]">
              <th className="px-5 py-3.5 font-medium">State</th>
              <th className="px-5 py-3.5 font-medium">Item</th>
              <th className="hidden px-5 py-3.5 font-medium md:table-cell">Details</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[var(--md-sys-color-outline-variant)]/50">
            {CHECKLIST.map((row) => (
              <tr key={row.label}>
                <td className="whitespace-nowrap px-5 py-4 align-top font-semibold text-[var(--md-sys-color-primary)]">
                  {row.status}
                </td>
                <td className="px-5 py-4 align-top font-medium text-[var(--md-sys-color-on-surface)]">
                  {row.label}
                </td>
                <td className="hidden px-5 py-4 align-top text-[var(--md-sys-color-on-surface-variant)] md:table-cell">
                  {row.detail}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-[400px_1fr]">
        <section className="rounded-[24px] bg-[var(--md-sys-color-surface-container)] p-5">
          <div className="flex items-center justify-between">
            <h2 className="font-display text-sm font-semibold text-[var(--md-sys-color-on-surface)]">
              Git Push Commands
            </h2>
            <button
              type="button"
              onClick={copyGit}
              className="flex min-h-[34px] items-center gap-1.5 rounded-full bg-[var(--md-sys-color-secondary-container)] px-3.5 text-xs font-medium text-[var(--md-sys-color-on-secondary-container)] hover:opacity-90"
            >
              {copied ? <Check className="h-3.5 w-3.5" /> : <Copy className="h-3.5 w-3.5" />}
              {copied ? 'Copied' : 'Copy'}
            </button>
          </div>
          <pre className="mt-3 overflow-x-auto rounded-[16px] bg-[var(--md-sys-color-surface-container-lowest)] p-4 font-mono text-xs leading-relaxed text-[var(--md-sys-color-on-surface)]">
            {GIT_COMMANDS}
          </pre>
          <p className="mt-3 text-xs leading-relaxed text-[var(--md-sys-color-on-surface-variant)]">
            Release signing keys (<code className="font-mono">.jks</code> /{' '}
            <code className="font-mono">.keystore</code>) stay strictly in GitHub Actions secrets — never committed to Git.
          </p>
        </section>

        <section className="overflow-hidden rounded-[24px] border border-[var(--md-sys-color-outline-variant)] bg-[var(--md-sys-color-surface-container-lowest)]">
          <div className="border-b border-[var(--md-sys-color-outline-variant)] bg-[var(--md-sys-color-surface-container)] px-5 py-3 font-mono text-xs text-[var(--md-sys-color-on-surface)]">
            .github/workflows/android-ci.yml
          </div>
          <pre className="max-h-[420px] overflow-auto p-5 font-mono text-xs leading-relaxed text-[var(--md-sys-color-on-surface)]">
            {workflowYaml || 'Loading workflow…'}
          </pre>
        </section>
      </div>
    </div>
  );
}
