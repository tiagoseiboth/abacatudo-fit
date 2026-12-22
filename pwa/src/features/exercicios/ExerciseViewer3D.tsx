import { AlertCircle, Pause, Play, RotateCcw } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { useTheme } from '../../app/ThemeProvider';
import type { ExerciseRecord } from '../../domain/models';

interface Fit3dWindow extends Window {
  fit3d?: {
    isLoaded: boolean;
    setExercise: (payload: Record<string, unknown>) => void;
    setTheme: (payload: { isDark: boolean }) => void;
    setPlaying: (playing: boolean) => void;
    setSpeed: (speed: number) => void;
    setPhase: (phase: number) => void;
    setCameraPreset: (preset: string, immediate?: boolean) => void;
  };
}

type CameraPreset = 'iso' | 'lateral' | 'front' | 'top';

const PRESET_OPTIONS: Array<{ id: CameraPreset; label: string }> = [
  { id: 'iso', label: '3/4' },
  { id: 'lateral', label: 'Lateral' },
  { id: 'front', label: 'Frente' },
  { id: 'top', label: 'Topo' },
];

const SPEED_OPTIONS = [0.5, 1, 1.5];

interface ExerciseViewer3DProps {
  exercise: ExerciseRecord;
}

export function ExerciseViewer3D({ exercise }: ExerciseViewer3DProps) {
  const { isDark } = useTheme();
  const iframeRef = useRef<HTMLIFrameElement | null>(null);
  const [status, setStatus] = useState<'loading' | 'ready' | 'error'>('loading');
  const [errorMsg, setErrorMsg] = useState<string>('');
  const [playing, setPlaying] = useState(true);
  const [speed, setSpeed] = useState(1);
  const [phase, setPhase] = useState(0);
  const [preset, setPreset] = useState<CameraPreset>('iso');
  const [reloadNonce, setReloadNonce] = useState(0);

  const pushExercise = () => {
    const win = iframeRef.current?.contentWindow as Fit3dWindow | null;
    if (!win?.fit3d?.isLoaded) return false;
    win.fit3d.setTheme({ isDark });
    win.fit3d.setExercise({
      slug: exercise.slug,
      illustrationKey: exercise.illustrationKey,
      primaryMuscle: exercise.primaryMuscle,
      secondaryMuscles: exercise.secondaryMuscles,
      equipment: exercise.equipment,
      name: exercise.name,
    });
    win.fit3d.setSpeed(speed);
    win.fit3d.setPlaying(playing);
    return true;
  };

  useEffect(() => {
    setStatus('loading');
    setErrorMsg('');
    const startedAt = Date.now();

    const interval = window.setInterval(() => {
      const win = iframeRef.current?.contentWindow as Fit3dWindow | null;
      if (win?.fit3d?.isLoaded) {
        window.clearInterval(interval);
        try {
          pushExercise();
          setStatus('ready');
        } catch (err) {
          setStatus('error');
          setErrorMsg(err instanceof Error ? err.message : 'Erro ao carregar animação 3D.');
        }
        return;
      }
      if (Date.now() - startedAt > 12_000) {
        window.clearInterval(interval);
        setStatus('error');
        setErrorMsg('Tempo limite ao carregar o modelo 3D (WebGL lento ou indisponível).');
      }
    }, 150);

    return () => {
      window.clearInterval(interval);
    };
  }, [reloadNonce, exercise.id]);

  useEffect(() => {
    if (status === 'ready') {
      const win = iframeRef.current?.contentWindow as Fit3dWindow | null;
      win?.fit3d?.setTheme({ isDark });
    }
  }, [isDark, status]);

  // Limpa iframe explícitamente ao desmontar para liberar memória WebGL no Safari iOS
  useEffect(() => {
    return () => {
      if (iframeRef.current) {
        iframeRef.current.src = 'about:blank';
      }
    };
  }, []);

  const togglePlay = () => {
    const next = !playing;
    setPlaying(next);
    const win = iframeRef.current?.contentWindow as Fit3dWindow | null;
    win?.fit3d?.setPlaying(next);
  };

  const handleSpeed = (s: number) => {
    setSpeed(s);
    const win = iframeRef.current?.contentWindow as Fit3dWindow | null;
    win?.fit3d?.setSpeed(s);
  };

  const handlePreset = (nextPreset: CameraPreset) => {
    setPreset(nextPreset);
    const win = iframeRef.current?.contentWindow as Fit3dWindow | null;
    win?.fit3d?.setCameraPreset(nextPreset, false);
  };

  const handlePhase = (val: number) => {
    setPhase(val);
    setPlaying(false);
    const win = iframeRef.current?.contentWindow as Fit3dWindow | null;
    win?.fit3d?.setPlaying(false);
    win?.fit3d?.setPhase(val);
  };

  if (status === 'error') {
    return (
      <div className="card stack-sm" style={{ alignItems: 'center', textAlign: 'center', padding: 20 }}>
        <AlertCircle size={28} color="var(--failure)" />
        <div style={{ fontWeight: 800 }}>Visualizador 3D indisponível</div>
        <div className="small muted">{errorMsg}</div>
        <button
          type="button"
          className="btn btn-tonal btn-sm"
          onClick={() => setReloadNonce((n) => n + 1)}
        >
          <RotateCcw size={16} />
          <span>Tentar carregar 3D novamente</span>
        </button>
      </div>
    );
  }

  return (
    <div className="stack-sm">
      <div
        style={{
          position: 'relative',
          width: '100%',
          aspectRatio: '4 / 3',
          borderRadius: 'var(--radius-lg)',
          overflow: 'hidden',
          border: '1px solid var(--border)',
          background: isDark ? '#1A2617' : '#F0F7E2',
        }}
      >
        <iframe
          key={reloadNonce}
          ref={iframeRef}
          src="/viewer3d/index.html"
          title={`Animação 3D: ${exercise.name}`}
          style={{ width: '100%', height: '100%', border: 'none', display: 'block' }}
          allow="webgl"
        />
        {status === 'loading' && (
          <div
            style={{
              position: 'absolute',
              inset: 0,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              background: isDark ? 'rgba(26,38,23,0.88)' : 'rgba(240,247,226,0.88)',
              fontWeight: 700,
              fontSize: 14,
            }}
          >
            Carregando modelo 3D...
          </div>
        )}
      </div>

      <div className="row-between" style={{ gap: 6 }}>
        <button type="button" className="btn btn-tonal btn-sm" onClick={togglePlay} disabled={status !== 'ready'}>
          {playing ? <Pause size={16} /> : <Play size={16} />}
          <span>{playing ? 'Pausar' : 'Reproduzir'}</span>
        </button>
        <div className="row" style={{ gap: 4 }}>
          {SPEED_OPTIONS.map((s) => (
            <button
              key={s}
              type="button"
              className={`chip${speed === s ? ' active' : ''}`}
              style={{ minWidth: 44, padding: '4px 10px' }}
              onClick={() => handleSpeed(s)}
              disabled={status !== 'ready'}
            >
              {s}x
            </button>
          ))}
        </div>
      </div>

      <div className="row" style={{ gap: 10 }}>
        <span className="tiny muted" style={{ flexShrink: 0 }}>Fase</span>
        <input
          type="range"
          min={0}
          max={1}
          step={0.01}
          value={phase}
          disabled={status !== 'ready'}
          onChange={(e) => handlePhase(Number(e.target.value))}
          style={{ flex: 1, minHeight: 32, accentColor: 'var(--primary)' }}
          aria-label="Posição da animação"
        />
      </div>

      <div className="chip-strip">
        {PRESET_OPTIONS.map((p) => (
          <button
            key={p.id}
            type="button"
            className={`chip${preset === p.id ? ' active' : ''}`}
            disabled={status !== 'ready'}
            onClick={() => handlePreset(p.id)}
          >
            {p.label}
          </button>
        ))}
      </div>
    </div>
  );
}
