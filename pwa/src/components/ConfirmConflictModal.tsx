import { AlertTriangle, CloudDownload, CloudUpload, X } from 'lucide-react';
import type { RemoteBackupMetadata } from '../data/remote/backupContract';
import { formatBytes } from '../domain/calculators';

interface ConfirmConflictModalProps {
  remote: RemoteBackupMetadata;
  reason: 'remote_changed' | 'local_empty';
  busy: boolean;
  onRestoreRemote: () => void;
  onOverwriteRemote: () => void;
  onCancel: () => void;
}

export function ConfirmConflictModal({
  remote,
  reason,
  busy,
  onRestoreRemote,
  onOverwriteRemote,
  onCancel,
}: ConfirmConflictModalProps) {
  const formattedDate = remote.updatedAtIso
    ? new Date(remote.updatedAtIso).toLocaleString('pt-BR')
    : 'data desconhecida';

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="conflict-title">
      <div className="modal-sheet">
        <div className="modal-header">
          <h2 id="conflict-title" className="row">
            <AlertTriangle size={18} color="var(--dropset)" />
            <span>{reason === 'local_empty' ? 'Backup encontrado na nuvem' : 'Versão mais recente na nuvem'}</span>
          </h2>
          <button type="button" className="icon-btn" onClick={onCancel} aria-label="Fechar">
            <X size={20} />
          </button>
        </div>

        <div className="modal-body stack-md">
          <p style={{ margin: 0, fontSize: 14, lineHeight: 1.45 }}>
            {reason === 'local_empty'
              ? 'Este aparelho está sem treinos locais, mas encontramos um backup salvo na sua conta (por exemplo, vindo do Android ou antes de reinstalar a PWA).'
              : 'O backup no Supabase mudou desde a última sincronização deste iPhone (talvez você tenha treinado no Android). Escolha qual versão deseja manter.'}
          </p>

          <div className="stat-grid">
            <div className="stat-card">
              <div className="stat-value">{remote.sessionsCount}</div>
              <div className="stat-label">Treinos na nuvem</div>
            </div>
            <div className="stat-card">
              <div className="stat-value">{remote.mediaCount}</div>
              <div className="stat-label">Fotos/mídias</div>
            </div>
          </div>

          <div className="alert-box">
            <strong>Última atualização:</strong> {formattedDate}
            <br />
            <strong>Tamanho total:</strong> {formatBytes(remote.totalBytes)}
          </div>
        </div>

        <div className="modal-footer stack-sm">
          <button type="button" className="btn btn-primary btn-full" disabled={busy} onClick={onRestoreRemote}>
            <CloudDownload size={18} />
            <span>{busy ? 'Sincronizando...' : 'Restaurar da nuvem'}</span>
          </button>
          <button type="button" className="btn btn-outline btn-full" disabled={busy} onClick={onOverwriteRemote}>
            <CloudUpload size={18} />
            <span>Sobrescrever nuvem com este aparelho</span>
          </button>
        </div>
      </div>
    </div>
  );
}
