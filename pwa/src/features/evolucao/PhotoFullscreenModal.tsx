import { Trash2, X } from 'lucide-react';
import { BODY_POSE_LABELS, type ProgressPhotoRecord } from '../../domain/models';

interface PhotoFullscreenModalProps {
  photo: ProgressPhotoRecord;
  imageUrl: string;
  onClose: () => void;
  onDelete: (photo: ProgressPhotoRecord) => Promise<void>;
}

export function PhotoFullscreenModal({ photo, imageUrl, onClose, onDelete }: PhotoFullscreenModalProps) {
  return (
    <div
      style={{
        position: 'fixed',
        inset: 0,
        zIndex: 80,
        background: '#000',
        color: '#fff',
        display: 'flex',
        flexDirection: 'column',
        paddingTop: 'var(--safe-top)',
        paddingBottom: 'var(--safe-bottom)',
      }}
      role="dialog"
      aria-modal="true"
      aria-label="Foto de progresso em tela cheia"
    >
      <div className="row-between" style={{ padding: '10px 14px' }}>
        <div>
          <div style={{ fontWeight: 800 }}>
            {photo.takenDate} · {BODY_POSE_LABELS[photo.poseTag]}
          </div>
          {photo.notes && <div className="tiny" style={{ color: 'rgba(255,255,255,0.75)' }}>{photo.notes}</div>}
        </div>
        <div className="row" style={{ gap: 4 }}>
          <button
            type="button"
            className="icon-btn"
            style={{ color: '#ff7b70' }}
            aria-label="Excluir foto"
            onClick={() => {
              if (window.confirm('Excluir esta foto de progresso?')) {
                void onDelete(photo).then(onClose);
              }
            }}
          >
            <Trash2 size={20} />
          </button>
          <button type="button" className="icon-btn" style={{ color: '#fff' }} aria-label="Fechar" onClick={onClose}>
            <X size={24} />
          </button>
        </div>
      </div>

      <div
        style={{
          flex: 1,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          overflow: 'auto',
          padding: 8,
        }}
      >
        <img
          src={imageUrl}
          alt={`Progresso ${photo.takenDate} ${BODY_POSE_LABELS[photo.poseTag]}`}
          style={{ maxWidth: '100%', maxHeight: '100%', objectFit: 'contain', borderRadius: 8 }}
        />
      </div>
    </div>
  );
}
