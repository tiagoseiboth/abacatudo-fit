import { useState } from 'react';
import type {
  BodyMeasurementRecord,
  ProgressPhotoRecord,
  SessionExerciseRecord,
  SessionSetRecord,
  WorkoutSessionRecord,
} from '../../domain/models';
import { MeasurementsView } from './MeasurementsView';
import { ProgressPhotosView } from './ProgressPhotosView';
import { SessionHistoryView } from './SessionHistoryView';

interface EvolucaoTabProps {
  sessions: WorkoutSessionRecord[];
  sessionExercises: SessionExerciseRecord[];
  sessionSets: SessionSetRecord[];
  measurements: BodyMeasurementRecord[];
  photos: ProgressPhotoRecord[];
  onDeleteSession: (sessionId: string) => Promise<void>;
  onSaveMeasurement: (record: BodyMeasurementRecord) => Promise<void>;
  onDeleteMeasurement: (id: string) => Promise<void>;
  onAddPhoto: (record: ProgressPhotoRecord, blob: Blob, sha256: string) => Promise<void>;
  onDeletePhoto: (photo: ProgressPhotoRecord) => Promise<void>;
  onToast: (msg: string) => void;
}

type EvolucaoSubTab = 'historico' | 'medidas' | 'fotos';

export function EvolucaoTab(props: EvolucaoTabProps) {
  const [subTab, setSubTab] = useState<EvolucaoSubTab>('historico');

  return (
    <div className="stack-md">
      <div className="segmented" role="tablist" aria-label="Seção de evolução">
        <button
          type="button"
          role="tab"
          aria-selected={subTab === 'historico'}
          className={subTab === 'historico' ? 'active' : ''}
          onClick={() => setSubTab('historico')}
        >
          Histórico & PRs
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={subTab === 'medidas'}
          className={subTab === 'medidas' ? 'active' : ''}
          onClick={() => setSubTab('medidas')}
        >
          Medidas
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={subTab === 'fotos'}
          className={subTab === 'fotos' ? 'active' : ''}
          onClick={() => setSubTab('fotos')}
        >
          Fotos
        </button>
      </div>

      {subTab === 'historico' && (
        <SessionHistoryView
          sessions={props.sessions}
          sessionExercises={props.sessionExercises}
          sessionSets={props.sessionSets}
          onDeleteSession={props.onDeleteSession}
        />
      )}

      {subTab === 'medidas' && (
        <MeasurementsView
          measurements={props.measurements}
          onSave={props.onSaveMeasurement}
          onDelete={props.onDeleteMeasurement}
        />
      )}

      {subTab === 'fotos' && (
        <ProgressPhotosView
          photos={props.photos}
          onAddPhoto={props.onAddPhoto}
          onDeletePhoto={props.onDeletePhoto}
          onToast={props.onToast}
        />
      )}
    </div>
  );
}
