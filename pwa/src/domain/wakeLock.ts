interface WakeLockSentinelLike {
  released: boolean;
  release: () => Promise<void>;
}

interface NavigatorWithWakeLock {
  wakeLock?: {
    request: (type: 'screen') => Promise<WakeLockSentinelLike>;
  };
}

let activeSentinel: WakeLockSentinelLike | null = null;

export async function acquireScreenWakeLock(): Promise<boolean> {
  if (typeof navigator === 'undefined') return false;
  const wl = (navigator as NavigatorWithWakeLock).wakeLock;
  if (!wl?.request) return false;
  try {
    if (activeSentinel && !activeSentinel.released) return true;
    activeSentinel = await wl.request('screen');
    return true;
  } catch {
    // Degradação silenciosa caso o Safari iOS/economia de bateria negue
    return false;
  }
}

export async function releaseScreenWakeLock(): Promise<void> {
  if (!activeSentinel) return;
  const current = activeSentinel;
  activeSentinel = null;
  try {
    if (!current.released) await current.release();
  } catch {
    // ignore
  }
}
