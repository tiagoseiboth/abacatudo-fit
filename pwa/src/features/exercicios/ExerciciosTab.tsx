import { Box, ChevronRight, Plus, Search, Star } from 'lucide-react';
import { useMemo, useState } from 'react';
import { normalizeSearchText } from '../../domain/calculators';
import {
  type ExerciseRecord,
  type MuscleGroup,
  MUSCLE_GROUP_LABELS,
  MUSCLE_GROUPS,
} from '../../domain/models';
import { CreateCustomExerciseModal } from './CreateCustomExerciseModal';
import { ExerciseDetailModal } from './ExerciseDetailModal';

interface ExerciciosTabProps {
  exercises: ExerciseRecord[];
  onSaveNotes: (exerciseId: string, notes: string) => Promise<void>;
  onCreateCustom: (exercise: ExerciseRecord) => Promise<void>;
  onToggleFavorite: (exerciseId: string) => Promise<void>;
}

export function ExerciciosTab({ exercises, onSaveNotes, onCreateCustom, onToggleFavorite }: ExerciciosTabProps) {
  const [query, setQuery] = useState('');
  const [selectedMuscle, setSelectedMuscle] = useState<MuscleGroup | 'all'>('all');
  const [onlyFavorites, setOnlyFavorites] = useState(false);
  const [selectedEquipment, setSelectedEquipment] = useState<string>('all');
  const [activeExerciseId, setActiveExerciseId] = useState<string | null>(null);
  const [showCreate, setShowCreate] = useState(false);

  const visibleExercises = useMemo(() => exercises.filter((e) => !e.isArchived), [exercises]);
  const favoritesCount = useMemo(() => visibleExercises.filter((e) => e.isFavorite).length, [visibleExercises]);

  const equipmentList = useMemo(() => {
    const set = new Set<string>();
    for (const ex of visibleExercises) {
      if (ex.equipment) set.add(ex.equipment);
    }
    return Array.from(set).sort((a, b) => a.localeCompare(b, 'pt-BR'));
  }, [visibleExercises]);

  const filtered = useMemo(() => {
    const norm = normalizeSearchText(query);
    return visibleExercises
      .filter((ex) => {
        if (onlyFavorites && !ex.isFavorite) return false;
        if (selectedMuscle !== 'all' && ex.primaryMuscle !== selectedMuscle) return false;
        if (selectedEquipment !== 'all' && ex.equipment !== selectedEquipment) return false;
        if (!norm) return true;
        return (
          normalizeSearchText(ex.name).includes(norm) ||
          normalizeSearchText(ex.equipment).includes(norm) ||
          normalizeSearchText(MUSCLE_GROUP_LABELS[ex.primaryMuscle]).includes(norm)
        );
      })
      .sort((a, b) => {
        if (a.isFavorite !== b.isFavorite) return a.isFavorite ? -1 : 1;
        return a.name.localeCompare(b.name, 'pt-BR');
      });
  }, [visibleExercises, query, onlyFavorites, selectedMuscle, selectedEquipment]);

  const activeExercise = useMemo(
    () => (activeExerciseId ? exercises.find((e) => e.id === activeExerciseId) ?? null : null),
    [activeExerciseId, exercises],
  );

  return (
    <div className="stack-md">
      <div className="row">
        <div style={{ position: 'relative', flex: 1 }}>
          <Search
            size={18}
            color="var(--text-secondary)"
            style={{ position: 'absolute', left: 12, top: '50%', transform: 'translateY(-50%)', pointerEvents: 'none' }}
          />
          <input
            type="search"
            className="input"
            placeholder={`Buscar nos ${visibleExercises.length} exercícios...`}
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            style={{ paddingLeft: 38 }}
            aria-label="Buscar exercícios"
          />
        </div>
        <button
          type="button"
          className="btn btn-tonal"
          onClick={() => setShowCreate(true)}
          aria-label="Criar exercício customizado"
        >
          <Plus size={20} />
        </button>
      </div>

      <div className="chip-strip" role="tablist" aria-label="Filtrar por grupo muscular">
        <button
          type="button"
          className={`chip${onlyFavorites ? ' active' : ''}`}
          onClick={() => setOnlyFavorites((v) => !v)}
        >
          <Star size={14} fill={onlyFavorites ? 'currentColor' : 'none'} /> Favoritos ({favoritesCount})
        </button>
        <button
          type="button"
          className={`chip${selectedMuscle === 'all' && !onlyFavorites ? ' active' : ''}`}
          onClick={() => {
            setSelectedMuscle('all');
            setOnlyFavorites(false);
          }}
        >
          Todos ({visibleExercises.length})
        </button>
        {MUSCLE_GROUPS.map((m) => (
          <button
            key={m}
            type="button"
            className={`chip${selectedMuscle === m ? ' active' : ''}`}
            onClick={() => setSelectedMuscle(m)}
          >
            {MUSCLE_GROUP_LABELS[m]}
          </button>
        ))}
      </div>

      <select
        className="select"
        aria-label="Filtrar por equipamento"
        value={selectedEquipment}
        onChange={(e) => setSelectedEquipment(e.target.value)}
      >
        <option value="all">Todos os equipamentos</option>
        {equipmentList.map((eq) => (
          <option key={eq} value={eq}>
            {eq}
          </option>
        ))}
      </select>

      <div className="tiny muted">{filtered.length} exercício(s) encontrado(s) · toque para ver animação 3D</div>

      <div className="stack-sm">
        {filtered.map((ex) => (
          <div key={ex.id} className="card row-between" style={{ padding: '10px 10px 10px 12px' }}>
            <button
              type="button"
              className="row"
              style={{ textAlign: 'left', flex: 1, minWidth: 0 }}
              onClick={() => setActiveExerciseId(ex.id)}
            >
              <div
                style={{
                  width: 40,
                  height: 40,
                  borderRadius: 12,
                  background: 'var(--primary-container)',
                  color: 'var(--on-primary-container)',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  flexShrink: 0,
                }}
              >
                <Box size={20} />
              </div>
              <div style={{ minWidth: 0, flex: 1 }}>
                <div style={{ fontWeight: 700, fontSize: 15, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                  {ex.name}
                </div>
                <div className="tiny muted">
                  {MUSCLE_GROUP_LABELS[ex.primaryMuscle]} · {ex.equipment}
                  {ex.isCustom ? ' · Custom' : ''}
                </div>
              </div>
            </button>
            <div className="row" style={{ gap: 0 }}>
              <button
                type="button"
                className="icon-btn"
                aria-label={ex.isFavorite ? `Desfavoritar ${ex.name}` : `Favoritar ${ex.name}`}
                onClick={() => void onToggleFavorite(ex.id)}
              >
                <Star
                  size={18}
                  fill={ex.isFavorite ? 'var(--dropset)' : 'none'}
                  color={ex.isFavorite ? 'var(--dropset)' : 'var(--text-secondary)'}
                />
              </button>
              <ChevronRight size={18} color="var(--text-secondary)" style={{ flexShrink: 0 }} />
            </div>
          </div>
        ))}
        {filtered.length === 0 && (
          <div className="empty-state">
            <p style={{ margin: 0 }}>Nenhum exercício corresponde aos filtros.</p>
          </div>
        )}
      </div>

      {activeExercise && (
        <ExerciseDetailModal
          exercise={activeExercise}
          onClose={() => setActiveExerciseId(null)}
          onSaveNotes={onSaveNotes}
          onToggleFavorite={onToggleFavorite}
        />
      )}

      {showCreate && (
        <CreateCustomExerciseModal onClose={() => setShowCreate(false)} onCreate={onCreateCustom} />
      )}
    </div>
  );
}
