import { describe, expect, it } from 'vitest';
import { adjustTimerEnd, computeRemainingSec, isTimerExpired, startRestTimer } from './restTimer';

describe('restTimer', () => {
  it('calcula tempo restante baseado no relógio real (resiliente à suspensão iOS)', () => {
    const start = 1_700_000_000_000;
    const timer = startRestTimer(90, 'Supino', start);
    expect(computeRemainingSec(timer.restEndsAtEpochMs, start)).toBe(90);
    // Simula volta de segundo plano após 62,3s
    expect(computeRemainingSec(timer.restEndsAtEpochMs, start + 62_300)).toBe(28);
    expect(isTimerExpired(timer.restEndsAtEpochMs, start + 89_999)).toBe(false);
    expect(isTimerExpired(timer.restEndsAtEpochMs, start + 90_000)).toBe(true);
    expect(computeRemainingSec(timer.restEndsAtEpochMs, start + 120_000)).toBe(0);
  });

  it('ajusta +30s e -15s corretamente sem ficar negativo', () => {
    const start = 1_700_000_000_000;
    const base = startRestTimer(20, 'Rosca', start);
    const plus = adjustTimerEnd(base, 30, start);
    expect(computeRemainingSec(plus.restEndsAtEpochMs, start)).toBe(50);

    const minus = adjustTimerEnd(base, -15, start);
    expect(computeRemainingSec(minus.restEndsAtEpochMs, start)).toBe(5);

    const expired = adjustTimerEnd(base, -30, start);
    expect(expired.restEndsAtEpochMs).toBeNull();
    expect(computeRemainingSec(expired.restEndsAtEpochMs, start)).toBe(0);
  });
});
