import { fail } from './validation.js';

export function perMinute(maximum) {
  const windows = new Map();
  return function limit(keyId) {
    const now = Date.now();
    const current = windows.get(keyId);
    if (current?.until > now) {
      if (current.attempts >= maximum) throw fail(429,'RATE_LIMITED','Try again later');
      current.attempts++;
      return;
    }
    for (const [key, window] of windows) if (window.until <= now) windows.delete(key);
    if (windows.size >= 10000) throw fail(429,'RATE_LIMITED','Try again later');
    windows.set(keyId, { until: now + 60_000, attempts: 1 });
  };
}
