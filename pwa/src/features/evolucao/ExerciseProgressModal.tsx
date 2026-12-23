import { TrendingUp, X } from 'lucide-react';
import { useMemo } from 'react';
import type { ExerciseProgressPoint } from '../../domain/qolCalculators';
import { formatWeightKg } from '../../domain/qolCalculators';

interface ExerciseProgressModalProps {
  exerciseName: string;
  points: ExerciseProgressPoint[];
  onClose: () => void;
}

export function ExerciseProgressModal({ exerciseName, points, onClose }: ExerciseProgressModalProps) {
  const chart = useMemo(() => {
    if (points.length < 2) return null;
    const vals = points.map((p) => p.estimated1RmKg);
    const min = Math.min(...vals);
    const max = Math.max(...vals);
    const span = Math.max(1, max - min);
    const w = 300;
    const h = 110;
    const pad = 12;
    const polyline = points
      .map((p, idx) => {
        const x = pad + (idx / (points.length - 1)) * (w - pad * 2);
        const y = h - pad - ((p.estimated1RmKg - min) / span) * (h - pad * 2);
        return `${x.toFixed(1)},${y.toFixed(1)}`;
      })
      .join(' ');
    return { polyline, min, max };
  }, [points]);

  const recentDesc = useMemo(() => [...points].reverse().slice(0, 10), [points]);

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="ex-prog-title">
      <div className="modal-sheet">
        <div className="modal-header">
          <h2 id="ex-prog-title" className="row">
            <TrendingUp size={18} color="var(--primary)" />
            <span>{exerciseName}</span>
          </h2>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Fechar">
            <X size={20} />
          </button>
        </div>

        <div className="modal-body stack-md">
          {chart ? (
            <div className="card stack-sm">
              <div className="row-between">
                <strong className="small">Evolução do 1RM estimado</strong>
                <span className="tiny muted">
                  {formatWeightKg(chart.min)} – {formatWeightKg(chart.max)}
                </span>
              </div>
              <svg viewBox="0 0 300 110" style={{ width: '100%', height: 110, display: 'block' }}>
                <polyline
                  fill="none"
                  stroke="var(--primary)"
                  strokeWidth="3"
                  strokeLinejoin="round"
                  strokeLinecap="round"
                  points={chart.polyline}
                />
              </svg>
              <div className="row-between tiny muted">
                <span>{points[0].dateLabel}</span>
                <span>{points[points.length - 1].dateLabel}</span>
              </div>
            </div>
          ) : (
            <div className="alert-box">
              Faça mais sessões com este exercício para gerar o gráfico de evolução de 1RM.
            </div>
          )}

          <div className="stack-sm">
            <strong className="small">Últimas {recentDesc.length} execução(ões)</strong>
            {recentDesc.map((pt) => (
              <div key={pt.sessionId} className="card row-between">
                <div>
                  <div style={{ fontWeight: 700, fontSize: 14 }}>{pt.dateLabel}</div>
                  <div className="tiny muted">Melhor série: {pt.bestSetSummary}</div>
                </div>
                <span className="badge badge-primary">1RM {formatWeightKg(pt.estimated1RmKg)}</span>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
