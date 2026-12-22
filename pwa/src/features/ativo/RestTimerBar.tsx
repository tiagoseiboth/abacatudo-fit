import { Timer } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { formatDurationMmSs } from '../../domain/calculators';
import { computeRemainingSec, type RestTimerSnapshot } from '../../domain/restTimer';
import { playRestFinishedChime } from '../../domain/webAudioAlert';

interface RestTimerBarProps {
  timer: RestTimerSnapshot;
  soundEnabled: boolean;
  onAdjust: (deltaSec: number) => void;
  onSkip: () => void;
}

export function RestTimerBar({ timer, soundEnabled, onAdjust, onSkip }: RestTimerBarProps) {
  const [remaining, setRemaining] = useState(() => computeRemainingSec(timer.restEndsAtEpochMs));
  const notifiedEndRef = useRef<number | null>(null);

  useEffect(() => {
    const tick = () => {
      const rem = computeRemainingSec(timer.restEndsAtEpochMs);
      setRemaining(rem);
      if (
        timer.restEndsAtEpochMs !== null &&
        rem === 0 &&
        notifiedEndRef.current !== timer.restEndsAtEpochMs
      ) {
        notifiedEndRef.current = timer.restEndsAtEpochMs;
        if (soundEnabled && document.visibilityState === 'visible') {
          playRestFinishedChime();
        }
      }
    };
    tick();
    const id = window.setInterval(tick, 250);
    const onVis = () => tick();
    document.addEventListener('visibilitychange', onVis);
    return () => {
      window.clearInterval(id);
      document.removeEventListener('visibilitychange', onVis);
    };
  }, [timer.restEndsAtEpochMs, soundEnabled]);

  if (timer.restEndsAtEpochMs === null) return null;

  const pct =
    timer.totalDurationSec > 0
      ? Math.max(0, Math.min(100, (remaining / timer.totalDurationSec) * 100))
      : 0;

  return (
    <div
      style={{
        background: remaining === 0 ? 'var(--primary)' : 'var(--primary-container)',
        color: remaining === 0 ? 'var(--on-primary)' : 'var(--on-primary-container)',
        padding: '10px 14px',
        borderTop: '1px solid var(--border)',
      }}
      role="timer"
      aria-live="polite"
    >
      <div className="row-between">
        <div className="row">
          <Timer size={18} />
          <div>
            <div style={{ fontWeight: 900, fontSize: 18, fontVariantNumeric: 'tabular-nums' }}>
              {remaining === 0 ? 'Descanso concluído!' : formatDurationMmSs(remaining)}
            </div>
            <div className="tiny" style={{ opacity: 0.85 }}>
              {timer.label}
            </div>
          </div>
        </div>
        <div className="row" style={{ gap: 4 }}>
          <button
            type="button"
            className="btn btn-outline btn-sm"
            style={{ background: 'var(--surface)', color: 'var(--text)' }}
            onClick={() => onAdjust(-15)}
          >
            -15s
          </button>
          <button
            type="button"
            className="btn btn-outline btn-sm"
            style={{ background: 'var(--surface)', color: 'var(--text)' }}
            onClick={() => onAdjust(30)}
          >
            +30s
          </button>
          <button
            type="button"
            className="btn btn-primary btn-sm"
            onClick={onSkip}
          >
            Pular
          </button>
        </div>
      </div>
      <div
        style={{
          marginTop: 8,
          height: 4,
          borderRadius: 999,
          background: 'rgba(0,0,0,0.12)',
          overflow: 'hidden',
        }}
      >
        <div
          style={{
            height: '100%',
            width: `${pct}%`,
            background: remaining === 0 ? '#fff' : 'var(--primary)',
            transition: 'width 0.25s linear',
          }}
        />
      </div>
    </div>
  );
}
