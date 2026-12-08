// Writes src/release.json: the newest release (pre-releases included, like the app's update
// check with "Include pre-releases" on) and its APK, so the download button links straight to the file.
// Never fails the build: without network it falls back to the releases page.
import { writeFileSync } from 'node:fs';

const repo = process.env.GITHUB_REPOSITORY || 'ChoiceZero/disk-visualizer';
const releasesPage = `https://github.com/${repo}/releases`;
const out = new URL('../src/release.json', import.meta.url);

let info = { version: null, prerelease: false, apkUrl: releasesPage, apkSize: null, publishedAt: null, pageUrl: releasesPage };
try {
  const headers = { Accept: 'application/vnd.github+json', 'User-Agent': 'disk-visualizer-site-build' };
  if (process.env.GITHUB_TOKEN) headers.Authorization = `Bearer ${process.env.GITHUB_TOKEN}`;
  const res = await fetch(`https://api.github.com/repos/${repo}/releases?per_page=10`, { headers, signal: AbortSignal.timeout(15000) });
  if (!res.ok) throw new Error(`GitHub answered ${res.status}`);
  const release = (await res.json()).find((r) => !r.draft && r.assets.some((a) => a.name.endsWith('.apk')));
  if (!release) throw new Error('no release with an APK yet');
  const apk = release.assets.find((a) => a.name.endsWith('.apk'));
  info = {
    version: release.tag_name.replace(/^v/, ''),
    prerelease: release.prerelease,
    apkUrl: apk.browser_download_url,
    apkSize: apk.size,
    publishedAt: release.published_at,
    pageUrl: release.html_url,
  };
  console.log(`Latest release: ${info.version}${info.prerelease ? ' (pre-release)' : ''}, ${apk.name}`);
} catch (e) {
  console.warn(`::warning::Could not read the latest release (${e.message}); linking the releases page.`);
}
writeFileSync(out, `${JSON.stringify(info, null, 2)}\n`);
