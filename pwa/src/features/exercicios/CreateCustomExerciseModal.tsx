import { X } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { createUuid, normalizeSearchText } from '../../domain/calculators';
import {
  type ExerciseRecord,
  type MuscleGroup,
  MUSCLE_GROUP_LABELS,
  MUSCLE_GROUPS,
  type TrackingType,
  TRACKING_TYPE_LABELS,
} from '../../domain/models';

interface CreateCustomExerciseModalProps {
  onClose: () => void;
  onCreate: (exercise: ExerciseRecord) => Promise<void>;
}

const TRACKING_OPTIONS: TrackingType[] = ['weight_reps', 'bodyweight_reps', 'duration_only', 'duration_distance'];

export function CreateCustomExerciseModal({ onClose, onCreate }: CreateCustomExerciseModalProps) {
  const [name, setName] = useState('');
  const [primaryMuscle, setPrimaryMuscle] = useState<MuscleGroup>('chest');
  const [equipment, setEquipment] = useState('Halteres');
  const [trackingType, setTrackingType] = useState<TrackingType>('weight_reps');
  const [defaultRestSec, setDefaultRestSec] = useState('90');
  const [instructionsText, setInstructionsText] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!name.trim()) {
      setError('Informe o nome do exercício.');
      return;
    }
    setSaving(true);
    try {
      const id = createUuid('custom');
      const slugBase = normalizeSearchText(name).replace(/[^a-z0-9]+/g, '_').replace(/^_|_$/g, '');
      await onCreate({
        id,
        slug: `${slugBase || 'exercicio'}_${id.slice(-6)}`,
        name: name.trim(),
        primaryMuscle,
        secondaryMuscles: [],
        equipment: equipment.trim() || 'Livre',
        trackingType,
        illustrationKey: 'squat',
        viewPairType: 'lateral_front',
        instructionsText: instructionsText.trim() || 'Execução personalizada registrada pelo usuário.',
        commonMistakesText: '',
        defaultRestSec: Math.max(15, Math.min(600, Number.parseInt(defaultRestSec, 10) || 90)),
        externalVideoUrl: null,
        notes: '',
        isCustom: true,
        isFavorite: false,
        isArchived: false,
        updatedAtEpochMs: Date.now(),
      });
      onClose();
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="custom-ex-title">
      <div className="modal-sheet">
        <div className="modal-header">
          <h2 id="custom-ex-title">Novo exercício</h2>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Fechar">
            <X size={20} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="modal-body stack-md">
          <div className="field">
            <label htmlFor="custom-ex-name">Nome</label>
            <input
              id="custom-ex-name"
              className="input"
              placeholder="Ex.: Elevação lateral na polia baixa"
              value={name}
              onChange={(e) => setName(e.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="custom-ex-muscle">Grupo muscular principal</label>
            <select
              id="custom-ex-muscle"
              className="select"
              value={primaryMuscle}
              onChange={(e) => setPrimaryMuscle(e.target.value as MuscleGroup)}
            >
              {MUSCLE_GROUPS.map((m) => (
                <option key={m} value={m}>
                  {MUSCLE_GROUP_LABELS[m]}
                </option>
              ))}
            </select>
          </div>

          <div className="field">
            <label htmlFor="custom-ex-equip">Equipamento</label>
            <input
              id="custom-ex-equip"
              className="input"
              value={equipment}
              onChange={(e) => setEquipment(e.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="custom-ex-tracking">Tipo de registro</label>
            <select
              id="custom-ex-tracking"
              className="select"
              value={trackingType}
              onChange={(e) => setTrackingType(e.target.value as TrackingType)}
            >
              {TRACKING_OPTIONS.map((t) => (
                <option key={t} value={t}>
                  {TRACKING_TYPE_LABELS[t]}
                </option>
              ))}
            </select>
          </div>

          <div className="field">
            <label htmlFor="custom-ex-rest">Descanso padrão (s)</label>
            <input
              id="custom-ex-rest"
              className="input"
              type="number"
              inputMode="numeric"
              min={15}
              max={600}
              value={defaultRestSec}
              onChange={(e) => setDefaultRestSec(e.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="custom-ex-instr">Instruções (opcional)</label>
            <textarea
              id="custom-ex-instr"
              className="textarea"
              value={instructionsText}
              onChange={(e) => setInstructionsText(e.target.value)}
            />
          </div>

          {error && <div className="alert-box error">{error}</div>}

          <button type="submit" className="btn btn-primary btn-full" disabled={saving}>
            {saving ? 'Salvando...' : 'Criar exercício'}
          </button>
        </form>
      </div>
    </div>
  );
}
