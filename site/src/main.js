import '@fontsource-variable/roboto-flex/wdth.css';
import './style.css';
import release from './release.json';
import { DEFAULT_SEED, applySeed, storedSeed, swatch } from './theme.js';
import { drawShapes, morpher } from './shapes.js';
import { mountTreemap } from './treemap.js';
import { formatSize } from './format.js';

applySeed(storedSeed());
drawShapes();
mountTreemap(document.querySelector('.treemap-demo'));

// Download links go straight to the newest APK when the build could read it.
for (const a of document.querySelectorAll('.download-link')) a.href = release.apkUrl;
if (release.version) {
  const kind = release.prerelease ? 'Pre-release' : 'Version';
  const text = `${kind} ${release.version}, ${formatSize(release.apkSize)}. Free and open source. Android 8.0 or newer.`;
  document.querySelectorAll('.release-line').forEach((p) => (p.textContent = text));
}

// The hero button's icon sits in a shape that morphs on hover and press, as M3 Expressive buttons do.
const heroShape = document.querySelector('.btn-shape path');
if (heroShape) {
  const to = morpher(heroShape, 'cookie9');
  const btn = heroShape.closest('a');
  btn.addEventListener('pointerenter', () => to('clover4', 45));
  btn.addEventListener('pointerleave', () => to('cookie9', 0));
  btn.addEventListener('pointerdown', () => to('sunny', 90));
  btn.addEventListener('focus', () => to('clover4', 45));
  btn.addEventListener('blur', () => to('cookie9', 0));
}

// Seed colors, like the wallpaper color options in Android's "Wallpaper & style".
const SEEDS = [
  { name: 'Lavender', hex: DEFAULT_SEED },
  { name: 'Lagoon', hex: '#006a6a' },
  { name: 'Moss', hex: '#4c662b' },
  { name: 'Marigold', hex: '#a26a00' },
  { name: 'Clay', hex: '#9c4a2f' },
  { name: 'Rose', hex: '#a0405f' },
  { name: 'Ocean', hex: '#1f5fbf' },
];
const picker = document.querySelector('.seed-picker');
const dark = matchMedia('(prefers-color-scheme: dark)');
let seed = storedSeed();
const swatchEls = [];

function paintSwatches() {
  for (const { el, hex } of swatchEls) {
    const s = swatch(hex, dark.matches);
    el.style.setProperty('--s1', s.primary);
    el.style.setProperty('--s2', s.secondary);
    el.style.setProperty('--s3', s.tertiary);
  }
}

function choose(hex) {
  seed = hex;
  applySeed(hex);
  for (const s of swatchEls) {
    const on = s.hex === hex;
    s.el.setAttribute('aria-checked', String(on));
    s.el.tabIndex = on ? 0 : -1;
    s.morph(on ? 'cookie9' : 'circle', on ? 20 : 0);
  }
  custom.setAttribute('aria-checked', String(!swatchEls.some((s) => s.hex === hex)));
}

SEEDS.forEach(({ name, hex }) => {
  const el = document.createElement('button');
  el.className = 'seed';
  el.setAttribute('role', 'radio');
  el.setAttribute('aria-label', name);
  el.title = name;
  const id = `clip-${name.toLowerCase()}`;
  el.innerHTML = `<svg viewBox="0 0 100 100" aria-hidden="true"><defs><clipPath id="${id}"><path /></clipPath></defs>
    <g clip-path="url(#${id})"><rect class="s1" width="100" height="50" /><rect class="s2" y="50" width="50" height="50" /><rect class="s3" x="50" y="50" width="50" height="50" /></g></svg>`;
  const morph = morpher(el.querySelector('path'), hex === seed ? 'cookie9' : 'circle', hex === seed ? 20 : 0);
  el.addEventListener('click', () => choose(hex));
  swatchEls.push({ el, hex, morph });
  picker.append(el);
});

const custom = document.createElement('label');
custom.className = 'seed seed-custom';
custom.setAttribute('role', 'radio');
custom.title = 'Any color';
custom.innerHTML = `<svg class="icon" aria-hidden="true"><use href="#i-palette" /></svg><span class="visually-hidden">Any color</span><input type="color" />`;
const input = custom.querySelector('input');
input.value = seed;
input.addEventListener('input', () => choose(input.value));
picker.append(custom);

picker.addEventListener('keydown', (e) => {
  const i = swatchEls.findIndex((s) => s.el === document.activeElement);
  if (i < 0) return;
  const d = { ArrowRight: 1, ArrowDown: 1, ArrowLeft: -1, ArrowUp: -1 }[e.key];
  if (!d) return;
  e.preventDefault();
  const next = swatchEls[(i + d + swatchEls.length) % swatchEls.length];
  next.el.focus();
  choose(next.hex);
});

paintSwatches();
dark.addEventListener('change', paintSwatches);
choose(seed);
requestAnimationFrame(() => requestAnimationFrame(() => document.documentElement.classList.add('theme-anim')));

// The floating toolbar appears once the hero's own buttons scroll away, and hides while you
// scroll down, like the app's floating toolbar.
const toolbar = document.querySelector('.toolbar');
const heroCta = document.querySelector('.hero .cta-row');
let pastHero = false;
let lastY = scrollY;
new IntersectionObserver(([e]) => {
  pastHero = !e.isIntersecting && e.boundingClientRect.top < 0;
  toolbar.classList.toggle('shown', pastHero);
}).observe(heroCta);
addEventListener(
  'scroll',
  () => {
    const y = scrollY;
    if (Math.abs(y - lastY) < 8) return;
    toolbar.classList.toggle('shown', pastHero && y < lastY);
    lastY = y;
  },
  { passive: true },
);

// Copy the signing certificate's fingerprint.
const copyBtn = document.querySelector('.copy-fp');
copyBtn.addEventListener('click', async () => {
  try {
    await navigator.clipboard.writeText(document.getElementById('fp').textContent);
    copyBtn.querySelector('use').setAttribute('href', '#i-check');
    copyBtn.setAttribute('aria-label', 'Copied');
    setTimeout(() => {
      copyBtn.querySelector('use').setAttribute('href', '#i-content_copy');
      copyBtn.setAttribute('aria-label', 'Copy fingerprint');
    }, 2000);
  } catch {
    getSelection().selectAllChildren(document.getElementById('fp'));
  }
});
