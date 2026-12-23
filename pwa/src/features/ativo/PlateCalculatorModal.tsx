import { X } from 'lucide-react';
import { useMemo, useState } from 'react';
import { computeBarbellPlates, formatWeightKg } from '../../domain/qolCalculators';

interface PlateCalculatorModalProps {
  initialTargetKg: number;
  onClose: () => void;
}

const BAR_PRESETS = [20, 15, 12, 10, 0];

function plateHeight(kg: number): number {
  if (kg >= 25) return 54;
  if (kg >= 20) return 48;
  if (kg >= 15) return 44;
  if (kg >= 10) return 38;
  if (kg >= 5) return 32;
  return 26;
}

export function PlateCalculatorModal({ initialTargetKg, onClose }: PlateCalculatorModalProps) {
  const [targetDraft, setTargetDraft] = useState(initialTargetKg > 0 ? String(initialTargetKg) : '60');
  const [barKg, setBarKg] = useState(20);

  const targetKg = Number(targetDraft.replace(',', '.')) || 0;
  const breakdown = useMemo(() => computeBarbellPlates(targetKg, barKg), [targetKg, barKg]);

  const groupedSummary = useMemo(() => {
    const counts = new Map<number, number>();
    for (const p of breakdown.perSidePlatesKg) {
      counts.set(p, (counts.get(p) ?? 0) + 1);
    }
    return Array.from(counts.entries())
      .map(([kg, qty]) => `${qty}× ${formatWeightKg(kg)}`)
      .join(' + ');
  }, [breakdown.perSidePlatesKg]);

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="plate-calc-title">
      <div className="modal-sheet">
        <div className="modal-header">
          <h2 id="plate-calc-title">Calculadora de anilhas</h2>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Fechar">
            <X size={20} />
          </button>
        </div>

        <div className="modal-body stack-md">
          <div className="field">
            <label htmlFor="plate-target">Peso total desejado (kg)</label>
            <input
              id="plate-target"
              className="input"
              type="number"
              inputMode="decimal"
              step="0.5"
              value={targetDraft}
              onChange={(e) => setTargetDraft(e.target.value)}
            />
          </div>

          <div className="field">
            <label>Peso da barra</label>
            <div className="chip-strip">
              {BAR_PRESETS.map((b) => (
                <button
                  key={b}
                  type="button"
                  className={`chip${barKg === b ? ' active' : ''}`}
                  onClick={() => setBarKg(b)}
                >
                  {b === 0 ? 'Sem barra' : `${b} kg`}
                </button>
              ))}
            </div>
          </div>

          <div
            className="card"
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              minHeight: 86,
              gap: 3,
              overflowX: 'auto',
            }}
          >
            {[...breakdown.perSidePlatesKg]
              .reverse()
              .slice(0, 7)
              .map((p, idx) => (
                <div
                  key={`l-${idx}`}
                  style={{
                    width: 14,
                    height: plateHeight(p),
                    borderRadius: 4,
                    background: 'var(--primary)',
                    color: 'var(--on-primary)',
                    fontSize: 9,
                    fontWeight: 800,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                  }}
                >
                  {p >= 10 ? p : ''}
                </div>
              ))}
            <div
              style={{
                width: 68,
                height: 10,
                borderRadius: 5,
                background: 'var(--text-secondary)',
                flexShrink: 0,
              }}
            />
            {breakdown.perSidePlatesKg.slice(0, 7).map((p, idx) => (
              <div
                key={`r-${idx}`}
                style={{
                  width: 14,
                  height: plateHeight(p),
                  borderRadius: 4,
                  background: 'var(--primary)',
                  color: 'var(--on-primary)',
                  fontSize: 9,
                  fontWeight: 800,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                }}
              >
                {p >= 10 ? p : ''}
              </div>
            ))}
          </div>

          <div className="alert-box">
            <strong>Por lado:</strong>{' '}
            {breakdown.perSidePlatesKg.length === 0 ? 'Apenas a barra' : groupedSummary}
            <br />
            <strong>Total montado:</strong> {formatWeightKg(breakdown.achievedWeightKg)}
            {breakdown.remainderKg > 0.01 && (
              <>
                <br />
                <span style={{ color: 'var(--dropset)' }}>
                  Diferença restante: {formatWeightKg(breakdown.remainderKg)}
                </span>
              </>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
