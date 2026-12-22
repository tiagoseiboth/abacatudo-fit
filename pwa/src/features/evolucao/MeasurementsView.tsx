import { Plus, Scale, Trash2 } from 'lucide-react';
import { useMemo, useState, type FormEvent } from 'react';
import { createUuid, todayLocalDateIso } from '../../domain/calculators';
import type { BodyMeasurementRecord } from '../../domain/models';

interface MeasurementsViewProps {
  measurements: BodyMeasurementRecord[];
  onSave: (record: BodyMeasurementRecord) => Promise<void>;
  onDelete: (id: string) => Promise<void>;
}

export function MeasurementsView({ measurements, onSave, onDelete }: MeasurementsViewProps) {
  const [measuredDate, setMeasuredDate] = useState(todayLocalDateIso());
  const [weightKg, setWeightKg] = useState('');
  const [bodyFatPercent, setBodyFatPercent] = useState('');
  const [waistCm, setWaistCm] = useState('');
  const [chestCm, setChestCm] = useState('');
  const [armCm, setArmCm] = useState('');
  const [thighCm, setThighCm] = useState('');
  const [notes, setNotes] = useState('');
  const [saving, setSaving] = useState(false);

  const sortedDesc = useMemo(
    () => [...measurements].sort((a, b) => b.measuredDate.localeCompare(a.measuredDate) || b.updatedAtEpochMs - a.updatedAtEpochMs),
    [measurements],
  );

  const weightPoints = useMemo(() => {
    const asc = [...measurements]
      .filter((m) => m.weightKg !== null && m.weightKg > 0)
      .sort((a, b) => a.measuredDate.localeCompare(b.measuredDate));
    if (asc.length < 2) return null;
    const vals = asc.map((x) => x.weightKg as number);
    const min = Math.min(...vals);
    const max = Math.max(...vals);
    const span = Math.max(0.5, max - min);
    const w = 300;
    const h = 110;
    const pad = 12;
    const pts = asc.map((item, idx) => {
      const x = pad + (idx / (asc.length - 1)) * (w - pad * 2);
      const y = h - pad - (((item.weightKg as number) - min) / span) * (h - pad * 2);
      return `${x.toFixed(1)},${y.toFixed(1)}`;
    });
    return { pts: pts.join(' '), min, max, first: asc[0].measuredDate, last: asc[asc.length - 1].measuredDate };
  }, [measurements]);

  const toNum = (val: string): number | null => {
    if (!val.trim()) return null;
    const n = Number(val.replace(',', '.'));
    return Number.isFinite(n) ? n : null;
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    const record: BodyMeasurementRecord = {
      id: createUuid('meas'),
      measuredDate,
      weightKg: toNum(weightKg),
      bodyFatPercent: toNum(bodyFatPercent),
      chestCm: toNum(chestCm),
      waistCm: toNum(waistCm),
      hipCm: null,
      armCm: toNum(armCm),
      thighCm: toNum(thighCm),
      calfCm: null,
      notes: notes.trim(),
      updatedAtEpochMs: Date.now(),
    };
    if (
      record.weightKg === null &&
      record.bodyFatPercent === null &&
      record.waistCm === null &&
      record.chestCm === null &&
      record.armCm === null &&
      record.thighCm === null
    ) {
      return;
    }
    setSaving(true);
    try {
      await onSave(record);
      setWeightKg('');
      setBodyFatPercent('');
      setWaistCm('');
      setChestCm('');
      setArmCm('');
      setThighCm('');
      setNotes('');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="stack-md">
      {weightPoints && (
        <div className="card stack-sm">
          <div className="row-between">
            <div className="row">
              <Scale size={18} color="var(--primary)" />
              <h3 className="section-title">Evolução de peso</h3>
            </div>
            <span className="tiny muted">
              {weightPoints.min.toFixed(1)} – {weightPoints.max.toFixed(1)} kg
            </span>
          </div>
          <svg viewBox="0 0 300 110" style={{ width: '100%', height: 110, display: 'block' }} aria-label="Gráfico de peso">
            <polyline
              fill="none"
              stroke="var(--primary)"
              strokeWidth="3"
              strokeLinejoin="round"
              strokeLinecap="round"
              points={weightPoints.pts}
            />
          </svg>
          <div className="row-between tiny muted">
            <span>{weightPoints.first}</span>
            <span>{weightPoints.last}</span>
          </div>
        </div>
      )}

      <form onSubmit={handleSubmit} className="card stack-sm">
        <h3 className="section-title">Registrar medidas</h3>
        <div className="field">
          <label htmlFor="meas-date">Data</label>
          <input
            id="meas-date"
            className="input"
            type="date"
            value={measuredDate}
            onChange={(e) => setMeasuredDate(e.target.value)}
          />
        </div>
        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8 }}>
          <div className="field">
            <label htmlFor="meas-weight">Peso (kg)</label>
            <input id="meas-weight" className="input" inputMode="decimal" value={weightKg} onChange={(e) => setWeightKg(e.target.value)} placeholder="78.5" />
          </div>
          <div className="field">
            <label htmlFor="meas-bf">% Gordura</label>
            <input id="meas-bf" className="input" inputMode="decimal" value={bodyFatPercent} onChange={(e) => setBodyFatPercent(e.target.value)} placeholder="15.0" />
          </div>
          <div className="field">
            <label htmlFor="meas-waist">Cintura (cm)</label>
            <input id="meas-waist" className="input" inputMode="decimal" value={waistCm} onChange={(e) => setWaistCm(e.target.value)} placeholder="82" />
          </div>
          <div className="field">
            <label htmlFor="meas-chest">Peitoral (cm)</label>
            <input id="meas-chest" className="input" inputMode="decimal" value={chestCm} onChange={(e) => setChestCm(e.target.value)} placeholder="100" />
          </div>
          <div className="field">
            <label htmlFor="meas-arm">Braço (cm)</label>
            <input id="meas-arm" className="input" inputMode="decimal" value={armCm} onChange={(e) => setArmCm(e.target.value)} placeholder="37" />
          </div>
          <div className="field">
            <label htmlFor="meas-thigh">Coxa (cm)</label>
            <input id="meas-thigh" className="input" inputMode="decimal" value={thighCm} onChange={(e) => setThighCm(e.target.value)} placeholder="58" />
          </div>
        </div>
        <input className="input" placeholder="Notas (opcional)" value={notes} onChange={(e) => setNotes(e.target.value)} />
        <button type="submit" className="btn btn-primary btn-full" disabled={saving}>
          <Plus size={18} />
          <span>{saving ? 'Salvando...' : 'Salvar medida'}</span>
        </button>
      </form>

      <div className="stack-sm">
        {sortedDesc.map((m) => (
          <div key={m.id} className="card row-between">
            <div>
              <div style={{ fontWeight: 700 }}>{m.measuredDate}</div>
              <div className="tiny muted">
                {[
                  m.weightKg !== null ? `${m.weightKg} kg` : null,
                  m.bodyFatPercent !== null ? `${m.bodyFatPercent}% GC` : null,
                  m.waistCm !== null ? `Cint ${m.waistCm}cm` : null,
                  m.chestCm !== null ? `Peito ${m.chestCm}cm` : null,
                  m.armCm !== null ? `Braço ${m.armCm}cm` : null,
                  m.thighCm !== null ? `Coxa ${m.thighCm}cm` : null,
                ]
                  .filter(Boolean)
                  .join(' · ')}
              </div>
              {m.notes && <div className="tiny muted">{m.notes}</div>}
            </div>
            <button type="button" className="icon-btn" aria-label="Excluir medida" onClick={() => void onDelete(m.id)}>
              <Trash2 size={16} color="var(--failure)" />
            </button>
          </div>
        ))}
      </div>
    </div>
  );
}
