// Writes a JSON snapshot of the GitHub data the project dashboard shows.
// Run in the Pages workflow with the built-in GITHUB_TOKEN (1,000 requests/hour),
// so visitors read this file instead of calling the API from their browsers.
//
// Usage: node scripts/snapshot.mjs <output-file>
// Env:   GITHUB_TOKEN (optional, recommended), REPO (default trilokmehta/ShelfScout)

import { writeFile, mkdir } from 'node:fs/promises';
import { dirname } from 'node:path';

const REPO = process.env.REPO || 'trilokmehta/ShelfScout';
const API = `https://api.github.com/repos/${REPO}`;
const OUT = process.argv[2];
if (!OUT) {
  console.error('usage: node scripts/snapshot.mjs <output-file>');
  process.exit(1);
}

// Must match the paths the page requests through gh() in docs/index.html.
const PATHS = [
  '',
  '/releases/latest',
  '/pulls?state=all&per_page=100',
  '/issues?state=all&per_page=100',
  '/branches?per_page=100',
  '/actions/runs?per_page=100',
  '/releases?per_page=100',
  '/commits?per_page=100',
  '/contributors?per_page=30',
  '/languages',
];

const headers = { Accept: 'application/vnd.github+json', 'User-Agent': 'shelfscout-snapshot' };
if (process.env.GITHUB_TOKEN) headers.Authorization = `Bearer ${process.env.GITHUB_TOKEN}`;

const data = {};
const failed = [];
for (const p of PATHS) {
  try {
    const r = await fetch(API + p, { headers });
    if (!r.ok) throw new Error(`HTTP ${r.status}`);
    data[p] = await r.json();
  } catch (e) {
    failed.push(`${p || '/'}: ${e.message}`);
  }
}

// The page treats a missing key as "fall back to the live API", so a partial
// snapshot is still useful. Fail only if nothing at all came back.
if (!data['']) {
  console.error('Could not read the repository:', failed.join('; '));
  process.exit(1);
}

const out = { generated: new Date().toISOString(), repo: REPO, data };
await mkdir(dirname(OUT), { recursive: true });
await writeFile(OUT, JSON.stringify(out));
console.log(`Wrote ${Object.keys(data).length}/${PATHS.length} endpoints to ${OUT}`);
if (failed.length) console.warn('Skipped:', failed.join('; '));
