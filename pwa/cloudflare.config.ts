import { defineConfig } from 'cf/config';

export default defineConfig({
  worker: {
    name: 'abacatudo-fit',
    compatibilityDate: '2026-12-21',
    assets: {
      notFoundHandling: 'single-page-application',
    },
  },
});
