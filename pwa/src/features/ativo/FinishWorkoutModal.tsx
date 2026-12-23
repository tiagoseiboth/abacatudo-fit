import { Camera, Check, X } from 'lucide-react';
import { useEffect, useState } from 'react';
import type { GroupDto, SupabaseSocialClient } from '../../data/remote/supabaseSocialClient';
import { computeSessionVolumeKg, formatDurationHuman } from '../../domain/calculators';
import { compressImageToJpeg } from '../../domain/imageCompressor';
import type { SessionSetRecord, WorkoutSessionRecord } from '../../domain/models';

export interface FinishWorkoutPayload {
  notes: string;
  updateSourceTemplate: boolean;
  publishCheckin: boolean;
  caption: string;
  selectedGroupIds: string[];
  photoBlob: Blob | null;
  photoSha256: string | null;
}

interface FinishWorkoutModalProps {
  session: WorkoutSessionRecord;
  sets: SessionSetRecord[];
  socialClient: SupabaseSocialClient;
  hasSourceTemplateChanges?: boolean;
  onCancel: () => void;
  onConfirmFinish: (payload: FinishWorkoutPayload) => Promise<void>;
}

export function FinishWorkoutModal({
  session,
  sets,
  socialClient,
  hasSourceTemplateChanges = false,
  onCancel,
  onConfirmFinish,
}: FinishWorkoutModalProps) {
  const [notes, setNotes] = useState(session.notes);
  const [updateSourceTemplate, setUpdateSourceTemplate] = useState(false);
  const [publishCheckin, setPublishCheckin] = useState(false);
  const [caption, setCaption] = useState(session.title);
  const [groups, setGroups] = useState<GroupDto[]>([]);
  const [selectedGroupIds, setSelectedGroupIds] = useState<string[]>([]);
  const [photoBlob, setPhotoBlob] = useState<Blob | null>(null);
  const [photoSha256, setPhotoSha256] = useState<string | null>(null);
  const [photoPreviewUrl, setPhotoPreviewUrl] = useState<string | null>(null);
  const [loadingGroups, setLoadingGroups] = useState(false);
  const [compressing, setCompressing] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const completedSets = sets.filter((s) => s.isCompleted);
  const totalVolume = computeSessionVolumeKg(sets);
  const durationSec = Math.max(60, Math.floor((Date.now() - session.startedAtEpochMs) / 1000));

  useEffect(() => {
    if (!publishCheckin || groups.length > 0) return;
    setLoadingGroups(true);
    void socialClient
      .fetchGroupsMinimal()
      .then((res) => {
        if (res.ok) {
          setGroups(res.data);
          setSelectedGroupIds(res.data.map((g) => g.id));
        }
      })
      .finally(() => setLoadingGroups(false));
  }, [publishCheckin, groups.length, socialClient]);

  useEffect(() => {
    return () => {
      if (photoPreviewUrl) URL.revokeObjectURL(photoPreviewUrl);
    };
  }, [photoPreviewUrl]);

  const handlePhotoSelect = async (file: File) => {
    setError(null);
    setCompressing(true);
    try {
      const compressed = await compressImageToJpeg(file);
      if (photoPreviewUrl) URL.revokeObjectURL(photoPreviewUrl);
      setPhotoBlob(compressed.blob);
      setPhotoSha256(compressed.sha256);
      setPhotoPreviewUrl(URL.createObjectURL(compressed.blob));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Erro ao processar foto.');
    } finally {
      setCompressing(false);
    }
  };

  const toggleGroup = (id: string) => {
    setSelectedGroupIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  };

  const handleFinish = async () => {
    setError(null);
    if (publishCheckin && !photoBlob) {
      setError('Adicione uma foto para publicar o check-in ou desative o check-in.');
      return;
    }
    setSubmitting(true);
    try {
      await onConfirmFinish({
        notes,
        updateSourceTemplate,
        publishCheckin,
        caption,
        selectedGroupIds,
        photoBlob,
        photoSha256,
      });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="finish-wo-title">
      <div className="modal-sheet">
        <div className="modal-header">
          <h2 id="finish-wo-title">Concluir treino</h2>
          <button type="button" className="icon-btn" onClick={onCancel} aria-label="Voltar">
            <X size={20} />
          </button>
        </div>

        <div className="modal-body stack-md">
          <div className="stat-grid">
            <div className="stat-card">
              <div className="stat-value">{formatDurationHuman(durationSec)}</div>
              <div className="stat-label">Duração</div>
            </div>
            <div className="stat-card">
              <div className="stat-value">{completedSets.length}</div>
              <div className="stat-label">Séries concluídas</div>
            </div>
          </div>

          <div className="stat-card">
            <div className="stat-value">{totalVolume.toLocaleString('pt-BR')} kg</div>
            <div className="stat-label">Volume total (séries válidas)</div>
          </div>

          <div className="field">
            <label htmlFor="finish-notes">Observações do treino</label>
            <textarea
              id="finish-notes"
              className="textarea"
              placeholder="Como se sentiu hoje?"
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
            />
          </div>

          {hasSourceTemplateChanges && (
            <label className="card row" style={{ cursor: 'pointer', gap: 10 }}>
              <input
                type="checkbox"
                checked={updateSourceTemplate}
                onChange={(e) => setUpdateSourceTemplate(e.target.checked)}
                style={{ width: 20, height: 20, accentColor: 'var(--primary)' }}
              />
              <div>
                <div style={{ fontWeight: 700, fontSize: 14 }}>Atualizar ficha com essas alterações</div>
                <div className="tiny muted">Salva os exercícios e séries atuais de volta na ficha de origem.</div>
              </div>
            </label>
          )}

          <div className="card stack-sm">
            <div className="switch-row" style={{ borderBottom: 'none', padding: 0 }}>
              <div>
                <div style={{ fontWeight: 700, fontSize: 15 }}>Publicar check-in nos grupos</div>
                <div className="tiny muted">Se estiver sem internet, será enviado automaticamente depois</div>
              </div>
              <button
                type="button"
                role="switch"
                aria-checked={publishCheckin}
                className={`switch-toggle${publishCheckin ? ' on' : ''}`}
                onClick={() => setPublishCheckin((v) => !v)}
              />
            </div>

            {publishCheckin && (
              <div className="stack-sm">
                <label className="btn btn-tonal btn-sm btn-full" style={{ cursor: 'pointer' }}>
                  <Camera size={16} />
                  <span>{compressing ? 'Comprimindo foto...' : photoBlob ? 'Trocar foto do check-in' : 'Tirar ou escolher foto'}</span>
                  <input
                    type="file"
                    accept="image/*"
                    style={{ display: 'none' }}
                    onChange={(e) => {
                      const f = e.target.files?.[0];
                      if (f) void handlePhotoSelect(f);
                      e.target.value = '';
                    }}
                  />
                </label>

                {photoPreviewUrl && (
                  <img
                    src={photoPreviewUrl}
                    alt="Prévia do check-in"
                    style={{ width: '100%', maxHeight: 220, objectFit: 'cover', borderRadius: 12 }}
                  />
                )}

                <div className="field">
                  <label htmlFor="checkin-caption">Legenda</label>
                  <input
                    id="checkin-caption"
                    className="input"
                    value={caption}
                    onChange={(e) => setCaption(e.target.value)}
                  />
                </div>

                {loadingGroups ? (
                  <p className="tiny muted" style={{ margin: 0 }}>Carregando grupos...</p>
                ) : groups.length > 0 ? (
                  <div className="row-wrap">
                    {groups.map((g) => (
                      <button
                        key={g.id}
                        type="button"
                        className={`chip${selectedGroupIds.includes(g.id) ? ' active' : ''}`}
                        onClick={() => toggleGroup(g.id)}
                      >
                        {g.name}
                      </button>
                    ))}
                  </div>
                ) : (
                  <p className="tiny muted" style={{ margin: 0 }}>
                    Nenhum grupo carregado (verifique sua conexão ou entre em um grupo na aba Amigos).
                  </p>
                )}
              </div>
            )}
          </div>

          {error && <div className="alert-box error">{error}</div>}
        </div>

        <div className="modal-footer">
          <button
            type="button"
            className="btn btn-primary btn-full"
            disabled={submitting || compressing}
            onClick={() => void handleFinish()}
          >
            <Check size={18} />
            <span>{submitting ? 'Salvando treino...' : 'Finalizar e salvar'}</span>
          </button>
        </div>
      </div>
    </div>
  );
}
