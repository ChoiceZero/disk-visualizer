import { defineConfig } from 'vite';

export default defineConfig({
  // Relative URLs, so the site works at https://<owner>.github.io/<repo>/ and anywhere else.
  base: './',
  // The screenshots and icon live in ../assets, shared with the README.
  server: { fs: { allow: ['..'] } },
  build: { assetsInlineLimit: 0 },
});
