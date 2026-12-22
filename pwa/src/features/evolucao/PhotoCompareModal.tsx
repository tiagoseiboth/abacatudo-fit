import { X } from 'lucide-react';
import { BODY_POSE_LABELS, type ProgressPhotoRecord } from '../../domain/models';

interface PhotoCompareModalProps {
  leftPhoto: ProgressPhotoRecord;
  rightPhoto: ProgressPhotoRecord;
  leftUrl: string;
  rightUrl: string;
  onClose: () => void;
}

export function PhotoCompareModal({
  leftPhoto,
  rightPhoto,
  leftUrl,
  rightUrl,
  onClose,
}: PhotoCompareModalProps) {
  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-label="Comparar fotos lado a lado">
      <div className="modal-sheet modal-fullscreen">
        <div className="modal-header">
          <h2>Comparação lado a lado</h2>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Fechar">
            <X size={22} />
          </button>
        </div>
        <div
          className="modal-body"
          style={{
            display: 'grid',
            gridTemplateColumns: '1fr 1fr',
            gap: 8,
            alignContent: 'start',
          }}
        >
          <div className="stack-sm">
            <img
              src={leftUrl}
              alt={`Foto ${leftPhoto.takenDate}`}
              style={{ width: '100%', aspectRatio: '3 / 4', objectFit: 'cover', borderRadius: 12 }}
            />
            <div style={{ textAlign: 'center' }}>
              <div style={{ fontWeight: 700, fontSize: 13 }}>{leftPhoto.takenDate}</div>
              <div className="tiny muted">{BODY_POSE_LABELS[leftPhoto.poseTag]}</div>
            </div>
          </div>
          <div className="stack-sm">
            <img
              src={rightUrl}
              alt={`Foto ${rightPhoto.takenDate}`}
              style={{ width: '100%', aspectRatio: '3 / 4', objectFit: 'cover', borderRadius: 12 }}
            />
            <div style={{ textAlign: 'center' }}>
              <div style={{ fontWeight: 700, fontSize: 13 }}>{rightPhoto.takenDate}</div>
              <div className="tiny muted">{BODY_POSE_LABELS[rightPhoto.poseTag]}</div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
