import { sha256Hex } from '../../domain/calculators';
import type { MediaBlobRecord } from '../../domain/models';
import { db, ensurePreferences, isLocalUserDataEmpty, type AbacatudoFitDb } from '../db';
import {
  BACKUP_APP_ID,
  BACKUP_SCHEMA_VERSION,
  type BackupLocalSnapshot,
  type BackupManifestDto,
  type BackupMediaFileEntry,
  type RemoteBackupMetadata,
  computeMissingMediaUploads,
  fromBackupPayloadDto,
  hasRemoteConflict,
  toBackupPayloadDto,
} from './backupContract';
import type { SupabaseBackupClient } from './supabaseBackupClient';

export type BackupSyncOutcome =
  | { status: 'synced'; manifest: BackupManifestDto; uploadedMediaCount: number }
  | { status: 'conflict'; remote: RemoteBackupMetadata; reason: 'remote_changed' | 'local_empty' }
  | { status: 'offline'; message: string }
  | { status: 'error'; message: string };

export type RestoreOutcome =
  | { status: 'restored'; manifest: BackupManifestDto; downloadedMediaCount: number }
  | { status: 'no_backup' }
  | { status: 'offline'; message: string }
  | { status: 'error'; message: string };

const APP_VERSION_NAME = '1.8.0-pwa';

async function collectLocalSnapshot(database: AbacatudoFitDb): Promise<BackupLocalSnapshot> {
  const [
    preferences,
    exercises,
    exerciseMedia,
    templates,
    templateExercises,
    sessions,
    sessionExercises,
    sessionSets,
    bodyMeasurements,
    progressPhotos,
    pendingCheckins,
  ] = await Promise.all([
    ensurePreferences(database),
    database.exercises.toArray(),
    database.exerciseMedia.toArray(),
    database.templates.toArray(),
    database.templateExercises.toArray(),
    database.sessions.toArray(),
    database.sessionExercises.toArray(),
    database.sessionSets.toArray(),
    database.bodyMeasurements.toArray(),
    database.progressPhotos.toArray(),
    database.pendingCheckins.toArray(),
  ]);

  return {
    preferences,
    exercises,
    exerciseMedia,
    templates,
    templateExercises,
    sessions,
    sessionExercises,
    sessionSets,
    bodyMeasurements,
    progressPhotos,
    pendingCheckins,
  };
}

export class CloudBackupCoordinator {
  private readonly backupClient: SupabaseBackupClient;
  private readonly database: AbacatudoFitDb;
  private inFlight = false;

  constructor(backupClient: SupabaseBackupClient, database: AbacatudoFitDb = db) {
    this.backupClient = backupClient;
    this.database = database;
  }

  async checkRemoteStatus(userId: string): Promise<{
    remote: RemoteBackupMetadata | null;
    localEmpty: boolean;
    hasConflict: boolean;
    error?: string;
  }> {
    const [prefs, localEmpty, metaRes] = await Promise.all([
      ensurePreferences(this.database),
      isLocalUserDataEmpty(this.database),
      this.backupClient.fetchBackupMetadata(userId),
    ]);

    if (!metaRes.ok) {
      return {
        remote: null,
        localEmpty,
        hasConflict: false,
        error: metaRes.message,
      };
    }
    const remote = metaRes.data;
    const conflict = hasRemoteConflict(
      remote,
      prefs.lastSyncedManifestSha256,
      prefs.lastSyncedRemoteUpdatedAtIso,
    );
    return { remote, localEmpty, hasConflict: conflict };
  }

  async backupNow(userId: string, options: { forceOverwrite?: boolean } = {}): Promise<BackupSyncOutcome> {
    if (this.inFlight) {
      return { status: 'error', message: 'Sincronização já em andamento.' };
    }
    if (typeof navigator !== 'undefined' && navigator.onLine === false) {
      return { status: 'offline', message: 'Sem conexão. O backup será enviado quando voltar online.' };
    }
    this.inFlight = true;
    try {
      const snapshot = await collectLocalSnapshot(this.database);
      const localEmpty =
        snapshot.sessions.length === 0 &&
        snapshot.templates.length === 0 &&
        snapshot.bodyMeasurements.length === 0 &&
        snapshot.progressPhotos.length === 0;

      const metaRes = await this.backupClient.fetchBackupMetadata(userId);
      if (!metaRes.ok) {
        return metaRes.kind === 'OFFLINE'
          ? { status: 'offline', message: metaRes.message }
          : { status: 'error', message: metaRes.message };
      }

      const remoteMeta = metaRes.data;
      if (!options.forceOverwrite && remoteMeta) {
        if (localEmpty && (remoteMeta.sessionsCount > 0 || remoteMeta.mediaCount > 0)) {
          return { status: 'conflict', remote: remoteMeta, reason: 'local_empty' };
        }
        if (
          hasRemoteConflict(
            remoteMeta,
            snapshot.preferences.lastSyncedManifestSha256,
            snapshot.preferences.lastSyncedRemoteUpdatedAtIso,
          )
        ) {
          return { status: 'conflict', remote: remoteMeta, reason: 'remote_changed' };
        }
      }

      const remoteManifestRes = remoteMeta ? await this.backupClient.fetchRemoteManifest(userId) : null;
      const remoteMedia = remoteManifestRes && remoteManifestRes.ok && remoteManifestRes.data
        ? remoteManifestRes.data.mediaFiles
        : [];

      const localBlobs = await this.database.mediaBlobs.toArray();
      const mediaEntries: BackupMediaFileEntry[] = localBlobs.map((b) => ({
        relativePath: b.relativePath,
        sha256: b.sha256,
        sizeBytes: b.sizeBytes,
        contentType: b.mimeType || 'image/jpeg',
      }));

      const missingUploads = computeMissingMediaUploads(mediaEntries, remoteMedia);
      const blobsByPath = new Map(localBlobs.map((b) => [b.relativePath, b]));
      for (const entry of missingUploads) {
        const blobRec = blobsByPath.get(entry.relativePath);
        if (!blobRec) continue;
        const uploadRes = await this.backupClient.uploadObject(
          userId,
          entry.relativePath,
          blobRec.blob,
          entry.contentType,
        );
        if (!uploadRes.ok) {
          return uploadRes.kind === 'OFFLINE'
            ? { status: 'offline', message: uploadRes.message }
            : { status: 'error', message: `Falha ao enviar mídia ${entry.relativePath}: ${uploadRes.message}` };
        }
      }

      const payloadDto = toBackupPayloadDto(snapshot);
      const dataJson = JSON.stringify(payloadDto);
      const dataJsonSha256 = await sha256Hex(dataJson);

      const dataUpload = await this.backupClient.uploadObject(
        userId,
        'data.json',
        dataJson,
        'application/json',
      );
      if (!dataUpload.ok) {
        return dataUpload.kind === 'OFFLINE'
          ? { status: 'offline', message: dataUpload.message }
          : { status: 'error', message: dataUpload.message };
      }

      const totalMediaBytes = mediaEntries.reduce((acc, m) => acc + m.sizeBytes, 0);
      const checkinPhotoPaths = new Set<string>();
      for (const s of snapshot.sessions) {
        if (s.checkinLocalPhotoPath) checkinPhotoPaths.add(s.checkinLocalPhotoPath);
      }
      for (const c of snapshot.pendingCheckins) {
        if (c.localPhotoPath) checkinPhotoPaths.add(c.localPhotoPath);
      }

      const nowIso = new Date().toISOString();
      const manifest: BackupManifestDto = {
        schemaVersion: BACKUP_SCHEMA_VERSION,
        appId: BACKUP_APP_ID,
        exportedAtIso: nowIso,
        appVersionName: APP_VERSION_NAME,
        sessionsCount: snapshot.sessions.length,
        templatesCount: snapshot.templates.length,
        exercisesCount: snapshot.exercises.length,
        progressPhotosCount: snapshot.progressPhotos.length,
        checkinPhotosCount: checkinPhotoPaths.size,
        dataJsonSha256,
        totalMediaBytes,
        mediaFiles: mediaEntries,
        includesWorkouts: true,
        includesCheckins: true,
        includesBodyEvolution: true,
      };

      const manifestJson = JSON.stringify(manifest);
      const manifestSha256 = await sha256Hex(manifestJson);

      const manifestUpload = await this.backupClient.uploadObject(
        userId,
        'manifest.json',
        manifestJson,
        'application/json',
      );
      if (!manifestUpload.ok) {
        return manifestUpload.kind === 'OFFLINE'
          ? { status: 'offline', message: manifestUpload.message }
          : { status: 'error', message: manifestUpload.message };
      }

      const metaUpsert = await this.backupClient.upsertBackupManifestMetadata({
        schemaVersion: BACKUP_SCHEMA_VERSION,
        sessionsCount: manifest.sessionsCount,
        mediaCount: mediaEntries.length,
        totalBytes: totalMediaBytes + new Blob([dataJson]).size,
        manifestSha256,
      });
      if (!metaUpsert.ok) {
        return { status: 'error', message: metaUpsert.message };
      }

      const updatedMeta = await this.backupClient.fetchBackupMetadata(userId);
      await this.database.preferences.update('default', {
        lastSyncedManifestSha256: manifestSha256,
        lastSyncedAtIso: nowIso,
        lastSyncedRemoteUpdatedAtIso: updatedMeta.ok && updatedMeta.data ? updatedMeta.data.updatedAtIso : nowIso,
      });

      return { status: 'synced', manifest, uploadedMediaCount: missingUploads.length };
    } finally {
      this.inFlight = false;
    }
  }

  async restoreFromCloud(userId: string): Promise<RestoreOutcome> {
    if (this.inFlight) {
      return { status: 'error', message: 'Sincronização já em andamento.' };
    }
    if (typeof navigator !== 'undefined' && navigator.onLine === false) {
      return { status: 'offline', message: 'Sem conexão para restaurar da nuvem.' };
    }
    this.inFlight = true;
    try {
      const manifestRes = await this.backupClient.fetchRemoteManifest(userId);
      if (!manifestRes.ok) {
        return manifestRes.kind === 'OFFLINE'
          ? { status: 'offline', message: manifestRes.message }
          : { status: 'error', message: manifestRes.message };
      }
      if (!manifestRes.data) {
        return { status: 'no_backup' };
      }
      const manifest = manifestRes.data;
      const manifestSha256 = await sha256Hex(JSON.stringify(manifest));

      const dataRes = await this.backupClient.fetchRemoteDataPayload(userId);
      if (!dataRes.ok) {
        return dataRes.kind === 'OFFLINE'
          ? { status: 'offline', message: dataRes.message }
          : { status: 'error', message: dataRes.message };
      }

      const currentPrefs = await ensurePreferences(this.database);
      const restored = fromBackupPayloadDto(dataRes.data, currentPrefs);

      // Baixa apenas mídias ausentes ou com SHA diferente localmente
      const existingBlobs = await this.database.mediaBlobs.toArray();
      const existingByPath = new Map(existingBlobs.map((b) => [b.relativePath, b.sha256]));
      const downloadedBlobs: MediaBlobRecord[] = [];
      for (const entry of manifest.mediaFiles) {
        if (existingByPath.get(entry.relativePath) === entry.sha256) continue;
        const dl = await this.backupClient.downloadObject(userId, entry.relativePath);
        if (dl.ok) {
          downloadedBlobs.push({
            relativePath: entry.relativePath,
            sha256: entry.sha256,
            mimeType: entry.contentType || 'image/jpeg',
            sizeBytes: dl.data.size,
            blob: dl.data,
            createdAtEpochMs: Date.now(),
          });
        }
      }

      const metaRes = await this.backupClient.fetchBackupMetadata(userId);
      const remoteUpdatedAtIso = metaRes.ok && metaRes.data ? metaRes.data.updatedAtIso : manifest.exportedAtIso;

      await this.database.transaction(
        'rw',
        [
          this.database.exercises,
          this.database.exerciseMedia,
          this.database.templates,
          this.database.templateExercises,
          this.database.sessions,
          this.database.sessionExercises,
          this.database.sessionSets,
          this.database.bodyMeasurements,
          this.database.progressPhotos,
          this.database.pendingCheckins,
          this.database.mediaBlobs,
          this.database.preferences,
        ],
        async () => {
          if (restored.exercises.length > 0) await this.database.exercises.bulkPut(restored.exercises);
          await this.database.exerciseMedia.clear();
          if (restored.exerciseMedia.length > 0) await this.database.exerciseMedia.bulkPut(restored.exerciseMedia);

          await this.database.templates.clear();
          if (restored.templates.length > 0) await this.database.templates.bulkPut(restored.templates);

          await this.database.templateExercises.clear();
          if (restored.templateExercises.length > 0) {
            await this.database.templateExercises.bulkPut(restored.templateExercises);
          }

          await this.database.sessions.clear();
          if (restored.sessions.length > 0) await this.database.sessions.bulkPut(restored.sessions);

          await this.database.sessionExercises.clear();
          if (restored.sessionExercises.length > 0) {
            await this.database.sessionExercises.bulkPut(restored.sessionExercises);
          }

          await this.database.sessionSets.clear();
          if (restored.sessionSets.length > 0) await this.database.sessionSets.bulkPut(restored.sessionSets);

          await this.database.bodyMeasurements.clear();
          if (restored.bodyMeasurements.length > 0) {
            await this.database.bodyMeasurements.bulkPut(restored.bodyMeasurements);
          }

          await this.database.progressPhotos.clear();
          if (restored.progressPhotos.length > 0) await this.database.progressPhotos.bulkPut(restored.progressPhotos);

          await this.database.pendingCheckins.clear();
          if (restored.pendingCheckins.length > 0) {
            await this.database.pendingCheckins.bulkPut(restored.pendingCheckins);
          }

          if (downloadedBlobs.length > 0) await this.database.mediaBlobs.bulkPut(downloadedBlobs);

          await this.database.preferences.put({
            ...restored.preferences,
            lastSyncedManifestSha256: manifestSha256,
            lastSyncedAtIso: new Date().toISOString(),
            lastSyncedRemoteUpdatedAtIso: remoteUpdatedAtIso,
          });
        },
      );

      return { status: 'restored', manifest, downloadedMediaCount: downloadedBlobs.length };
    } finally {
      this.inFlight = false;
    }
  }
}
