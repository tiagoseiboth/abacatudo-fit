export interface SupabaseRuntimeConfig {
  url: string;
  publishableKey: string;
}

const DEFAULT_SUPABASE_URL = 'https://wjcankdbbbmjggttctsa.supabase.co';
const DEFAULT_SUPABASE_KEY = 'sb_publishable_6Uw6NUIAGDqewtsFrvIp0g_p3knL2XR';

export function getSupabaseConfig(): SupabaseRuntimeConfig {
  const envUrl = import.meta.env.VITE_SUPABASE_URL;
  const envKey = import.meta.env.VITE_SUPABASE_PUBLISHABLE_KEY;
  return {
    url: (typeof envUrl === 'string' && envUrl.trim() ? envUrl.trim() : DEFAULT_SUPABASE_URL).replace(/\/+$/, ''),
    publishableKey: typeof envKey === 'string' && envKey.trim() ? envKey.trim() : DEFAULT_SUPABASE_KEY,
  };
}
