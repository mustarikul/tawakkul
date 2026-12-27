import type { PrayerLog, PrayerStatus, UserSettings, WaqtId } from './types';

export const DRIVE_BACKUP_FILENAME = 'tawakkul_backup_v1.json';
const DRIVE_FILES_URL = 'https://www.googleapis.com/drive/v3/files';
const DRIVE_UPLOAD_URL = 'https://www.googleapis.com/upload/drive/v3/files';

export interface DriveBackupMeta {
  id: string;
  name: string;
  modifiedTime: string;
  sizeBytes: number;
}

export interface UnifiedBackupPayload {
  schemaVersion: number;
  updatedAtMs: number;
  trackingStartDate: string;
  // Web-native structure
  log: PrayerLog;
  settings?: Partial<UserSettings>;
  // Android-interoperable structure (matches TawakkulBackup.kt)
  logs: Record<string, string>;
  cleared: string[];
}

export class DriveApiError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
    this.name = 'DriveApiError';
  }
}

const STATUS_TO_ANDROID: Record<PrayerStatus, string> = {
  in_time: 'In Time',
  qaza: 'Qaza',
  missed: 'Missed',
};

const ANDROID_TO_STATUS: Record<string, PrayerStatus> = {
  'In Time': 'in_time',
  'in_time': 'in_time',
  'IN_TIME': 'in_time',
  'Qaza': 'qaza',
  'qaza': 'qaza',
  'QAZA': 'qaza',
  'Missed': 'missed',
  'missed': 'missed',
  'MISSED': 'missed',
};

const VALID_WAQTS: WaqtId[] = ['fajr', 'dhuhr', 'asr', 'maghrib', 'isha'];

export function buildUnifiedBackupPayload(
  trackingStartDate: string,
  log: PrayerLog,
  settings: UserSettings
): UnifiedBackupPayload {
  const logs: Record<string, string> = {};
  const cleared: string[] = [];

  Object.entries(log).forEach(([dateKey, row]) => {
    if (!row || typeof row !== 'object') return;
    Object.entries(row).forEach(([waqt, val]) => {
      const upperWaqt = waqt.toUpperCase();
      const entryKey = `${dateKey}_${upperWaqt}`;
      if (val === 'blank') {
        cleared.push(entryKey);
      } else if (val && STATUS_TO_ANDROID[val]) {
        logs[entryKey] = STATUS_TO_ANDROID[val];
      }
    });
  });

  return {
    schemaVersion: 1,
    updatedAtMs: Date.now(),
    trackingStartDate,
    log,
    settings,
    logs,
    cleared,
  };
}

export function parseUnifiedBackupPayload(raw: unknown): {
  trackingStartDate?: string;
  log: PrayerLog;
  settings?: Partial<UserSettings>;
  recordCount: number;
} {
  if (!raw || typeof raw !== 'object') {
    throw new Error('Invalid backup format.');
  }
  const data = raw as Partial<UnifiedBackupPayload>;
  const mergedLog: PrayerLog = {};

  // Parse web-native map if present
  if (data.log && typeof data.log === 'object') {
    Object.entries(data.log).forEach(([dateKey, row]) => {
      if (!row || typeof row !== 'object') return;
      mergedLog[dateKey] = { ...(mergedLog[dateKey] || {}), ...row };
    });
  }

  // Merge Android logs map if present
  if (data.logs && typeof data.logs === 'object') {
    Object.entries(data.logs).forEach(([entryKey, statusVal]) => {
      const sep = entryKey.lastIndexOf('_');
      if (sep <= 0) return;
      const dateKey = entryKey.slice(0, sep);
      const waqt = entryKey.slice(sep + 1).toLowerCase() as WaqtId;
      if (!VALID_WAQTS.includes(waqt)) return;
      const mapped = ANDROID_TO_STATUS[String(statusVal)];
      if (mapped) {
        mergedLog[dateKey] = { ...(mergedLog[dateKey] || {}), [waqt]: mapped };
      }
    });
  }

  // Merge Android cleared array if present
  if (Array.isArray(data.cleared)) {
    data.cleared.forEach((entryKey) => {
      const key = String(entryKey);
      const sep = key.lastIndexOf('_');
      if (sep <= 0) return;
      const dateKey = key.slice(0, sep);
      const waqt = key.slice(sep + 1).toLowerCase() as WaqtId;
      if (!VALID_WAQTS.includes(waqt)) return;
      mergedLog[dateKey] = { ...(mergedLog[dateKey] || {}), [waqt]: 'blank' };
    });
  }

  let recordCount = 0;
  Object.values(mergedLog).forEach((row) => {
    recordCount += Object.keys(row || {}).length;
  });

  return {
    trackingStartDate:
      typeof data.trackingStartDate === 'string' && data.trackingStartDate.length > 0
        ? data.trackingStartDate
        : undefined,
    log: mergedLog,
    settings:
      data.settings && typeof data.settings === 'object'
        ? (data.settings as Partial<UserSettings>)
        : undefined,
    recordCount,
  };
}

export function countLogRecords(log: PrayerLog): number {
  let count = 0;
  Object.values(log).forEach((row) => {
    count += Object.keys(row || {}).length;
  });
  return count;
}

async function handleResponseError(res: Response, fallbackMsg: string): Promise<never> {
  let message = fallbackMsg;
  try {
    const json = (await res.json()) as { error?: { message?: string } };
    if (json?.error?.message) message = json.error.message;
  } catch {
    // Use fallback message
  }
  throw new DriveApiError(res.status, message);
}

export async function getDriveBackupMeta(accessToken: string): Promise<DriveBackupMeta | null> {
  const q = encodeURIComponent(`name='${DRIVE_BACKUP_FILENAME}' and trashed=false`);
  const url = `${DRIVE_FILES_URL}?spaces=appDataFolder&q=${q}&orderBy=modifiedTime%20desc&pageSize=5&fields=files(id,name,modifiedTime,size)`;
  const res = await fetch(url, {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!res.ok) {
    await handleResponseError(res, 'Could not check Google Drive backups.');
  }
  const data = (await res.json()) as {
    files?: Array<{ id: string; name: string; modifiedTime?: string; size?: string }>;
  };
  const file = data.files?.[0];
  if (!file) return null;
  return {
    id: file.id,
    name: file.name,
    modifiedTime: file.modifiedTime || new Date().toISOString(),
    sizeBytes: file.size ? Number(file.size) : 0,
  };
}

export async function uploadDriveBackup(
  accessToken: string,
  payload: UnifiedBackupPayload,
  existingFileId?: string | null
): Promise<DriveBackupMeta> {
  const jsonText = JSON.stringify(payload, null, 2);

  if (existingFileId) {
    const res = await fetch(
      `${DRIVE_UPLOAD_URL}/${encodeURIComponent(existingFileId)}?uploadType=media&fields=id,name,modifiedTime,size`,
      {
        method: 'PATCH',
        headers: {
          Authorization: `Bearer ${accessToken}`,
          'Content-Type': 'application/json; charset=UTF-8',
        },
        body: jsonText,
      }
    );
    if (!res.ok) {
      await handleResponseError(res, 'Could not update Google Drive backup.');
    }
    const updated = (await res.json()) as {
      id: string;
      name: string;
      modifiedTime?: string;
      size?: string;
    };
    return {
      id: updated.id,
      name: updated.name,
      modifiedTime: updated.modifiedTime || new Date().toISOString(),
      sizeBytes: updated.size ? Number(updated.size) : jsonText.length,
    };
  }

  const boundary = `tawakkul_${Date.now()}`;
  const metadata = JSON.stringify({
    name: DRIVE_BACKUP_FILENAME,
    parents: ['appDataFolder'],
    mimeType: 'application/json',
  });
  const body =
    `--${boundary}\r\n` +
    `Content-Type: application/json; charset=UTF-8\r\n\r\n` +
    `${metadata}\r\n` +
    `--${boundary}\r\n` +
    `Content-Type: application/json; charset=UTF-8\r\n\r\n` +
    `${jsonText}\r\n` +
    `--${boundary}--`;

  const res = await fetch(
    `${DRIVE_UPLOAD_URL}?uploadType=multipart&fields=id,name,modifiedTime,size`,
    {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${accessToken}`,
        'Content-Type': `multipart/related; boundary=${boundary}`,
      },
      body,
    }
  );
  if (!res.ok) {
    await handleResponseError(res, 'Could not save backup to Google Drive.');
  }
  const created = (await res.json()) as {
    id: string;
    name: string;
    modifiedTime?: string;
    size?: string;
  };
  return {
    id: created.id,
    name: created.name,
    modifiedTime: created.modifiedTime || new Date().toISOString(),
    sizeBytes: created.size ? Number(created.size) : jsonText.length,
  };
}

export async function downloadDriveBackup(
  accessToken: string,
  fileId: string
): Promise<unknown> {
  const res = await fetch(`${DRIVE_FILES_URL}/${encodeURIComponent(fileId)}?alt=media`, {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!res.ok) {
    await handleResponseError(res, 'Could not download backup from Google Drive.');
  }
  return res.json();
}

export async function deleteDriveBackup(accessToken: string, fileId: string): Promise<void> {
  const res = await fetch(`${DRIVE_FILES_URL}/${encodeURIComponent(fileId)}`, {
    method: 'DELETE',
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!res.ok && res.status !== 204) {
    await handleResponseError(res, 'Could not delete backup from Google Drive.');
  }
}

export function formatBytesCompact(bytes: number): string {
  if (!bytes || bytes <= 0) return '0 KB';
  if (bytes < 1024) return `${bytes} B`;
  const kb = bytes / 1024;
  if (kb < 1024) return `${kb.toFixed(1)} KB`;
  return `${(kb / 1024).toFixed(2)} MB`;
}
