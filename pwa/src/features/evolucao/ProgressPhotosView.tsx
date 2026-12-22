import { Camera, Columns2, CheckSquare, Square } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import { db } from '../../data/db';
import { createUuid, todayLocalDateIso } from '../../domain/calculators';
import { compressImageToJpeg } from '../../domain/imageCompressor';
import { BODY_POSE_LABELS, type BodyPoseTag, type ProgressPhotoRecord } from '../../domain/models';
import { PhotoCompareModal } from './PhotoCompareModal';
import { PhotoFullscreenModal } from './PhotoFullscreenModal';

interface ProgressPhotosViewProps {
  photos: ProgressPhotoRecord[];
  onAddPhoto: (record: ProgressPhotoRecord, blob: Blob, sha256: string) => Promise<void>;
  onDeletePhoto: (photo: ProgressPhotoRecord) => Promise<void>;
  onToast: (msg: string) => void;
}

const POSE_OPTIONS: BodyPoseTag[] = ['front', 'side', 'back', 'other'];

export function ProgressPhotosView({ photos, onAddPhoto, onDeletePhoto, onToast }: ProgressPhotosViewProps) {
  const [poseFilter, setPoseFilter] = useState<BodyPoseTag | 'all'>('all');
  const [uploadPose, setUploadPose] = useState<BodyPoseTag>('front');
  const [uploading, setUploading] = useState(false);
  const [objectUrls, setObjectUrls] = useState<Record<string, string>>({});
  const [compareMode, setCompareMode] = useState(false);
  const [selectedIds, setSelectedIds] = useState<string[]>([]);
  const [fullscreenPhoto, setFullscreenPhoto] = useState<ProgressPhotoRecord | null>(null);
  const [showCompare, setShowCompare] = useState(false);

  const sortedPhotos = useMemo(
    () =>
      [...photos]
        .filter((p) => (poseFilter === 'all' ? true : p.poseTag === poseFilter))
        .sort((a, b) => b.takenDate.localeCompare(a.takenDate) || b.createdAtEpochMs - a.createdAtEpochMs),
    [photos, poseFilter],
  );

  useEffect(() => {
    let active = true;
    const created: string[] = [];

    const load = async () => {
      const next: Record<string, string> = {};
      for (const p of photos) {
        const blobRec = await db.mediaBlobs.get(p.relativePath);
        if (blobRec) {
          const url = URL.createObjectURL(blobRec.blob);
          created.push(url);
          next[p.id] = url;
        }
      }
      if (active) setObjectUrls(next);
      else created.forEach((u) => URL.revokeObjectURL(u));
    };
    void load();

    return () => {
      active = false;
      created.forEach((u) => URL.revokeObjectURL(u));
    };
  }, [photos]);

  const handleFile = async (file: File) => {
    setUploading(true);
    try {
      const compressed = await compressImageToJpeg(file);
      const id = createUuid('prog');
      const relativePath = `progress/${id}.jpg`;
      await onAddPhoto(
        {
          id,
          takenDate: todayLocalDateIso(),
          poseTag: uploadPose,
          relativePath,
          notes: '',
          createdAtEpochMs: Date.now(),
        },
        compressed.blob,
        compressed.sha256,
      );
      onToast('Foto de progresso salva (JPEG comprimido).');
    } catch (err) {
      onToast(err instanceof Error ? err.message : 'Falha ao salvar foto.');
    } finally {
      setUploading(false);
    }
  };

  const toggleSelect = (id: string) => {
    setSelectedIds((prev) => {
      if (prev.includes(id)) return prev.filter((x) => x !== id);
      if (prev.length >= 2) return [prev[1], id];
      return [...prev, id];
    });
  };

  const leftPhoto = selectedIds[0] ? photos.find((p) => p.id === selectedIds[0]) : undefined;
  const rightPhoto = selectedIds[1] ? photos.find((p) => p.id === selectedIds[1]) : undefined;

  return (
    <div className="stack-md">
      <div className="card stack-sm">
        <div className="row-between">
          <span style={{ fontWeight: 800 }}>Nova foto</span>
          <select
            className="select"
            aria-label="Pose da foto"
            value={uploadPose}
            onChange={(e) => setUploadPose(e.target.value as BodyPoseTag)}
            style={{ width: 'auto', minWidth: 120 }}
          >
            {POSE_OPTIONS.map((p) => (
              <option key={p} value={p}>
                {BODY_POSE_LABELS[p]}
              </option>
            ))}
          </select>
        </div>
        <div className="row">
          <label className="btn btn-primary btn-sm" style={{ flex: 1, cursor: 'pointer' }}>
            <Camera size={16} />
            <span>{uploading ? 'Processando...' : 'Adicionar foto'}</span>
            <input
              type="file"
              accept="image/*"
              style={{ display: 'none' }}
              onChange={(e) => {
                const f = e.target.files?.[0];
                if (f) void handleFile(f);
                e.target.value = '';
              }}
            />
          </label>
          <button
            type="button"
            className={`btn btn-sm ${compareMode ? 'btn-tonal' : 'btn-outline'}`}
            onClick={() => {
              setCompareMode((v) => !v);
              setSelectedIds([]);
            }}
          >
            <Columns2 size={16} />
            <span>{compareMode ? 'Cancelar' : 'Comparar'}</span>
          </button>
        </div>
      </div>

      {compareMode && selectedIds.length === 2 && (
        <button type="button" className="btn btn-primary btn-full" onClick={() => setShowCompare(true)}>
          <Columns2 size={18} />
          <span>Abrir comparação lado a lado</span>
        </button>
      )}

      <div className="chip-strip">
        <button type="button" className={`chip${poseFilter === 'all' ? ' active' : ''}`} onClick={() => setPoseFilter('all')}>
          Todas ({photos.length})
        </button>
        {POSE_OPTIONS.map((p) => (
          <button
            key={p}
            type="button"
            className={`chip${poseFilter === p ? ' active' : ''}`}
            onClick={() => setPoseFilter(p)}
          >
            {BODY_POSE_LABELS[p]}
          </button>
        ))}
      </div>

      {sortedPhotos.length === 0 ? (
        <div className="card empty-state">
          <p style={{ margin: 0 }}>Nenhuma foto registrada. Toque em qualquer foto para abrir em tela cheia.</p>
        </div>
      ) : (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: 10 }}>
          {sortedPhotos.map((photo) => {
            const url = objectUrls[photo.id];
            const isSel = selectedIds.includes(photo.id);
            return (
              <button
                key={photo.id}
                type="button"
                className="card"
                style={{
                  padding: 6,
                  textAlign: 'left',
                  borderColor: isSel ? 'var(--primary)' : 'var(--border)',
                  borderWidth: isSel ? 2 : 1,
                }}
                onClick={() => {
                  if (compareMode) toggleSelect(photo.id);
                  else if (url) setFullscreenPhoto(photo);
                }}
              >
                <div style={{ position: 'relative' }}>
                  {url ? (
                    <img
                      src={url}
                      alt={`Progresso ${photo.takenDate}`}
                      style={{ width: '100%', aspectRatio: '3 / 4', objectFit: 'cover', borderRadius: 12, display: 'block' }}
                    />
                  ) : (
                    <div
                      style={{
                        width: '100%',
                        aspectRatio: '3 / 4',
                        borderRadius: 12,
                        background: 'var(--surface-high)',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        fontSize: 12,
                      }}
                      className="muted"
                    >
                      Sem mídia local
                    </div>
                  )}
                  {compareMode && (
                    <span
                      style={{
                        position: 'absolute',
                        top: 8,
                        right: 8,
                        background: 'rgba(0,0,0,0.55)',
                        color: '#fff',
                        borderRadius: 8,
                        padding: 4,
                        display: 'inline-flex',
                      }}
                    >
                      {isSel ? <CheckSquare size={18} /> : <Square size={18} />}
                    </span>
                  )}
                </div>
                <div style={{ padding: '6px 4px 2px' }}>
                  <div style={{ fontWeight: 700, fontSize: 13 }}>{photo.takenDate}</div>
                  <div className="tiny muted">{BODY_POSE_LABELS[photo.poseTag]}</div>
                </div>
              </button>
            );
          })}
        </div>
      )}

      {fullscreenPhoto && objectUrls[fullscreenPhoto.id] && (
        <PhotoFullscreenModal
          photo={fullscreenPhoto}
          imageUrl={objectUrls[fullscreenPhoto.id]}
          onClose={() => setFullscreenPhoto(null)}
          onDelete={onDeletePhoto}
        />
      )}

      {showCompare && leftPhoto && rightPhoto && objectUrls[leftPhoto.id] && objectUrls[rightPhoto.id] && (
        <PhotoCompareModal
          leftPhoto={leftPhoto}
          rightPhoto={rightPhoto}
          leftUrl={objectUrls[leftPhoto.id]}
          rightUrl={objectUrls[rightPhoto.id]}
          onClose={() => setShowCompare(false)}
        />
      )}
    </div>
  );
}
