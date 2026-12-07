// A made-up but typical phone: the sample scan the demo treemap shows.

const MB = 1024 * 1024;
const GB = 1024 * MB;

// Small deterministic PRNG so the demo looks the same on every visit.
function rng(seed) {
  let s = seed >>> 0;
  return () => {
    s = (s + 0x6d2b79f5) >>> 0;
    let t = s;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = rng(20261207);
const between = (lo, hi) => Math.round(lo + (hi - lo) * rand() ** 1.6);
const pad = (n, w) => String(n).padStart(w, '0');

function folder(name, children) {
  return { name, children };
}
function file(name, size) {
  return { name, size };
}
function many(count, make) {
  return Array.from({ length: count }, (_, i) => make(i));
}

const camera = [
  ...many(150, (i) => file(`IMG_2026${pad(1 + (i % 12), 2)}${pad(1 + ((i * 7) % 28), 2)}_${pad(80000 + i * 137, 6)}.jpg`, between(2 * MB, 7 * MB))),
  ...many(12, (i) => file(`VID_2026${pad(1 + i, 2)}14_${pad(190000 + i * 911, 6)}.mp4`, between(60 * MB, 1300 * MB))),
];

export const root = folder('/storage/emulated/0', [
  folder('DCIM', [
    folder('Camera', camera),
    folder('.thumbnails', many(6, (i) => file(`.thumbdata4--${1967290299 + i}`, between(4 * MB, 40 * MB)))),
  ]),
  folder('Pictures', [
    folder('Screenshots', many(90, (i) => file(`Screenshot_2026-${pad(1 + (i % 12), 2)}-${pad(1 + (i % 28), 2)}.png`, between(300 * 1024, 2 * MB)))),
    folder('Instagram', many(40, (i) => file(`IMG_${pad(4100 + i, 4)}.jpg`, between(200 * 1024, 900 * 1024)))),
  ]),
  folder('Movies', [
    file('holiday.mp4', 1.8 * GB),
    file('birthday.mp4', 950 * MB),
    file('concert.mkv', 610 * MB),
    file('clip.mkv', 140 * MB),
  ]),
  folder('Download', [
    file('firmware-update.zip', 2.1 * GB),
    file('ubuntu-26.04-arm64.iso', 1.4 * GB),
    file('photos-backup.zip', 780 * MB),
    file('game-installer.apk', 320 * MB),
    file('podcast-episode-212.mp3', 96 * MB),
    ...many(14, (i) => file(`document-${i + 1}.pdf`, between(200 * 1024, 18 * MB))),
    ...many(6, (i) => file(`app-${i + 1}.apk`, between(8 * MB, 60 * MB))),
  ]),
  folder('WhatsApp', [
    folder('Media', [
      folder('WhatsApp Video', many(45, (i) => file(`VID-20261${pad(i % 10, 1)}0${1 + (i % 9)}-WA${pad(i, 4)}.mp4`, between(4 * MB, 70 * MB)))),
      folder('WhatsApp Images', many(220, (i) => file(`IMG-20261${i % 10}0${1 + (i % 9)}-WA${pad(i, 4)}.jpg`, between(80 * 1024, 450 * 1024)))),
      folder('WhatsApp Voice Notes', many(90, (i) => file(`PTT-2026${pad(i % 100, 4)}-WA${pad(i, 4)}.opus`, between(20 * 1024, 900 * 1024)))),
      folder('WhatsApp Documents', many(18, (i) => file(`scan-${i + 1}.pdf`, between(100 * 1024, 6 * MB)))),
    ]),
    folder('Databases', [file('msgstore.db.crypt15', 1.1 * GB), file('wa.db.crypt15', 24 * MB)]),
  ]),
  folder('Music', [
    ...many(48, (i) => file(`Track ${pad(i + 1, 2)}.mp3`, between(5 * MB, 14 * MB))),
    ...many(16, (i) => file(`Album side ${i + 1}.flac`, between(25 * MB, 60 * MB))),
  ]),
  folder('Podcasts', many(22, (i) => file(`Episode ${180 + i}.m4a`, between(40 * MB, 110 * MB)))),
  folder('Android', [
    folder('data', [
      folder('com.spotify.music', [folder('files', [folder('spotifycache', many(30, (i) => file(`storage-${pad(i, 3)}.file`, between(40 * MB, 160 * MB))))])]),
      folder('com.google.android.youtube', [folder('files', [folder('offline', many(9, (i) => file(`stream-${i}.exo`, between(60 * MB, 300 * MB))))])]),
      folder('org.telegram.messenger', [folder('cache', many(70, (i) => file(`${-4100 + i * 13}_${i}.mp4`, between(1 * MB, 25 * MB))))]),
    ]),
    folder('obb', [folder('com.example.racing', [file('main.2041.com.example.racing.obb', 2.6 * GB)])]),
  ]),
  folder('Documents', [
    ...many(12, (i) => file(`Notes ${i + 1}.docx`, between(40 * 1024, 2 * MB))),
    file('Taxes 2026.pdf', 3 * MB),
    file('Lease.pdf', 1.4 * MB),
  ]),
]);

// Sizes, parents and paths, filled in bottom-up.
(function finish(node, parent) {
  node.parent = parent;
  node.path = parent ? (parent.parent ? `${parent.path}/${node.name}` : `/${node.name}`) : '/';
  if (node.children) {
    node.children.forEach((c) => finish(c, node));
    node.children.sort((a, b) => b.size - a.size);
    node.size = node.children.reduce((s, c) => s + c.size, 0);
    node.files = node.children.reduce((s, c) => s + (c.children ? c.files : 1), 0);
  } else {
    node.size = Math.round(node.size);
  }
})(root, null);

const KINDS = {
  mp4: 'Video', mkv: 'Video', exo: 'Video',
  jpg: 'Image', png: 'Image',
  mp3: 'Audio', flac: 'Audio', m4a: 'Audio', opus: 'Audio',
  zip: 'Archive', iso: 'Disk image', obb: 'Game data',
  apk: 'App package', pdf: 'Document', docx: 'Document',
  crypt15: 'Backup', file: 'Cache',
};

export function extension(name) {
  const dot = name.lastIndexOf('.');
  return dot > 0 ? name.slice(dot + 1).toLowerCase() : '';
}

// The app's file-type palette, handed out from the largest type down.
const PALETTE = [
  '#4FC3F7', '#FF8A65', '#81C784', '#FFD54F', '#BA68C8', '#E57373', '#4DB6AC', '#7986CB',
  '#F06292', '#AED581', '#FFB74D', '#64B5F6', '#DCE775', '#9575CD', '#4DD0E1', '#A1887F',
];
const OTHER = '#B0B0B0';

/** Space per extension, largest first, each with its treemap color. */
export const types = (() => {
  const byExt = new Map();
  (function walk(n) {
    if (n.children) return n.children.forEach(walk);
    const ext = extension(n.name);
    const t = byExt.get(ext) ?? { ext, kind: KINDS[ext] ?? 'Other', size: 0, files: 0 };
    t.size += n.size;
    t.files += 1;
    byExt.set(ext, t);
  })(root);
  const list = [...byExt.values()].sort((a, b) => b.size - a.size);
  list.forEach((t, i) => (t.color = PALETTE[i] ?? OTHER));
  return list;
})();

const colorOf = new Map(types.map((t) => [t.ext, t.color]));
export function colorFor(name) {
  return colorOf.get(extension(name)) ?? OTHER;
}
export function typeOf(name) {
  return types.find((t) => t.ext === extension(name));
}
