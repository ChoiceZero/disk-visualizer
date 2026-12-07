// Material You dynamic color: turns one seed color into full light and dark schemes, the same way
// Android 12+ turns a wallpaper into the system palette.
import {
  Hct,
  MaterialDynamicColors as C,
  SchemeTonalSpot,
  hexFromArgb,
  argbFromHex,
} from '@material/material-color-utilities';

export const DEFAULT_SEED = '#6750a4';
const STORAGE_KEY = 'dv-seed';
const CSS_KEY = 'dv-theme-css';

const ROLES = {
  primary: C.primary,
  'on-primary': C.onPrimary,
  'primary-container': C.primaryContainer,
  'on-primary-container': C.onPrimaryContainer,
  secondary: C.secondary,
  'secondary-container': C.secondaryContainer,
  'on-secondary-container': C.onSecondaryContainer,
  tertiary: C.tertiary,
  'tertiary-container': C.tertiaryContainer,
  'on-tertiary-container': C.onTertiaryContainer,
  surface: C.surface,
  'surface-dim': C.surfaceDim,
  'surface-container-lowest': C.surfaceContainerLowest,
  'surface-container-low': C.surfaceContainerLow,
  'surface-container': C.surfaceContainer,
  'surface-container-high': C.surfaceContainerHigh,
  'surface-container-highest': C.surfaceContainerHighest,
  'on-surface': C.onSurface,
  'on-surface-variant': C.onSurfaceVariant,
  outline: C.outline,
  'outline-variant': C.outlineVariant,
  'inverse-surface': C.inverseSurface,
  'inverse-on-surface': C.inverseOnSurface,
  'inverse-primary': C.inversePrimary,
};

export function scheme(seedHex, dark) {
  return new SchemeTonalSpot(Hct.fromInt(argbFromHex(seedHex)), dark, 0, '2025');
}

function declarations(s) {
  return Object.entries(ROLES)
    .map(([name, role]) => `--md-${name}:${hexFromArgb(role.getArgb(s))};`)
    .join('');
}

/** CSS that defines every color role for the seed, light by default and dark when asked for. */
export function themeCss(seedHex) {
  const light = declarations(scheme(seedHex, false));
  const dark = declarations(scheme(seedHex, true));
  // :root:root outranks the fallback scheme in style.css wherever this <style> sits in <head>.
  return `:root:root{${light}}@media (prefers-color-scheme: dark){:root:root{${dark}}}`;
}

/** Primary, secondary and tertiary of a seed, for the swatches of the color picker. */
export function swatch(seedHex, dark) {
  const s = scheme(seedHex, dark);
  return {
    primary: hexFromArgb(C.primary.getArgb(s)),
    secondary: hexFromArgb(C.secondaryContainer.getArgb(s)),
    tertiary: hexFromArgb(C.tertiaryContainer.getArgb(s)),
  };
}

export function storedSeed() {
  try {
    return localStorage.getItem(STORAGE_KEY) || DEFAULT_SEED;
  } catch {
    return DEFAULT_SEED;
  }
}

export function applySeed(seedHex) {
  const css = themeCss(seedHex);
  let style = document.getElementById('dynamic-theme');
  if (!style) {
    style = document.createElement('style');
    style.id = 'dynamic-theme';
    document.head.append(style);
  }
  style.textContent = css;
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', swatch(seedHex, false).primary);
  try {
    if (seedHex === DEFAULT_SEED) {
      localStorage.removeItem(STORAGE_KEY);
      localStorage.removeItem(CSS_KEY);
    } else {
      localStorage.setItem(STORAGE_KEY, seedHex);
      // Read by the inline script in index.html so a returning visitor's colors paint first.
      localStorage.setItem(CSS_KEY, css);
    }
  } catch {
    // Private mode or blocked storage: the colors still apply for this visit.
  }
}
