// The demo treemap: a squarified layout of the sample scan, drawn with one element per file so
// tiles can glide to their new places when you zoom.
import { root, types, colorFor, typeOf, extension } from './data.js';
import { formatSize, formatShare } from './format.js';

const reduceMotion = matchMedia('(prefers-reduced-motion: reduce)');

/** Squarified layout (Bruls, Huizing, van Wijk) of `items` (sorted largest first) in a box. */
function squarify(items, x, y, w, h) {
  const out = [];
  const total = items.reduce((s, n) => s + n.size, 0);
  if (total <= 0 || w <= 0 || h <= 0) return out;
  const scale = (w * h) / total;
  let rest = items.slice();
  while (rest.length) {
    const short = Math.min(w, h);
    const row = [];
    let rowArea = 0;
    let best = Infinity;
    while (rest.length) {
      const a = rest[0].size * scale;
      const next = rowArea + a;
      const maxA = Math.max(a, ...row.map((n) => n.size * scale));
      const minA = Math.min(a, ...row.map((n) => n.size * scale));
      const worst = Math.max((short * short * maxA) / (next * next), (next * next) / (short * short * minA));
      if (worst > best) break;
      best = worst;
      row.push(rest.shift());
      rowArea = next;
    }
    const thick = rowArea / short;
    let offset = 0;
    for (const n of row) {
      const len = (n.size * scale) / thick;
      if (w >= h) out.push({ node: n, x, y: y + offset, w: thick, h: len });
      else out.push({ node: n, x: x + offset, y, w: len, h: thick });
      offset += len;
    }
    if (w >= h) {
      x += thick;
      w -= thick;
    } else {
      y += thick;
      h -= thick;
    }
  }
  return out;
}

/** Every drawn tile under `view`, plus the outlines of its direct subfolders. */
function layout(view, width, height) {
  const tiles = [];
  const outlines = [];
  (function place(node, x, y, w, h, depth) {
    for (const r of squarify(node.children, x, y, w, h)) {
      const n = r.node;
      if (depth === 0 && n.children) outlines.push(r);
      if (n.children && r.w * r.h > 60) place(n, r.x, r.y, r.w, r.h, depth + 1);
      else tiles.push(r);
    }
  })(view, 0, 0, width, height, 0);
  return { tiles, outlines };
}

/** The largest file anywhere under `node`. */
function largestFile(node) {
  if (!node.children) return node;
  let best = null;
  for (const c of node.children) {
    const f = largestFile(c);
    if (!best || f.size > best.size) best = f;
  }
  return best;
}

/** The child of `ancestor` on the way down to `node`. */
function childToward(ancestor, node) {
  let n = node;
  while (n.parent && n.parent !== ancestor) n = n.parent;
  return n.parent === ancestor ? n : null;
}

export function mountTreemap(el) {
  const canvas = el.querySelector('.tm-canvas');
  const crumbs = el.querySelector('.tm-crumbs');
  const up = el.querySelector('.tm-up');
  const title = el.querySelector('.tm-title');
  const meta = el.querySelector('.tm-meta');
  const info = el.querySelector('.tm-info');
  const zoomBtn = el.querySelector('.tm-zoom');
  const folders = el.querySelector('.tm-folders');
  const legend = el.querySelector('.tm-legend');

  let view = root;
  let selected = largestFile(root);
  let hovered = null;
  let highlight = null;
  let first = true;
  const tileEls = new Map();
  const outlineEls = new Map();

  function tileEl(node) {
    let t = tileEls.get(node);
    if (!t) {
      t = document.createElement('div');
      t.className = 'tile';
      t.style.setProperty('--c', node.children ? colorFor(largestFile(node).name) : colorFor(node.name));
      t.dataset.ext = node.children ? extension(largestFile(node).name) : extension(node.name);
      t._node = node;
      tileEls.set(node, t);
    }
    return t;
  }

  function render(animate) {
    const w = canvas.clientWidth;
    const h = canvas.clientHeight;
    const { tiles, outlines } = layout(view, w, h);
    canvas.classList.toggle('no-anim', !animate || reduceMotion.matches);

    const keep = new Set();
    tiles.forEach((r, i) => {
      const t = tileEl(r.node);
      keep.add(t);
      t.style.left = `${r.x}px`;
      t.style.top = `${r.y}px`;
      t.style.width = `${r.w}px`;
      t.style.height = `${r.h}px`;
      t.classList.toggle('selected', r.node === selected);
      t.classList.toggle('lit', highlight !== null && t.dataset.ext === highlight);
      if (!t.isConnected) {
        if (first && !reduceMotion.matches) {
          t.classList.add('enter');
          t.style.animationDelay = `${Math.min(i * 1.4, 700)}ms`;
          t.addEventListener('animationend', () => t.classList.remove('enter'), { once: true });
        }
        canvas.append(t);
      }
    });
    for (const [node, t] of tileEls) {
      if (!keep.has(t)) {
        t.remove();
        tileEls.delete(node);
      }
    }

    const keepOutlines = new Set();
    for (const r of outlines) {
      let o = outlineEls.get(r.node);
      if (!o) {
        o = document.createElement('div');
        o.className = 'tm-outline';
        o.innerHTML = '<span></span>';
        outlineEls.set(r.node, o);
      }
      keepOutlines.add(o);
      Object.assign(o.style, { left: `${r.x}px`, top: `${r.y}px`, width: `${r.w}px`, height: `${r.h}px` });
      const label = o.firstChild;
      label.textContent = r.node.name;
      label.hidden = r.w < 84 || r.h < 34;
      if (!o.isConnected) canvas.append(o);
    }
    for (const [node, o] of outlineEls) {
      if (!keepOutlines.has(o)) {
        o.remove();
        outlineEls.delete(node);
      }
    }
    first = false;
  }

  function renderChrome() {
    title.textContent = view === root ? 'Internal shared storage' : view.name;
    meta.textContent = `${formatSize(view.size)}, ${view.files.toLocaleString('en')} files`;
    up.disabled = view === root;

    crumbs.replaceChildren();
    const chain = [];
    for (let n = view; n; n = n.parent) chain.unshift(n);
    chain.forEach((n, i) => {
      const b = document.createElement('button');
      b.className = 'crumb';
      b.textContent = n === root ? 'Internal storage' : n.name;
      if (i === chain.length - 1) b.setAttribute('aria-current', 'location');
      b.addEventListener('click', () => zoomTo(n));
      crumbs.append(b);
    });

    folders.replaceChildren();
    for (const c of view.children.filter((c) => c.children).slice(0, 8)) {
      const b = document.createElement('button');
      b.className = 'chip';
      b.innerHTML = `<span class="chip-name"></span><span class="chip-size"></span>`;
      b.firstChild.textContent = c.name;
      b.lastChild.textContent = formatSize(c.size);
      b.addEventListener('click', () => {
        selected = largestFile(c);
        zoomTo(c);
      });
      folders.append(b);
    }
    renderInfo();
  }

  function renderInfo() {
    const n = hovered ?? selected;
    const parent = n.parent;
    const type = typeOf(n.name);
    info.querySelector('.tm-info-swatch').style.background = colorFor(n.name);
    info.querySelector('.tm-info-name').textContent = n.name;
    info.querySelector('.tm-info-detail').textContent =
      `${type ? `${type.kind}, ` : ''}${formatSize(n.size)}, ` +
      `${formatShare(n.size, parent.size)} of ${parent === root ? 'storage' : parent.name}`;
    info.querySelector('.tm-info-path').textContent = n.path;
    zoomBtn.hidden = hovered !== null || !childToward(view, selected)?.children;
  }

  function zoomTo(node) {
    if (!node.children) node = node.parent;
    view = node;
    if (!childToward(view, selected)) selected = largestFile(view);
    render(true);
    renderChrome();
  }

  function zoomIn() {
    const next = childToward(view, selected);
    if (next?.children) zoomTo(next);
  }

  function tileAt(e) {
    const t = e.target.closest('.tile');
    return t?._node ?? null;
  }

  canvas.addEventListener('click', (e) => {
    const n = tileAt(e);
    if (!n) return;
    selected = n.children ? largestFile(n) : n;
    hovered = null;
    tileEls.forEach((t, node) => t.classList.toggle('selected', node === selected));
    renderInfo();
  });
  canvas.addEventListener('dblclick', (e) => {
    if (tileAt(e)) zoomIn();
  });
  canvas.addEventListener('pointermove', (e) => {
    if (e.pointerType !== 'mouse') return;
    const n = tileAt(e);
    const f = n && (n.children ? largestFile(n) : n);
    if (f !== hovered) {
      hovered = f;
      renderInfo();
    }
  });
  canvas.addEventListener('pointerleave', () => {
    hovered = null;
    renderInfo();
  });
  up.addEventListener('click', () => view.parent && zoomTo(view.parent));
  zoomBtn.addEventListener('click', zoomIn);

  // Types: tap one to highlight its files, like the app's Types view.
  for (const t of types.slice(0, 9)) {
    const b = document.createElement('button');
    b.className = 'chip type-chip';
    b.setAttribute('aria-pressed', 'false');
    b.innerHTML = `<span class="dot"></span><span class="chip-name"></span><span class="chip-size"></span>`;
    b.querySelector('.dot').style.background = t.color;
    b.querySelector('.chip-name').textContent = `.${t.ext}`;
    b.querySelector('.chip-size').textContent = formatSize(t.size);
    b.title = `${t.kind}, ${t.files} files`;
    b.addEventListener('click', () => {
      highlight = highlight === t.ext ? null : t.ext;
      legend.querySelectorAll('button').forEach((x) => x.setAttribute('aria-pressed', String(x === b && highlight !== null)));
      canvas.classList.toggle('highlighting', highlight !== null);
      tileEls.forEach((el) => el.classList.toggle('lit', el.dataset.ext === highlight));
    });
    legend.append(b);
  }

  let started = false;
  const start = () => {
    if (started) return;
    started = true;
    render(false);
    renderChrome();
  };
  // Lay out again (without animation) when the card changes size.
  new ResizeObserver(() => (started ? render(false) : start())).observe(canvas);
}
