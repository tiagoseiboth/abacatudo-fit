import { Save, Star, X } from 'lucide-react';
import { useState } from 'react';
import {
  type ExerciseRecord,
  MUSCLE_GROUP_LABELS,
  TRACKING_TYPE_LABELS,
} from '../../domain/models';
import { ExerciseViewer3D } from './ExerciseViewer3D';

interface ExerciseDetailModalProps {
  exercise: ExerciseRecord;
  onClose: () => void;
  onSaveNotes: (exerciseId: string, notes: string) => Promise<void>;
  onToggleFavorite?: (exerciseId: string) => Promise<void>;
}

export function ExerciseDetailModal({ exercise, onClose, onSaveNotes, onToggleFavorite }: ExerciseDetailModalProps) {
  const [notes, setNotes] = useState(exercise.notes);
  const [saving, setSaving] = useState(false);

  const handleSave = async () => {
    setSaving(true);
    try {
      await onSaveNotes(exercise.id, notes);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="ex-detail-title">
      <div className="modal-sheet modal-fullscreen">
        <div className="modal-header">
          <h2 id="ex-detail-title" style={{ flex: 1, minWidth: 0 }}>{exercise.name}</h2>
          {onToggleFavorite && (
            <button
              type="button"
              className="icon-btn"
              onClick={() => void onToggleFavorite(exercise.id)}
              aria-label={exercise.isFavorite ? 'Remover dos favoritos' : 'Favoritar exercício'}
            >
              <Star
                size={20}
                fill={exercise.isFavorite ? 'var(--dropset)' : 'none'}
                color={exercise.isFavorite ? 'var(--dropset)' : 'var(--text-secondary)'}
              />
            </button>
          )}
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Fechar">
            <X size={22} />
          </button>
        </div>

        <div className="modal-body stack-md">
          <ExerciseViewer3D exercise={exercise} />

          <div className="row-wrap">
            <span className="badge badge-primary">{MUSCLE_GROUP_LABELS[exercise.primaryMuscle]}</span>
            <span className="badge">{exercise.equipment}</span>
            <span className="badge">{TRACKING_TYPE_LABELS[exercise.trackingType]}</span>
            <span className="badge">Descanso {exercise.defaultRestSec}s</span>
          </div>

          {exercise.secondaryMuscles.length > 0 && (
            <div className="small muted">
              <strong>Secundários:</strong>{' '}
              {exercise.secondaryMuscles.map((m) => MUSCLE_GROUP_LABELS[m]).join(', ')}
            </div>
          )}

          <div className="card stack-sm">
            <h3 className="section-title">Execução</h3>
            <p style={{ margin: 0, whiteSpace: 'pre-line', fontSize: 14, lineHeight: 1.5 }}>
              {exercise.instructionsText}
            </p>
          </div>

          {exercise.commonMistakesText && (
            <div className="card stack-sm" style={{ borderColor: 'var(--dropset)' }}>
              <h3 className="section-title">Erros comuns</h3>
              <p style={{ margin: 0, fontSize: 14, lineHeight: 1.45 }}>{exercise.commonMistakesText}</p>
            </div>
          )}

          <div className="card stack-sm">
            <label htmlFor="ex-personal-notes" style={{ fontWeight: 800, fontSize: 15 }}>
              Notas pessoais
            </label>
            <textarea
              id="ex-personal-notes"
              className="textarea"
              placeholder="Ajuste de banco, pegada, cadência..."
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
            />
            <button type="button" className="btn btn-primary btn-sm" disabled={saving} onClick={handleSave}>
              <Save size={16} />
              <span>{saving ? 'Salvando...' : 'Salvar notas'}</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
