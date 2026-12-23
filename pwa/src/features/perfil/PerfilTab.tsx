import { ChevronRight, Cloud, Info, LogOut, SlidersHorizontal, UserCircle2 } from 'lucide-react';
import { useState } from 'react';
import { useTheme } from '../../app/ThemeProvider';
import type { RemoteBackupMetadata } from '../../data/remote/backupContract';
import type { CloudBackupCoordinator } from '../../data/remote/cloudBackupCoordinator';
import type { AppPreferencesRecord, AuthSessionRecord, ThemeMode } from '../../domain/models';
import { CloudBackupSubscreen } from './CloudBackupSubscreen';

interface PerfilTabProps {
  session: AuthSessionRecord;
  prefs: AppPreferencesRecord;
  backupCoordinator: CloudBackupCoordinator;
  onUpdatePrefs: (patch: Partial<AppPreferencesRecord>) => Promise<void>;
  onSignOut: () => Promise<void>;
  onConflict: (remote: RemoteBackupMetadata, reason: 'remote_changed' | 'local_empty') => void;
  onDataRestored: () => Promise<void>;
  onToast: (message: string) => void;
}

export function PerfilTab({
  session,
  prefs,
  backupCoordinator,
  onUpdatePrefs,
  onSignOut,
  onConflict,
  onDataRestored,
  onToast,
}: PerfilTabProps) {
  const { setThemeMode } = useTheme();
  const [showBackupSubscreen, setShowBackupSubscreen] = useState(false);
  const [restDraft, setRestDraft] = useState(String(prefs.defaultRestSec));

  if (showBackupSubscreen) {
    return (
      <CloudBackupSubscreen
        userId={session.userId}
        prefs={prefs}
        coordinator={backupCoordinator}
        onBack={() => setShowBackupSubscreen(false)}
        onConflict={onConflict}
        onDataRestored={onDataRestored}
        onToast={onToast}
      />
    );
  }

  const applyTheme = (mode: ThemeMode) => {
    setThemeMode(mode);
    void onUpdatePrefs({ themeMode: mode });
  };

  const applyRestDefault = () => {
    const num = Number.parseInt(restDraft, 10);
    if (!Number.isFinite(num) || num < 10 || num > 600) {
      onToast('Informe um descanso entre 10 e 600 segundos.');
      return;
    }
    void onUpdatePrefs({ defaultRestSec: num });
    onToast(`Descanso padrão atualizado para ${num}s.`);
  };

  return (
    <div className="stack-md">
      <div className="card stack-md">
        <div className="row">
          <UserCircle2 size={44} color="var(--primary)" style={{ flexShrink: 0 }} />
          <div style={{ minWidth: 0, flex: 1 }}>
            <div style={{ fontWeight: 800, fontSize: 17, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
              {session.displayName || 'Atleta Abacatudo'}
            </div>
            <div className="small muted" style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
              {session.email}
            </div>
          </div>
        </div>
        <div className="row">
          <button
            type="button"
            className="btn btn-outline btn-full"
            onClick={() => {
              if (window.confirm('Deseja sair desta conta para entrar ou trocar de usuário? Seus dados salvos na nuvem continuarão seguros.')) {
                void onSignOut();
              }
            }}
          >
            <LogOut size={18} />
            <span>Trocar conta / Sair</span>
          </button>
        </div>
      </div>

      <button
        type="button"
        className="card row-between"
        style={{ textAlign: 'left', width: '100%' }}
        onClick={() => setShowBackupSubscreen(true)}
      >
        <div className="row">
          <Cloud size={22} color="var(--primary)" />
          <div>
            <div style={{ fontWeight: 800 }}>Backup em nuvem</div>
            <div className="tiny muted">
              Sempre ativo ·{' '}
              {prefs.lastSyncedAtIso
                ? `Último sync ${new Date(prefs.lastSyncedAtIso).toLocaleDateString('pt-BR')}`
                : 'Toque para sincronizar'}
            </div>
          </div>
        </div>
        <ChevronRight size={20} color="var(--text-secondary)" />
      </button>

      <div className="card stack-md">
        <div className="row">
          <SlidersHorizontal size={18} color="var(--primary)" />
          <h2 className="section-title">Preferências e aparência</h2>
        </div>

        <div className="segmented" role="radiogroup" aria-label="Tema do aplicativo">
          {(
            [
              { id: 'system', label: 'Sistema' },
              { id: 'light', label: 'Claro' },
              { id: 'dark', label: 'Escuro' },
            ] as Array<{ id: ThemeMode; label: string }>
          ).map((item) => (
            <button
              key={item.id}
              type="button"
              role="radio"
              aria-checked={prefs.themeMode === item.id}
              className={prefs.themeMode === item.id ? 'active' : ''}
              onClick={() => applyTheme(item.id)}
            >
              {item.label}
            </button>
          ))}
        </div>

        <div className="field">
          <label htmlFor="pref-rest-sec">Descanso padrão (s)</label>
          <div className="row">
            <input
              id="pref-rest-sec"
              className="input"
              type="number"
              inputMode="numeric"
              min={10}
              max={600}
              value={restDraft}
              onChange={(e) => setRestDraft(e.target.value)}
            />
            <button type="button" className="btn btn-tonal" onClick={applyRestDefault}>
              Aplicar
            </button>
          </div>
        </div>

        <div>
          <div className="switch-row">
            <span className="small" style={{ fontWeight: 600 }}>Iniciar timer ao marcar série</span>
            <button
              type="button"
              role="switch"
              aria-checked={prefs.autoStartRestTimer}
              className={`switch-toggle${prefs.autoStartRestTimer ? ' on' : ''}`}
              onClick={() => void onUpdatePrefs({ autoStartRestTimer: !prefs.autoStartRestTimer })}
            />
          </div>

          <div className="switch-row">
            <span className="small" style={{ fontWeight: 600 }}>Som ao finalizar descanso</span>
            <button
              type="button"
              role="switch"
              aria-checked={prefs.restSoundEnabled}
              className={`switch-toggle${prefs.restSoundEnabled ? ' on' : ''}`}
              onClick={() => void onUpdatePrefs({ restSoundEnabled: !prefs.restSoundEnabled })}
            />
          </div>

          <div className="switch-row">
            <span className="small" style={{ fontWeight: 600 }}>Exibir coluna RPE/RIR por padrão</span>
            <button
              type="button"
              role="switch"
              aria-checked={prefs.showRpeColumnDefault}
              className={`switch-toggle${prefs.showRpeColumnDefault ? ' on' : ''}`}
              onClick={() => void onUpdatePrefs({ showRpeColumnDefault: !prefs.showRpeColumnDefault })}
            />
          </div>

          <div className="switch-row">
            <span className="small" style={{ fontWeight: 600 }}>Manter tela acesa durante o treino</span>
            <button
              type="button"
              role="switch"
              aria-checked={prefs.keepScreenOnDuringWorkout}
              className={`switch-toggle${prefs.keepScreenOnDuringWorkout ? ' on' : ''}`}
              onClick={() => void onUpdatePrefs({ keepScreenOnDuringWorkout: !prefs.keepScreenOnDuringWorkout })}
            />
          </div>
        </div>

        <div className="field">
          <label>Passo rápido de carga (+/-)</label>
          <div className="row-wrap">
            {[1, 2, 2.5, 5].map((step) => (
              <button
                key={step}
                type="button"
                className={`chip${Math.abs(prefs.quickWeightStepKg - step) < 0.01 ? ' active' : ''}`}
                onClick={() => void onUpdatePrefs({ quickWeightStepKg: step })}
              >
                {String(step).replace('.', ',')} kg
              </button>
            ))}
          </div>
        </div>

        <div className="alert-box row" style={{ alignItems: 'flex-start' }}>
          <Info size={16} style={{ flexShrink: 0, marginTop: 2 }} />
          <span className="tiny">
            <strong>Limitação do Safari / iOS para PWAs:</strong> o alerta sonoro do descanso funciona com o app em foco e não há vibração nativa ou alarme em tela bloqueada. O cronômetro continua preciso pelo relógio real ao voltar para o app.
          </span>
        </div>

        <div className="field">
          <label>Meta semanal (dias)</label>
          <div className="row-wrap">
            {[1, 2, 3, 4, 5, 6, 7].map((day) => (
              <button
                key={day}
                type="button"
                className={`chip${prefs.weeklyWorkoutGoal === day ? ' active' : ''}`}
                onClick={() => void onUpdatePrefs({ weeklyWorkoutGoal: day })}
              >
                {day} d
              </button>
            ))}
          </div>
        </div>
      </div>

      <div className="card row-between">
        <div>
          <div style={{ fontWeight: 800 }}>Abacatudo Fit PWA</div>
          <div className="tiny muted">Versão 1.9.0 (paridade Android build 13)</div>
        </div>
        <span className="badge badge-primary">iOS Web</span>
      </div>
    </div>
  );
}
