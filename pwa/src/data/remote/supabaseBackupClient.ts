import {
  type BackupDataPayloadDto,
  type BackupManifestDto,
  type RemoteBackupMetadata,
  validateBackupDataPayload,
  validateBackupManifest,
} from './backupContract';
import type { RemoteResult, SupabaseAuthClient } from './supabaseAuthClient';

interface BackupMetadataRow {
  user_id: string;
  schema_version?: number;
  sessions_count?: number;
  media_count?: number;
  total_bytes?: number;
  manifest_sha256?: string;
  updated_at?: string;
}

export class SupabaseBackupClient {
  private readonly auth: SupabaseAuthClient;

  constructor(auth: SupabaseAuthClient) {
    this.auth = auth;
  }

  async fetchBackupMetadata(userId: string): Promise<RemoteResult<RemoteBackupMetadata | null>> {
    const res = await this.auth.authenticatedJson<BackupMetadataRow[]>(
      `/rest/v1/fit_user_backups?user_id=eq.${encodeURIComponent(userId)}&select=*`,
    );
    if (!res.ok) return res;
    const row = Array.isArray(res.data) ? res.data[0] : undefined;
    if (!row) return { ok: true, data: null };
    return {
      ok: true,
      data: {
        userId: row.user_id,
        schemaVersion: Number(row.schema_version ?? 1),
        sessionsCount: Number(row.sessions_count ?? 0),
        mediaCount: Number(row.media_count ?? 0),
        totalBytes: Number(row.total_bytes ?? 0),
        manifestSha256: String(row.manifest_sha256 ?? ''),
        updatedAtIso: String(row.updated_at ?? ''),
      },
    };
  }

  async upsertBackupManifestMetadata(params: {
    schemaVersion: number;
    sessionsCount: number;
    mediaCount: number;
    totalBytes: number;
    manifestSha256: string;
  }): Promise<RemoteResult<void>> {
    const res = await this.auth.authenticatedJson<unknown>(
      '/rest/v1/rpc/upsert_fit_user_backup_manifest',
      {
        method: 'POST',
        body: JSON.stringify({
          p_schema_version: params.schemaVersion,
          p_sessions_count: params.sessionsCount,
          p_media_count: params.mediaCount,
          p_total_bytes: params.totalBytes,
          p_manifest_sha256: params.manifestSha256,
        }),
      },
    );
    if (!res.ok) return res;
    return { ok: true, data: undefined };
  }

  async uploadObject(
    userId: string,
    relativePath: string,
    body: Blob | string,
    contentType: string,
  ): Promise<RemoteResult<void>> {
    const clean = relativePath.replace(/^\/+/, '');
    return this.auth.authenticatedBinary(
      `/storage/v1/object/fit-user-backups/${userId}/${clean}`,
      body,
      contentType,
      { 'x-upsert': 'true' },
    );
  }

  async downloadObject(userId: string, relativePath: string): Promise<RemoteResult<Blob>> {
    const clean = relativePath.replace(/^\/+/, '');
    return this.auth.authenticatedGetBytes(
      `/storage/v1/object/fit-user-backups/${userId}/${clean}`,
    );
  }

  async fetchRemoteManifest(userId: string): Promise<RemoteResult<BackupManifestDto | null>> {
    const blobRes = await this.downloadObject(userId, 'manifest.json');
    if (!blobRes.ok) {
      if (blobRes.kind === 'NOT_FOUND' || blobRes.status === 400) {
        return { ok: true, data: null };
      }
      return blobRes;
    }
    try {
      const text = await blobRes.data.text();
      return { ok: true, data: validateBackupManifest(JSON.parse(text)) };
    } catch (err) {
      return {
        ok: false,
        kind: 'PARSE',
        message: err instanceof Error ? err.message : 'Manifesto remoto inválido.',
      };
    }
  }

  async fetchRemoteDataPayload(userId: string): Promise<RemoteResult<BackupDataPayloadDto>> {
    const blobRes = await this.downloadObject(userId, 'data.json');
    if (!blobRes.ok) return blobRes;
    try {
      const text = await blobRes.data.text();
      return { ok: true, data: validateBackupDataPayload(JSON.parse(text)) };
    } catch (err) {
      return {
        ok: false,
        kind: 'PARSE',
        message: err instanceof Error ? err.message : 'Arquivo data.json remoto inválido.',
      };
    }
  }
}
