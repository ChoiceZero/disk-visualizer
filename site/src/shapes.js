// Shapes from the Material 3 Expressive shape library, drawn as polar curves r(θ) so any two can
// morph into each other: both are sampled at the same angles and the radii are interpolated.

const SAMPLES = 144;

const superellipse = (p) => (t) => (Math.abs(Math.cos(t)) ** p + Math.abs(Math.sin(t)) ** p) ** (-1 / p);

const SHAPES = {
  circle: () => 1,
  square: superellipse(5),
  cookie4: (t) => 0.86 + 0.14 * Math.cos(4 * t),
  cookie6: (t) => 0.9 + 0.1 * Math.cos(6 * t),
  cookie9: (t) => 0.92 + 0.08 * Math.cos(9 * t),
  cookie12: (t) => 0.94 + 0.06 * Math.cos(12 * t),
  clover4: (t) => 0.74 + 0.26 * Math.abs(Math.cos(2 * t)) ** 0.9,
  clover8: (t) => 0.78 + 0.22 * Math.abs(Math.cos(4 * t)) ** 0.8,
  sunny: (t) => 0.86 + 0.14 * Math.cos(8 * t) ** 3,
  flower: (t) => 0.7 + 0.3 * Math.abs(Math.cos(3 * t)) ** 0.55,
  pentagon: (t) => {
    const k = (2 * Math.PI) / 5;
    const a = ((((t + Math.PI / 2) % k) + k) % k) - k / 2;
    return Math.cos(Math.PI / 5) / Math.cos(a) * 0.97 + 0.03;
  },
};

/** Radii of a shape at SAMPLES angles, scaled so the shape just fits a unit circle. */
export function radii(name) {
  const f = SHAPES[name] ?? SHAPES.circle;
  const r = Array.from({ length: SAMPLES }, (_, i) => f((i / SAMPLES) * 2 * Math.PI));
  const max = Math.max(...r);
  return r.map((v) => v / max);
}

/** An SVG path for radii `r` in a 100 × 100 box, rotated by `turn` degrees. */
export function path(r, turn = 0) {
  const off = (turn * Math.PI) / 180 - Math.PI / 2;
  const pts = r.map((v, i) => {
    const a = (i / r.length) * 2 * Math.PI + off;
    return [50 + 50 * v * Math.cos(a), 50 + 50 * v * Math.sin(a)];
  });
  // Catmull-Rom through the samples, as cubic Béziers, for a smooth closed outline.
  let d = `M${pts[0][0].toFixed(2)} ${pts[0][1].toFixed(2)}`;
  for (let i = 0; i < pts.length; i++) {
    const p0 = pts[(i - 1 + pts.length) % pts.length];
    const p1 = pts[i];
    const p2 = pts[(i + 1) % pts.length];
    const p3 = pts[(i + 2) % pts.length];
    const c1 = [p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6];
    const c2 = [p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6];
    d += `C${c1[0].toFixed(2)} ${c1[1].toFixed(2)} ${c2[0].toFixed(2)} ${c2[1].toFixed(2)} ${p2[0].toFixed(2)} ${p2[1].toFixed(2)}`;
  }
  return `${d}Z`;
}

const reduceMotion = matchMedia('(prefers-reduced-motion: reduce)');

/**
 * Morphs the <path> `el` between shapes with a spring, the motion M3 Expressive uses for shape
 * changes. Returns `to(name, turn)` to start a morph.
 */
export function morpher(el, initial, turn = 0) {
  let from = radii(initial);
  let target = from;
  let current = from;
  let angle = turn;
  let angleFrom = turn;
  let angleTo = turn;
  let x = 1; // progress
  let v = 0;
  let raf = 0;
  el.setAttribute('d', path(current, angle));

  const step = () => {
    // Underdamped spring toward 1: a small overshoot, then settle.
    const k = 260;
    const c = 20;
    const dt = 1 / 60;
    v += (k * (1 - x) - c * v) * dt;
    x += v * dt;
    current = from.map((r, i) => r + (target[i] - r) * x);
    angle = angleFrom + (angleTo - angleFrom) * x;
    el.setAttribute('d', path(current, angle));
    if (Math.abs(1 - x) > 0.0005 || Math.abs(v) > 0.0005) raf = requestAnimationFrame(step);
    else raf = 0;
  };

  return function to(name, turnTo = angleTo) {
    from = current;
    angleFrom = angle;
    target = radii(name);
    angleTo = turnTo;
    if (reduceMotion.matches) {
      current = target;
      angle = angleTo;
      el.setAttribute('d', path(current, angle));
      return;
    }
    x = 0;
    v = 0;
    if (!raf) raf = requestAnimationFrame(step);
  };
}

/** Fills every <svg data-shape="name"> placeholder with its static shape. */
export function drawShapes(rootEl = document) {
  for (const svg of rootEl.querySelectorAll('svg[data-shape]')) {
    const p = svg.querySelector('path') ?? svg.appendChild(document.createElementNS('http://www.w3.org/2000/svg', 'path'));
    p.setAttribute('d', path(radii(svg.dataset.shape), Number(svg.dataset.turn ?? 0)));
  }
}
