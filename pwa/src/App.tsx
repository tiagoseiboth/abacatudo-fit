import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { AppShell } from './app/AppShell';
import type { AppTab } from './app/navigation';
import { ThemeProvider } from './app/ThemeProvider';
import { ConfirmConflictModal } from './components/ConfirmConflictModal';
import { db, ensurePreferences, requestPersistentStorage } from './data/db';
import type { RemoteBackupMetadata } from './data/remote/backupContract';
import { CloudBackupCoordinator } from './data/remote/cloudBackupCoordinator';
import { SupabaseAuthClient } from './data/remote/supabaseAuthClient';
import { SupabaseBackupClient } from './data/remote/supabaseBackupClient';
import { SupabaseSocialClient } from './data/remote/supabaseSocialClient';
import { seedCatalogIfNeeded } from './data/seedCatalog';
import { instantiateStarterPreset, type StarterPreset } from './data/starterTemplates';
import { createUuid, todayLocalDateIso } from './domain/calculators';
import {
  DEFAULT_PREFERENCES,
  type AppPreferencesRecord,
  type AuthSessionRecord,
  type BodyMeasurementRecord,
  type ExerciseRecord,
  type PendingCheckinRecord,
  type ProgressPhotoRecord,
  type SessionExerciseRecord,
  type SessionSetRecord,
  type TemplateExerciseRecord,
  type WorkoutSessionRecord,
  type WorkoutTemplateRecord,
} from './domain/models';
import { adjustTimerEnd, startRestTimer, type RestTimerSnapshot } from './domain/restTimer';
import { generateWarmupSets } from './domain/qolCalculators';
import type { GeneratedWorkoutPlan } from './domain/offlineWorkoutGenerator';
import { acquireScreenWakeLock, releaseScreenWakeLock } from './domain/wakeLock';
import { AmigosTab } from './features/amigos/AmigosTab';
import { ActiveWorkoutOverlay } from './features/ativo/ActiveWorkoutOverlay';
import type { FinishWorkoutPayload } from './features/ativo/FinishWorkoutModal';
import { AuthScreen } from './features/auth/AuthScreen';
import { EvolucaoTab } from './features/evolucao/EvolucaoTab';
import { ExerciciosTab } from './features/exercicios/ExerciciosTab';
import { PerfilTab } from './features/perfil/PerfilTab';
import { TreinarTab } from './features/treinar/TreinarTab';

const TAB_TITLES: Record<AppTab, string> = {
  treinar: 'Treinar',
  exercicios: 'Exercícios',
  evolucao: 'Evolução',
  amigos: 'Amigos',
  perfil: 'Perfil',
};

const EMPTY_TIMER: RestTimerSnapshot = { restEndsAtEpochMs: null, totalDurationSec: 90, label: 'Descanso' };

export function App() {
  const [booted, setBooted] = useState(false);
  const [activeTab, setActiveTab] = useState<AppTab>('treinar');
  const [isOnline, setIsOnline] = useState(() => (typeof navigator === 'undefined' ? true : navigator.onLine !== false));
  const [session, setSession] = useState<AuthSessionRecord | null>(null);
  const sessionRef = useRef<AuthSessionRecord | null>(null);
  sessionRef.current = session;

  const [prefs, setPrefs] = useState<AppPreferencesRecord>(DEFAULT_PREFERENCES);
  const [exercises, setExercises] = useState<ExerciseRecord[]>([]);
  const [templates, setTemplates] = useState<WorkoutTemplateRecord[]>([]);
  const [templateExercises, setTemplateExercises] = useState<TemplateExerciseRecord[]>([]);
  const [sessions, setSessions] = useState<WorkoutSessionRecord[]>([]);
  const [sessionExercises, setSessionExercises] = useState<SessionExerciseRecord[]>([]);
  const [sessionSets, setSessionSets] = useState<SessionSetRecord[]>([]);
  const [measurements, setMeasurements] = useState<BodyMeasurementRecord[]>([]);
  const [photos, setPhotos] = useState<ProgressPhotoRecord[]>([]);
  const [activeSessionId, setActiveSessionId] = useState<string | null>(null);
  const [activeWorkoutExpanded, setActiveWorkoutExpanded] = useState(false);
  const [timer, setTimer] = useState<RestTimerSnapshot>(EMPTY_TIMER);
  const [unreadCount, setUnreadCount] = useState(0);
  const [toast, setToast] = useState<string | null>(null);
  const [undoBanner, setUndoBanner] = useState<{ label: string; restore: () => Promise<void> } | null>(null);
  const undoTimerRef = useRef<number | null>(null);
  const [conflict, setConflict] = useState<{
    remote: RemoteBackupMetadata;
    reason: 'remote_changed' | 'local_empty';
  } | null>(null);
  const [conflictBusy, setConflictBusy] = useState(false);

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    window.setTimeout(() => {
      setToast((prev) => (prev === msg ? null : prev));
    }, 3200);
  }, []);

  const showUndo = useCallback((label: string, restore: () => Promise<void>) => {
    if (undoTimerRef.current) window.clearTimeout(undoTimerRef.current);
    setUndoBanner({ label, restore });
    undoTimerRef.current = window.setTimeout(() => {
      setUndoBanner(null);
      undoTimerRef.current = null;
    }, 5000);
  }, []);

  const authClient = useMemo(
    () =>
      new SupabaseAuthClient({
        getSession: () => sessionRef.current,
        onSessionUpdated: async (next) => {
          sessionRef.current = next;
          await db.authSession.put(next);
          setSession(next);
        },
        onSessionCleared: async () => {
          sessionRef.current = null;
          await db.authSession.delete('active');
          setSession(null);
        },
      }),
    [],
  );

  const backupClient = useMemo(() => new SupabaseBackupClient(authClient), [authClient]);
  const backupCoordinator = useMemo(() => new CloudBackupCoordinator(backupClient, db), [backupClient]);
  const socialClient = useMemo(() => new SupabaseSocialClient(authClient), [authClient]);

  const reloadLocalData = useCallback(async () => {
    const [
      loadedPrefs,
      loadedExercises,
      loadedTemplates,
      loadedTemplateExercises,
      loadedSessions,
      loadedSessionExercises,
      loadedSessionSets,
      loadedMeasurements,
      loadedPhotos,
      loadedTimer,
    ] = await Promise.all([
      ensurePreferences(db),
      db.exercises.toArray(),
      db.templates.toArray(),
      db.templateExercises.toArray(),
      db.sessions.toArray(),
      db.sessionExercises.toArray(),
      db.sessionSets.toArray(),
      db.bodyMeasurements.toArray(),
      db.progressPhotos.toArray(),
      db.activeTimerState.get('active'),
    ]);

    setPrefs(loadedPrefs);
    setExercises(loadedExercises);
    setTemplates(loadedTemplates);
    setTemplateExercises(loadedTemplateExercises);
    setSessions(loadedSessions);
    setSessionExercises(loadedSessionExercises);
    setSessionSets(loadedSessionSets);
    setMeasurements(loadedMeasurements);
    setPhotos(loadedPhotos);

    const openSession = loadedSessions.find((s) => s.finishedAtEpochMs === null);
    setActiveSessionId(openSession?.id ?? null);
    if (loadedTimer) {
      setTimer({
        restEndsAtEpochMs: loadedTimer.restEndsAtEpochMs,
        totalDurationSec: loadedTimer.totalDurationSec,
        label: loadedTimer.label,
      });
    }
  }, []);

  // Boot inicial: persistência + seed dos 121 exercícios + sessão salva
  useEffect(() => {
    let active = true;
    const init = async () => {
      await requestPersistentStorage();
      await seedCatalogIfNeeded(db);
      const savedSession = await db.authSession.get('active');
      if (savedSession && active) {
        sessionRef.current = savedSession;
        setSession(savedSession);
      }
      await reloadLocalData();
      if (active) setBooted(true);
    };
    void init();
    return () => {
      active = false;
    };
  }, [reloadLocalData]);

  // Monitora conectividade
  useEffect(() => {
    const goOnline = () => setIsOnline(true);
    const goOffline = () => setIsOnline(false);
    window.addEventListener('online', goOnline);
    window.addEventListener('offline', goOffline);
    return () => {
      window.removeEventListener('online', goOnline);
      window.removeEventListener('offline', goOffline);
    };
  }, []);

  const flushPendingCheckins = useCallback(async () => {
    if (!sessionRef.current || !navigator.onLine) return;
    const pending = await db.pendingCheckins.where('syncStatus').equals('PENDING').toArray();
    for (const item of pending) {
      const blobRec = await db.mediaBlobs.get(item.localPhotoPath);
      if (!blobRec) continue;
      const remotePath = `${item.userId}/${item.checkinId}.jpg`;
      const uploadRes = await socialClient.uploadCheckinPhoto(remotePath, blobRec.blob);
      if (!uploadRes.ok) {
        await db.pendingCheckins.update(item.checkinId, {
          attemptCount: item.attemptCount + 1,
          lastError: uploadRes.message,
        });
        continue;
      }
      const details = item.workoutDetailsJson ? (JSON.parse(item.workoutDetailsJson) as Record<string, unknown>) : null;
      const rpcRes = await socialClient.createWorkoutCheckin({
        id: item.checkinId,
        workoutDate: item.workoutDate,
        category: item.category,
        durationMin: item.durationMin,
        caption: item.caption,
        photoPath: remotePath,
        photoSource: item.photoSource,
        exifTakenAtIso: item.exifTakenAtIso,
        isRetroactive: item.isRetroactive,
        groupIds: item.groupIdsCsv.split(',').filter(Boolean),
        workoutDetails: details,
      });
      if (rpcRes.ok) {
        await db.pendingCheckins.update(item.checkinId, { syncStatus: 'SYNCED', lastError: null });
        showToast('Check-in pendente publicado nos grupos!');
      } else {
        await db.pendingCheckins.update(item.checkinId, {
          attemptCount: item.attemptCount + 1,
          lastError: rpcRes.message,
        });
      }
    }
  }, [socialClient, showToast]);

  const runAutoCloudCheck = useCallback(
    async (userId: string) => {
      if (!navigator.onLine) return;
      const outcome = await backupCoordinator.checkRemoteStatus(userId);
      if (outcome.error || !outcome.remote) return;
      if (outcome.localEmpty && (outcome.remote.sessionsCount > 0 || outcome.remote.mediaCount > 0)) {
        setConflict({ remote: outcome.remote, reason: 'local_empty' });
      } else if (outcome.hasConflict) {
        setConflict({ remote: outcome.remote, reason: 'remote_changed' });
      }
    },
    [backupCoordinator],
  );

  // Ao autenticar online: verifica backup remoto (eviction / Android sync) e envia check-ins pendentes
  useEffect(() => {
    if (!booted || !session || !isOnline) return;
    void flushPendingCheckins();
    void runAutoCloudCheck(session.userId);
  }, [booted, session?.userId, isOnline, flushPendingCheckins, runAutoCloudCheck]);

  // Reenvia check-ins ao voltar para o app e gerencia Wake Lock
  useEffect(() => {
    const onVis = () => {
      if (document.visibilityState === 'visible') {
        if (sessionRef.current && navigator.onLine) void flushPendingCheckins();
        if (activeSessionId && activeWorkoutExpanded && prefs.keepScreenOnDuringWorkout) {
          void acquireScreenWakeLock();
        }
      }
    };
    document.addEventListener('visibilitychange', onVis);
    return () => document.removeEventListener('visibilitychange', onVis);
  }, [flushPendingCheckins, activeSessionId, activeWorkoutExpanded, prefs.keepScreenOnDuringWorkout]);

  useEffect(() => {
    if (activeSessionId && activeWorkoutExpanded && prefs.keepScreenOnDuringWorkout) {
      void acquireScreenWakeLock();
    } else {
      void releaseScreenWakeLock();
    }
    return () => {
      void releaseScreenWakeLock();
    };
  }, [activeSessionId, activeWorkoutExpanded, prefs.keepScreenOnDuringWorkout]);

  const persistTimer = useCallback(async (next: RestTimerSnapshot) => {
    setTimer(next);
    await db.activeTimerState.put({ id: 'active', ...next });
  }, []);

  const handleUpdatePrefs = useCallback(async (patch: Partial<AppPreferencesRecord>) => {
    const current = await ensurePreferences(db);
    const updated: AppPreferencesRecord = { ...current, ...patch, id: 'default' };
    await db.preferences.put(updated);
    setPrefs(updated);
  }, []);

  const triggerAutoBackup = useCallback(async () => {
    if (!sessionRef.current || !navigator.onLine) return;
    const outcome = await backupCoordinator.backupNow(sessionRef.current.userId);
    if (outcome.status === 'conflict') {
      setConflict({ remote: outcome.remote, reason: outcome.reason });
    } else if (outcome.status === 'synced') {
      await reloadLocalData();
    }
  }, [backupCoordinator, reloadLocalData]);

  // Handlers de Exercícios
  const handleSaveExerciseNotes = async (exerciseId: string, notes: string) => {
    await db.exercises.update(exerciseId, { notes, updatedAtEpochMs: Date.now() });
    await reloadLocalData();
    showToast('Notas salvas.');
  };

  const handleCreateCustomExercise = async (ex: ExerciseRecord) => {
    await db.exercises.put(ex);
    await reloadLocalData();
    showToast(`Exercício "${ex.name}" criado!`);
  };

  const handleToggleFavorite = async (exerciseId: string) => {
    const current = await db.exercises.get(exerciseId);
    if (!current) return;
    await db.exercises.update(exerciseId, {
      isFavorite: !current.isFavorite,
      updatedAtEpochMs: Date.now(),
    });
    await reloadLocalData();
  };

  // Handlers de Fichas
  const handleSaveTemplate = async (template: WorkoutTemplateRecord, items: TemplateExerciseRecord[]) => {
    await db.transaction('rw', [db.templates, db.templateExercises], async () => {
      await db.templates.put(template);
      await db.templateExercises.where('templateId').equals(template.id).delete();
      if (items.length > 0) await db.templateExercises.bulkPut(items);
    });
    await reloadLocalData();
    showToast(`Ficha "${template.name}" salva!`);
  };

  const handleDuplicateTemplate = async (template: WorkoutTemplateRecord) => {
    const now = Date.now();
    const newId = createUuid('tpl');
    const origItems = templateExercises
      .filter((te) => te.templateId === template.id)
      .sort((a, b) => a.orderIndex - b.orderIndex);
    const copy: WorkoutTemplateRecord = {
      ...template,
      id: newId,
      name: `${template.name} (cópia)`.slice(0, 80),
      sortOrder: templates.length,
      updatedAtEpochMs: now,
    };
    const copyItems: TemplateExerciseRecord[] = origItems.map((it, idx) => ({
      ...it,
      id: `${newId}_item_${idx}`,
      templateId: newId,
    }));
    await handleSaveTemplate(copy, copyItems);
  };

  const handleSaveGeneratedPlan = async (plan: GeneratedWorkoutPlan) => {
    const bySlug = new Map(exercises.map((e) => [e.slug.toLowerCase(), e]));
    const now = Date.now();
    await db.transaction('rw', [db.templates, db.templateExercises], async () => {
      for (let dIdx = 0; dIdx < plan.days.length; dIdx++) {
        const day = plan.days[dIdx];
        const tplId = createUuid('tpl_ai');
        await db.templates.put({
          id: tplId,
          name: day.name.slice(0, 80),
          description: day.description.slice(0, 240),
          defaultCategory: day.category,
          sortOrder: templates.length + dIdx,
          updatedAtEpochMs: now,
        });
        const items: TemplateExerciseRecord[] = [];
        day.exercises.forEach((ex, idx) => {
          const matched = bySlug.get(ex.slug.toLowerCase());
          if (!matched) return;
          items.push({
            id: `${tplId}_item_${idx}`,
            templateId: tplId,
            exerciseId: matched.id,
            orderIndex: idx,
            supersetGroupId: null,
            targetSetsCount: ex.targetSetsCount,
            targetRepsLabel: ex.targetRepsLabel,
            targetDurationSec: ex.targetDurationSec,
            restSec: ex.restSec,
            notes: ex.notes,
          });
        });
        if (items.length > 0) await db.templateExercises.bulkPut(items);
      }
    });
    await reloadLocalData();
    showToast(`${plan.days.length} ficha(s) criada(s)!`);
  };

  const handleDeleteTemplate = async (templateId: string) => {
    await db.transaction('rw', [db.templates, db.templateExercises], async () => {
      await db.templateExercises.where('templateId').equals(templateId).delete();
      await db.templates.delete(templateId);
    });
    await reloadLocalData();
    showToast('Ficha excluída.');
  };

  const handleReorderTemplates = async (orderedIds: string[]) => {
    await db.transaction('rw', db.templates, async () => {
      for (let i = 0; i < orderedIds.length; i++) {
        await db.templates.update(orderedIds[i], { sortOrder: i });
      }
    });
    await reloadLocalData();
  };

  const handleImportPreset = async (preset: StarterPreset) => {
    const { template, exercises: items } = instantiateStarterPreset(preset, templates.length);
    await handleSaveTemplate(template, items);
  };

  const handleImportCustomExercises = async (newExercises: ExerciseRecord[]) => {
    await db.exercises.bulkPut(newExercises);
    await reloadLocalData();
  };

  // Handlers de Treino Ativo
  const handleStartFreeWorkout = async () => {
    const now = Date.now();
    const s: WorkoutSessionRecord = {
      id: createUuid('sess'),
      templateId: null,
      title: 'Treino livre',
      category: 'strength',
      startedAtEpochMs: now,
      finishedAtEpochMs: null,
      durationSec: 0,
      notes: '',
      linkedCheckinId: null,
      checkinLocalPhotoPath: null,
      updatedAtEpochMs: now,
    };
    await db.sessions.put(s);
    await reloadLocalData();
    setActiveWorkoutExpanded(true);
  };

  const handleStartFromTemplate = async (tpl: WorkoutTemplateRecord) => {
    const now = Date.now();
    const sessionId = createUuid('sess');
    const items = templateExercises
      .filter((te) => te.templateId === tpl.id)
      .sort((a, b) => a.orderIndex - b.orderIndex);
    const exMap = new Map(exercises.map((e) => [e.id, e]));

    const sess: WorkoutSessionRecord = {
      id: sessionId,
      templateId: tpl.id,
      title: tpl.name,
      category: tpl.defaultCategory,
      startedAtEpochMs: now,
      finishedAtEpochMs: null,
      durationSec: 0,
      notes: '',
      linkedCheckinId: null,
      checkinLocalPhotoPath: null,
      updatedAtEpochMs: now,
    };

    const newSesExs: SessionExerciseRecord[] = [];
    const newSets: SessionSetRecord[] = [];
    items.forEach((item, idx) => {
      const cat = exMap.get(item.exerciseId);
      const seId = `${sessionId}_ex_${idx}`;
      newSesExs.push({
        id: seId,
        sessionId,
        exerciseId: cat?.id ?? item.exerciseId,
        exerciseNameSnapshot: cat?.name ?? 'Exercício',
        trackingTypeSnapshot: cat?.trackingType ?? 'weight_reps',
        muscleGroupSnapshot: cat?.primaryMuscle ?? 'chest',
        orderIndex: idx,
        supersetGroupId: item.supersetGroupId,
        restSec: item.restSec || prefs.defaultRestSec,
        notes: item.notes,
      });
      for (let sIdx = 0; sIdx < item.targetSetsCount; sIdx++) {
        newSets.push({
          id: `${seId}_st_${sIdx}`,
          sessionExerciseId: seId,
          orderIndex: sIdx,
          setType: 'working',
          weightKg: null,
          reps: null,
          durationSec: item.targetDurationSec,
          distanceKm: null,
          effortType: null,
          effortValue: null,
          isCompleted: false,
          completedAtEpochMs: null,
        });
      }
    });

    await db.transaction('rw', [db.sessions, db.sessionExercises, db.sessionSets], async () => {
      await db.sessions.put(sess);
      if (newSesExs.length > 0) await db.sessionExercises.bulkPut(newSesExs);
      if (newSets.length > 0) await db.sessionSets.bulkPut(newSets);
    });
    await reloadLocalData();
    setActiveWorkoutExpanded(true);
  };

  const activeSession = activeSessionId ? sessions.find((s) => s.id === activeSessionId) ?? null : null;
  const activeSessionExs = useMemo(
    () => (activeSession ? sessionExercises.filter((e) => e.sessionId === activeSession.id) : []),
    [activeSession, sessionExercises],
  );
  const activeSessionSets = useMemo(() => {
    const ids = new Set(activeSessionExs.map((e) => e.id));
    return sessionSets.filter((s) => ids.has(s.sessionExerciseId));
  }, [activeSessionExs, sessionSets]);

  const handleAddExerciseToActive = async (ex: ExerciseRecord) => {
    if (!activeSession) return;
    const seId = createUuid('se');
    const se: SessionExerciseRecord = {
      id: seId,
      sessionId: activeSession.id,
      exerciseId: ex.id,
      exerciseNameSnapshot: ex.name,
      trackingTypeSnapshot: ex.trackingType,
      muscleGroupSnapshot: ex.primaryMuscle,
      orderIndex: activeSessionExs.length,
      supersetGroupId: null,
      restSec: ex.defaultRestSec || prefs.defaultRestSec,
      notes: '',
    };
    const firstSet: SessionSetRecord = {
      id: createUuid('st'),
      sessionExerciseId: seId,
      orderIndex: 0,
      setType: 'working',
      weightKg: null,
      reps: null,
      durationSec: null,
      distanceKm: null,
      effortType: null,
      effortValue: null,
      isCompleted: false,
      completedAtEpochMs: null,
    };
    await db.transaction('rw', [db.sessionExercises, db.sessionSets], async () => {
      await db.sessionExercises.put(se);
      await db.sessionSets.put(firstSet);
    });
    await reloadLocalData();
  };

  const handleAddSetToActive = async (sessionExerciseId: string) => {
    const current = sessionSets
      .filter((s) => s.sessionExerciseId === sessionExerciseId)
      .sort((a, b) => a.orderIndex - b.orderIndex);
    const prev = current[current.length - 1];
    await db.sessionSets.put({
      id: createUuid('st'),
      sessionExerciseId,
      orderIndex: current.length,
      setType: 'working',
      weightKg: prev?.weightKg ?? null,
      reps: prev?.reps ?? null,
      durationSec: prev?.durationSec ?? null,
      distanceKm: prev?.distanceKm ?? null,
      effortType: null,
      effortValue: null,
      isCompleted: false,
      completedAtEpochMs: null,
    });
    await reloadLocalData();
  };

  const handleUpdateSet = async (
    setId: string,
    patch: Partial<SessionSetRecord>,
    triggerTimerForEx?: SessionExerciseRecord,
  ) => {
    await db.sessionSets.update(setId, patch);
    setSessionSets((prev) => prev.map((s) => (s.id === setId ? { ...s, ...patch } : s)));
    if (triggerTimerForEx && prefs.autoStartRestTimer) {
      await persistTimer(startRestTimer(triggerTimerForEx.restSec || prefs.defaultRestSec, triggerTimerForEx.exerciseNameSnapshot));
    }
  };

  const handleDeleteSet = async (setId: string) => {
    const deleted = await db.sessionSets.get(setId);
    if (!deleted) return;
    await db.sessionSets.delete(setId);
    setSessionSets((prev) => prev.filter((s) => s.id !== setId));
    showUndo('Série removida.', async () => {
      await db.sessionSets.put(deleted);
      await reloadLocalData();
    });
  };

  const handleDeleteExerciseFromActive = async (sessionExerciseId: string) => {
    const ex = await db.sessionExercises.get(sessionExerciseId);
    if (!ex) return;
    const exSets = await db.sessionSets.where('sessionExerciseId').equals(sessionExerciseId).toArray();
    await db.transaction('rw', [db.sessionExercises, db.sessionSets], async () => {
      await db.sessionSets.where('sessionExerciseId').equals(sessionExerciseId).delete();
      await db.sessionExercises.delete(sessionExerciseId);
    });
    await reloadLocalData();
    showUndo(`${ex.exerciseNameSnapshot} removido.`, async () => {
      await db.transaction('rw', [db.sessionExercises, db.sessionSets], async () => {
        await db.sessionExercises.put(ex);
        if (exSets.length > 0) await db.sessionSets.bulkPut(exSets);
      });
      await reloadLocalData();
    });
  };

  const handleSwapExerciseInActive = async (
    sessionExerciseId: string,
    nextEx: ExerciseRecord,
    keepLoads: boolean,
  ) => {
    const currentSets = await db.sessionSets.where('sessionExerciseId').equals(sessionExerciseId).toArray();
    await db.transaction('rw', [db.sessionExercises, db.sessionSets], async () => {
      await db.sessionExercises.update(sessionExerciseId, {
        exerciseId: nextEx.id,
        exerciseNameSnapshot: nextEx.name,
        trackingTypeSnapshot: nextEx.trackingType,
        muscleGroupSnapshot: nextEx.primaryMuscle,
      });
      if (!keepLoads) {
        for (const s of currentSets) {
          await db.sessionSets.update(s.id, {
            weightKg: null,
            reps: null,
            isCompleted: false,
            completedAtEpochMs: null,
          });
        }
      }
    });
    await reloadLocalData();
    showToast(`Trocado para ${nextEx.name}.`);
  };

  const handleAddWarmupSets = async (sessionExerciseId: string, workingWeightKg: number) => {
    const warmups = generateWarmupSets(workingWeightKg, prefs.quickWeightStepKg);
    const existing = await db.sessionSets.where('sessionExerciseId').equals(sessionExerciseId).toArray();
    const sorted = existing.sort((a, b) => a.orderIndex - b.orderIndex);
    await db.transaction('rw', db.sessionSets, async () => {
      const shifted = sorted.map((st, idx) => ({ ...st, orderIndex: idx + warmups.length }));
      if (shifted.length > 0) await db.sessionSets.bulkPut(shifted);
      const newRows: SessionSetRecord[] = warmups.map((w, idx) => ({
        id: createUuid('st_aq'),
        sessionExerciseId,
        orderIndex: idx,
        setType: 'warmup',
        weightKg: w.weightKg > 0 ? w.weightKg : null,
        reps: w.reps,
        durationSec: null,
        distanceKm: null,
        effortType: null,
        effortValue: null,
        isCompleted: false,
        completedAtEpochMs: null,
      }));
      await db.sessionSets.bulkPut(newRows);
    });
    await reloadLocalData();
    showToast(`${warmups.length} séries de aquecimento adicionadas.`);
  };

  const handleToggleSuperset = async (sessionExerciseId: string, prevExerciseId: string | null) => {
    if (!prevExerciseId) return;
    const cur = await db.sessionExercises.get(sessionExerciseId);
    const prev = await db.sessionExercises.get(prevExerciseId);
    if (!cur || !prev) return;
    if (cur.supersetGroupId) {
      await db.sessionExercises.update(sessionExerciseId, { supersetGroupId: null });
    } else {
      const groupId = prev.supersetGroupId || createUuid('ss').slice(0, 6);
      await db.transaction('rw', db.sessionExercises, async () => {
        await db.sessionExercises.update(prevExerciseId, { supersetGroupId: groupId });
        await db.sessionExercises.update(sessionExerciseId, { supersetGroupId: groupId });
      });
    }
    await reloadLocalData();
  };

  const handleUpdateExerciseRest = async (sessionExerciseId: string, restSec: number) => {
    await db.sessionExercises.update(sessionExerciseId, { restSec });
    await reloadLocalData();
  };

  const handleCopyWeightToNext = async (sessionExerciseId: string, setId: string, weightKg: number) => {
    const sets = (await db.sessionSets.where('sessionExerciseId').equals(sessionExerciseId).toArray()).sort(
      (a, b) => a.orderIndex - b.orderIndex,
    );
    const startIdx = sets.findIndex((s) => s.id === setId);
    if (startIdx < 0) return;
    const targets = sets.slice(startIdx + 1).filter((s) => !s.isCompleted);
    if (targets.length === 0) return;
    await db.transaction('rw', db.sessionSets, async () => {
      for (const t of targets) {
        await db.sessionSets.update(t.id, { weightKg });
      }
    });
    await reloadLocalData();
    showToast(`Carga ${weightKg} kg copiada para ${targets.length} série(s).`);
  };

  const hasSourceTemplateChanges = useMemo(() => {
    if (!activeSession?.templateId) return false;
    const tplItems = templateExercises
      .filter((te) => te.templateId === activeSession.templateId)
      .sort((a, b) => a.orderIndex - b.orderIndex);
    const curExs = [...activeSessionExs].sort((a, b) => a.orderIndex - b.orderIndex);
    if (tplItems.length !== curExs.length) return true;
    for (let i = 0; i < tplItems.length; i++) {
      if (tplItems[i].exerciseId !== curExs[i].exerciseId) return true;
      const workingCount = activeSessionSets.filter(
        (s) => s.sessionExerciseId === curExs[i].id && s.setType !== 'warmup',
      ).length;
      if (workingCount !== tplItems[i].targetSetsCount) return true;
    }
    return false;
  }, [activeSession?.templateId, templateExercises, activeSessionExs, activeSessionSets]);

  const handleDiscardActive = async () => {
    if (!activeSession) return;
    const exIds = activeSessionExs.map((e) => e.id);
    await db.transaction('rw', [db.sessions, db.sessionExercises, db.sessionSets, db.activeTimerState], async () => {
      for (const id of exIds) await db.sessionSets.where('sessionExerciseId').equals(id).delete();
      await db.sessionExercises.where('sessionId').equals(activeSession.id).delete();
      await db.sessions.delete(activeSession.id);
      await db.activeTimerState.delete('active');
    });
    setTimer(EMPTY_TIMER);
    setActiveWorkoutExpanded(false);
    await reloadLocalData();
    showToast('Treino descartado.');
  };

  const handleFinishActive = async (payload: FinishWorkoutPayload) => {
    if (!activeSession || !session) return;
    const finishedAt = Date.now();
    const durationSec = Math.max(60, Math.floor((finishedAt - activeSession.startedAtEpochMs) / 1000));
    let checkinId: string | null = null;
    let checkinLocalPhotoPath: string | null = null;

    if (payload.publishCheckin && payload.photoBlob && payload.photoSha256) {
      checkinId = createUuid('chk');
      checkinLocalPhotoPath = `checkins/${checkinId}.jpg`;
      await db.mediaBlobs.put({
        relativePath: checkinLocalPhotoPath,
        sha256: payload.photoSha256,
        mimeType: 'image/jpeg',
        sizeBytes: payload.photoBlob.size,
        blob: payload.photoBlob,
        createdAtEpochMs: finishedAt,
      });
      const pending: PendingCheckinRecord = {
        checkinId,
        sessionId: activeSession.id,
        userId: session.userId,
        workoutDate: todayLocalDateIso(),
        category: activeSession.category,
        durationMin: Math.round(durationSec / 60),
        caption: payload.caption.trim(),
        localPhotoPath: checkinLocalPhotoPath,
        photoSource: 'camera',
        exifTakenAtIso: new Date(finishedAt).toISOString(),
        isRetroactive: false,
        groupIdsCsv: payload.selectedGroupIds.join(','),
        includeExercises: true,
        includeLoads: true,
        workoutDetailsJson: JSON.stringify({
          title: activeSession.title,
          duration_min: Math.round(durationSec / 60),
        }),
        syncStatus: 'PENDING',
        attemptCount: 0,
        lastError: null,
        queuedAtEpochMs: finishedAt,
      };
      await db.pendingCheckins.put(pending);
    }

    await db.sessions.update(activeSession.id, {
      finishedAtEpochMs: finishedAt,
      durationSec,
      notes: payload.notes.trim(),
      linkedCheckinId: checkinId,
      checkinLocalPhotoPath,
      updatedAtEpochMs: finishedAt,
    });
    if (payload.updateSourceTemplate && activeSession.templateId) {
      const tplId = activeSession.templateId;
      const ordered = [...activeSessionExs].sort((a, b) => a.orderIndex - b.orderIndex);
      const updatedItems: TemplateExerciseRecord[] = ordered
        .filter((se) => Boolean(se.exerciseId))
        .map((se, idx) => {
          const validSets = activeSessionSets.filter(
            (s) => s.sessionExerciseId === se.id && s.setType !== 'warmup',
          ).length;
          return {
            id: `${tplId}_item_${idx}_${se.id.slice(-4)}`,
            templateId: tplId,
            exerciseId: se.exerciseId!,
            orderIndex: idx,
            supersetGroupId: se.supersetGroupId,
            targetSetsCount: Math.max(1, validSets || 1),
            targetRepsLabel: '8-12',
            targetDurationSec: null,
            restSec: se.restSec,
            notes: se.notes,
          };
        });
      await db.transaction('rw', [db.templates, db.templateExercises], async () => {
        await db.templateExercises.where('templateId').equals(tplId).delete();
        if (updatedItems.length > 0) await db.templateExercises.bulkPut(updatedItems);
        await db.templates.update(tplId, { updatedAtEpochMs: finishedAt });
      });
    }
    await db.activeTimerState.delete('active');
    setTimer(EMPTY_TIMER);
    setActiveWorkoutExpanded(false);
    await reloadLocalData();
    showToast('Treino concluído e salvo!');
    void flushPendingCheckins();
    void triggerAutoBackup();
  };

  // Handlers de Evolução
  const handleDeleteSession = async (sessionId: string) => {
    const exIds = sessionExercises.filter((e) => e.sessionId === sessionId).map((e) => e.id);
    await db.transaction('rw', [db.sessions, db.sessionExercises, db.sessionSets], async () => {
      for (const id of exIds) await db.sessionSets.where('sessionExerciseId').equals(id).delete();
      await db.sessionExercises.where('sessionId').equals(sessionId).delete();
      await db.sessions.delete(sessionId);
    });
    await reloadLocalData();
  };

  const handleSaveMeasurement = async (record: BodyMeasurementRecord) => {
    await db.bodyMeasurements.put(record);
    await reloadLocalData();
    showToast('Medida registrada!');
    void triggerAutoBackup();
  };

  const handleDeleteMeasurement = async (id: string) => {
    await db.bodyMeasurements.delete(id);
    await reloadLocalData();
  };

  const handleAddProgressPhoto = async (record: ProgressPhotoRecord, blob: Blob, sha256: string) => {
    await db.transaction('rw', [db.progressPhotos, db.mediaBlobs], async () => {
      await db.mediaBlobs.put({
        relativePath: record.relativePath,
        sha256,
        mimeType: 'image/jpeg',
        sizeBytes: blob.size,
        blob,
        createdAtEpochMs: record.createdAtEpochMs,
      });
      await db.progressPhotos.put(record);
    });
    await reloadLocalData();
    void triggerAutoBackup();
  };

  const handleDeleteProgressPhoto = async (photo: ProgressPhotoRecord) => {
    await db.transaction('rw', [db.progressPhotos, db.mediaBlobs], async () => {
      await db.progressPhotos.delete(photo.id);
      await db.mediaBlobs.delete(photo.relativePath);
    });
    await reloadLocalData();
  };

  const handleResolveRestore = async () => {
    if (!session) return;
    setConflictBusy(true);
    try {
      const outcome = await backupCoordinator.restoreFromCloud(session.userId);
      if (outcome.status === 'restored') {
        await reloadLocalData();
        setConflict(null);
        showToast(`Dados restaurados (${outcome.manifest.sessionsCount} treinos).`);
      } else if (outcome.status === 'error' || outcome.status === 'offline') {
        showToast(outcome.message);
      }
    } finally {
      setConflictBusy(false);
    }
  };

  const handleResolveOverwrite = async () => {
    if (!session) return;
    setConflictBusy(true);
    try {
      const outcome = await backupCoordinator.backupNow(session.userId, { forceOverwrite: true });
      if (outcome.status === 'synced') {
        await reloadLocalData();
        setConflict(null);
        showToast('Nuvem atualizada com os dados deste aparelho.');
      } else if (outcome.status === 'error' || outcome.status === 'offline') {
        showToast(outcome.message);
      }
    } finally {
      setConflictBusy(false);
    }
  };

  return (
    <ThemeProvider initialMode={prefs.themeMode} onModeChange={(m) => void handleUpdatePrefs({ themeMode: m })}>
      {!booted ? (
        <div
          style={{
            minHeight: '100dvh',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            background: 'var(--bg)',
            fontWeight: 700,
          }}
        >
          Carregando Abacatudo Fit...
        </div>
      ) : !session ? (
        <AuthScreen authClient={authClient} onAuthenticated={(s) => setSession(s)} />
      ) : (
        <>
          <AppShell
            activeTab={activeTab}
            onSelectTab={setActiveTab}
            title={TAB_TITLES[activeTab]}
            unreadCount={unreadCount}
            isOnline={isOnline}
          >
            {activeTab === 'treinar' && (
              <TreinarTab
                templates={templates}
                templateExercises={templateExercises}
                sessions={sessions}
                exercises={exercises}
                defaultRestSec={prefs.defaultRestSec}
                weeklyGoal={prefs.weeklyWorkoutGoal}
                accessToken={session.accessToken}
                hasActiveSession={activeSession !== null}
                onResumeActive={() => setActiveWorkoutExpanded(true)}
                onStartFreeWorkout={handleStartFreeWorkout}
                onStartFromTemplate={handleStartFromTemplate}
                onSaveTemplate={handleSaveTemplate}
                onDuplicateTemplate={handleDuplicateTemplate}
                onDeleteTemplate={handleDeleteTemplate}
                onReorderTemplates={handleReorderTemplates}
                onImportPreset={handleImportPreset}
                onSaveGeneratedPlan={handleSaveGeneratedPlan}
                onImportCustomExercises={handleImportCustomExercises}
                onToast={showToast}
              />
            )}

            {activeTab === 'exercicios' && (
              <ExerciciosTab
                exercises={exercises}
                onSaveNotes={handleSaveExerciseNotes}
                onCreateCustom={handleCreateCustomExercise}
                onToggleFavorite={handleToggleFavorite}
              />
            )}

            {activeTab === 'evolucao' && (
              <EvolucaoTab
                sessions={sessions}
                sessionExercises={sessionExercises}
                sessionSets={sessionSets}
                measurements={measurements}
                photos={photos}
                onDeleteSession={handleDeleteSession}
                onSaveMeasurement={handleSaveMeasurement}
                onDeleteMeasurement={handleDeleteMeasurement}
                onAddPhoto={handleAddProgressPhoto}
                onDeletePhoto={handleDeleteProgressPhoto}
                onToast={showToast}
              />
            )}

            {activeTab === 'amigos' && (
              <AmigosTab
                session={session}
                supabaseConfig={authClient.getConfig()}
                socialClient={socialClient}
                isOnline={isOnline}
                onUnreadCountChange={setUnreadCount}
                onToast={showToast}
              />
            )}

            {activeTab === 'perfil' && (
              <PerfilTab
                session={session}
                prefs={prefs}
                backupCoordinator={backupCoordinator}
                onUpdatePrefs={handleUpdatePrefs}
                onSignOut={() => authClient.signOut()}
                onConflict={(remote, reason) => setConflict({ remote, reason })}
                onDataRestored={reloadLocalData}
                onToast={showToast}
              />
            )}
          </AppShell>

          {activeSession && activeWorkoutExpanded && (
            <ActiveWorkoutOverlay
              session={activeSession}
              sessionExercises={activeSessionExs}
              sessionSets={activeSessionSets}
              allSessions={sessions}
              allSessionExercises={sessionExercises}
              allSessionSets={sessionSets}
              exercises={exercises}
              showRpeDefault={prefs.showRpeColumnDefault}
              restSoundEnabled={prefs.restSoundEnabled}
              quickWeightStepKg={prefs.quickWeightStepKg}
              hasSourceTemplateChanges={hasSourceTemplateChanges}
              timer={timer}
              socialClient={socialClient}
              onMinimize={() => setActiveWorkoutExpanded(false)}
              onDiscard={handleDiscardActive}
              onAddExercise={handleAddExerciseToActive}
              onSwapExercise={handleSwapExerciseInActive}
              onAddWarmupSets={handleAddWarmupSets}
              onToggleSuperset={handleToggleSuperset}
              onUpdateExerciseRest={handleUpdateExerciseRest}
              onCopyWeightToNext={handleCopyWeightToNext}
              onAddSet={handleAddSetToActive}
              onUpdateSet={handleUpdateSet}
              onDeleteSet={handleDeleteSet}
              onDeleteExercise={handleDeleteExerciseFromActive}
              onSaveExerciseNotes={handleSaveExerciseNotes}
              onToggleFavorite={handleToggleFavorite}
              onAdjustTimer={(delta) => void persistTimer(adjustTimerEnd(timer, delta))}
              onSkipTimer={() => void persistTimer(EMPTY_TIMER)}
              onFinish={handleFinishActive}
              onToast={showToast}
            />
          )}

          {conflict && (
            <ConfirmConflictModal
              remote={conflict.remote}
              reason={conflict.reason}
              busy={conflictBusy}
              onRestoreRemote={() => void handleResolveRestore()}
              onOverwriteRemote={() => void handleResolveOverwrite()}
              onCancel={() => setConflict(null)}
            />
          )}

          {undoBanner && (
            <div
              className="toast row-between"
              role="status"
              style={{ zIndex: 95, bottom: activeWorkoutExpanded ? 88 : undefined }}
            >
              <span>{undoBanner.label}</span>
              <button
                type="button"
                style={{ color: '#A7D96C', fontWeight: 900, minHeight: 32, padding: '0 8px' }}
                onClick={() => {
                  const fn = undoBanner.restore;
                  setUndoBanner(null);
                  if (undoTimerRef.current) window.clearTimeout(undoTimerRef.current);
                  void fn();
                }}
              >
                Desfazer
              </button>
            </div>
          )}

          {toast && !undoBanner && (
            <div className="toast" role="status" style={{ zIndex: 94 }}>
              {toast}
            </div>
          )}
        </>
      )}
    </ThemeProvider>
  );
}
