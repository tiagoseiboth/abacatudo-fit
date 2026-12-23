import { ArrowLeftRight, Star, X } from 'lucide-react';
import { useMemo, useState } from 'react';
import { normalizeSearchText } from '../../domain/calculators';
import { type ExerciseRecord, MUSCLE_GROUP_LABELS } from '../../domain/models';
import { rankSwapCandidates } from '../../domain/qolCalculators';

interface SwapExerciseModalProps {
  currentExercise: ExerciseRecord;
  allExercises: ExerciseRecord[];
  onClose: () => void;
  onConfirmSwap: (nextExercise: ExerciseRecord, keepLoads: boolean) => Promise<void>;
}

export function SwapExerciseModal({
  currentExercise,
  allExercises,
  onClose,
  onConfirmSwap,
}: SwapExerciseModalProps) {
  const [query, setQuery] = useState('');
  const [onlySameMuscle, setOnlySameMuscle] = useState(true);
  const [onlyFavorites, setOnlyFavorites] = useState(false);
  const [keepLoads, setKeepLoads] = useState(false);

  const ranked = useMemo(() => {
    const base = rankSwapCandidates(allExercises, currentExercise);
    const norm = normalizeSearchText(query);
    return base.filter((ex) => {
      if (onlySameMuscle && ex.primaryMuscle !== currentExercise.primaryMuscle) return false;
      if (onlyFavorites && !ex.isFavorite) return false;
      if (!norm) return true;
      return (
        normalizeSearchText(ex.name).includes(norm) ||
        normalizeSearchText(ex.equipment).includes(norm)
      );
    });
  }, [allExercises, currentExercise, query, onlySameMuscle, onlyFavorites]);

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="swap-ex-title">
      <div className="modal-sheet modal-fullscreen">
        <div className="modal-header">
          <h2 id="swap-ex-title" className="row">
            <ArrowLeftRight size={18} />
            <span>Trocar exercício</span>
          </h2>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Fechar">
            <X size={20} />
          </button>
        </div>

        <div className="modal-body stack-sm">
          <div className="tiny muted">
            Substituindo <strong>{currentExercise.name}</strong> ({MUSCLE_GROUP_LABELS[currentExercise.primaryMuscle]}) — séries e descanso serão preservados.
          </div>

          <input
            type="search"
            className="input"
            placeholder="Buscar substituto..."
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />

          <div className="chip-strip">
            <button
              type="button"
              className={`chip${onlySameMuscle ? ' active' : ''}`}
              onClick={() => setOnlySameMuscle((v) => !v)}
            >
              Mesmo músculo
            </button>
            <button
              type="button"
              className={`chip${onlyFavorites ? ' active' : ''}`}
              onClick={() => setOnlyFavorites((v) => !v)}
            >
              <Star size={14} /> Favoritos
            </button>
          </div>

          <div className="switch-row" style={{ padding: '4px 0' }}>
            <span className="small">Manter cargas já digitadas</span>
            <button
              type="button"
              role="switch"
              aria-checked={keepLoads}
              className={`switch-toggle${keepLoads ? ' on' : ''}`}
              onClick={() => setKeepLoads((v) => !v)}
            />
          </div>

          {ranked.map((ex) => (
            <button
              key={ex.id}
              type="button"
              className="card row-between"
              style={{ textAlign: 'left', width: '100%' }}
              onClick={() => {
                void onConfirmSwap(ex, keepLoads);
                onClose();
              }}
            >
              <div style={{ minWidth: 0, flex: 1 }}>
                <div style={{ fontWeight: 700, display: 'flex', alignItems: 'center', gap: 6 }}>
                  {ex.isFavorite && <Star size={14} fill="var(--dropset)" color="var(--dropset)" />}
                  <span>{ex.name}</span>
                </div>
                <div className="tiny muted">
                  {MUSCLE_GROUP_LABELS[ex.primaryMuscle]} · {ex.equipment}
                </div>
              </div>
              <ArrowLeftRight size={16} color="var(--primary)" />
            </button>
          ))}
        </div>
      </div>
    </div>
  );
}
