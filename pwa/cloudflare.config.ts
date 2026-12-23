import { bindings, defineConfig } from 'cf/config';

export default defineConfig({
  worker: {
    name: 'abacatudo-fit',
    entrypoint: './worker/index.ts',
    compatibilityDate: '2026-12-23',
    compatibilityFlags: ['nodejs_compat'],
    env: {
      ASSETS: bindings.assets(),
      SUPABASE_URL: bindings.text('https://wjcankdbbbmjggttctsa.supabase.co'),
      SUPABASE_PUBLISHABLE_KEY: bindings.text('sb_publishable_6Uw6NUIAGDqewtsFrvIp0g_p3knL2XR'),
    },
    assets: {
      notFoundHandling: 'single-page-application',
      runWorkerFirst: ['/api/*'],
    },
    observability: {
      enabled: true,
      logs: { enabled: true },
      traces: { enabled: true, headSamplingRate: 0.05 },
      issues: { enabled: true },
    },
  },
});
