import { ArrowLeft, CheckCircle2, Cloud, CloudDownload, CloudUpload, RefreshCw, ShieldCheck } from 'lucide-react';
import { useEffect, useState } from 'react';
import type { RemoteBackupMetadata } from '../../data/remote/backupContract';
import type { BackupSyncOutcome, CloudBackupCoordinator, RestoreOutcome } from '../../data/remote/cloudBackupCoordinator';
import { formatBytes } from '../../domain/calculators';
import type { AppPreferencesRecord } from '../../domain/models';

interface CloudBackupSubscreenProps {
  userId: string;
  prefs: AppPreferencesRecord;
  coordinator: CloudBackupCoordinator;
  onBack: () => void;
  onConflict: (remote: RemoteBackupMetadata, reason: 'remote_changed' | 'local_empty') => void;
  onDataRestored: () => Promise<void>;
  onToast: (message: string) => void;
}

export function CloudBackupSubscreen({
  userId,
  prefs,
  coordinator,
  onBack,
  onConflict,
  onDataRestored,
  onToast,
}: CloudBackupSubscreenProps) {
  const [remote, setRemote] = useState<RemoteBackupMetadata | null>(null);
  const [loadingStatus, setLoadingStatus] = useState(true);
  const [busy, setBusy] = useState(false);
  const [statusError, setStatusError] = useState<string | null>(null);

  const loadStatus = async () => {
    setLoadingStatus(true);
    setStatusError(null);
    try {
      const res = await coordinator.checkRemoteStatus(userId);
      setRemote(res.remote);
      if (res.error) setStatusError(res.error);
    } finally {
      setLoadingStatus(false);
    }
  };

  useEffect(() => {
    void loadStatus();
  }, [userId]);

  const handleBackupNow = async () => {
    setBusy(true);
    setStatusError(null);
    try {
      const outcome: BackupSyncOutcome = await coordinator.backupNow(userId);
      if (outcome.status === 'synced') {
        onToast(`Backup enviado! (${outcome.uploadedMediaCount} mídia(s) nova(s))`);
        await loadStatus();
      } else if (outcome.status === 'conflict') {
        onConflict(outcome.remote, outcome.reason);
      } else {
        setStatusError(outcome.message);
      }
    } finally {
      setBusy(false);
    }
  };

  const handleRestore = async () => {
    if (!window.confirm('Restaurar da nuvem substituirá os dados locais deste aparelho pela versão salva no Supabase. Continuar?')) {
      return;
    }
    setBusy(true);
    setStatusError(null);
    try {
      const outcome: RestoreOutcome = await coordinator.restoreFromCloud(userId);
      if (outcome.status === 'restored') {
        await onDataRestored();
        onToast(`Backup restaurado (${outcome.manifest.sessionsCount} treinos, ${outcome.downloadedMediaCount} mídia(s)).`);
        await loadStatus();
      } else if (outcome.status === 'no_backup') {
        setStatusError('Nenhum backup encontrado na nuvem para esta conta.');
      } else {
        setStatusError(outcome.message);
      }
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="stack-md">
      <div className="row">
        <button type="button" className="icon-btn" onClick={onBack} aria-label="Voltar para Perfil">
          <ArrowLeft size={20} />
        </button>
        <h2 className="section-title">Backup em nuvem</h2>
      </div>

      <div className="card stack-md">
        <div className="row-between">
          <div className="row">
            <ShieldCheck size={20} color="var(--primary)" />
            <div>
              <div style={{ fontWeight: 800 }}>Proteção permanente ativa</div>
              <div className="tiny muted">Compatível com o backup do Android (bucket fit-user-backups)</div>
            </div>
          </div>
          <span className="badge badge-primary">Sempre ativo</span>
        </div>

        <div className="stack-sm">
          <div className="row">
            <CheckCircle2 size={16} color="var(--primary)" />
            <span className="small">Treinos, séries, fichas e exercícios customizados</span>
          </div>
          <div className="row">
            <CheckCircle2 size={16} color="var(--primary)" />
            <span className="small">Fotos e registros de check-in</span>
          </div>
          <div className="row">
            <CheckCircle2 size={16} color="var(--primary)" />
            <span className="small">Evolução corporal, medidas e fotos de progresso</span>
          </div>
        </div>

        <p className="tiny muted" style={{ margin: 0 }}>
          O backup em nuvem permanece sempre ativado para proteger seus dados caso o Safari limpe o cache local ou você troque de aparelho. Mídias são deduplicadas por SHA-256.
        </p>
      </div>

      <div className="card stack-md">
        <div className="row-between">
          <div className="row">
            <Cloud size={18} color="var(--primary)" />
            <span style={{ fontWeight: 700 }}>Status remoto</span>
          </div>
          <button type="button" className="icon-btn" onClick={loadStatus} disabled={loadingStatus || busy} aria-label="Atualizar status">
            <RefreshCw size={18} />
          </button>
        </div>

        {loadingStatus ? (
          <p className="small muted" style={{ margin: 0 }}>Consultando backup no Supabase...</p>
        ) : remote ? (
          <>
            <div className="stat-grid">
              <div className="stat-card">
                <div className="stat-value">{remote.sessionsCount}</div>
                <div className="stat-label">Treinos salvos</div>
              </div>
              <div className="stat-card">
                <div className="stat-value">{remote.mediaCount}</div>
                <div className="stat-label">Mídias na nuvem</div>
              </div>
            </div>
            <div className="alert-box">
              <strong>Último envio na nuvem:</strong>{' '}
              {remote.updatedAtIso ? new Date(remote.updatedAtIso).toLocaleString('pt-BR') : '—'}
              <br />
              <strong>Tamanho remoto:</strong> {formatBytes(remote.totalBytes)}
              <br />
              <strong>Último sync deste aparelho:</strong>{' '}
              {prefs.lastSyncedAtIso ? new Date(prefs.lastSyncedAtIso).toLocaleString('pt-BR') : 'Ainda não sincronizado'}
            </div>
          </>
        ) : (
          <p className="small muted" style={{ margin: 0 }}>
            Nenhum backup remoto registrado ainda para esta conta.
          </p>
        )}

        {statusError && (
          <div className="alert-box error" role="alert">
            {statusError}
          </div>
        )}

        <div className="stack-sm">
          <button type="button" className="btn btn-primary btn-full" disabled={busy} onClick={handleBackupNow}>
            <CloudUpload size={18} />
            <span>{busy ? 'Sincronizando...' : 'Fazer backup agora'}</span>
          </button>
          <button type="button" className="btn btn-outline btn-full" disabled={busy} onClick={handleRestore}>
            <CloudDownload size={18} />
            <span>Restaurar da nuvem</span>
          </button>
        </div>
      </div>
    </div>
  );
}
