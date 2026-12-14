import { api } from '../api';

export interface OfflineFieldCheckIn {
  id: string;
  complaintId: number;
  checkInLat?: number;
  checkInLng?: number;
  note: string;
  queuedAt: string;
}

const STORAGE_KEY = 'civicpulse_offline_field_queue';

export function getOfflineFieldQueue(): OfflineFieldCheckIn[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as OfflineFieldCheckIn[]) : [];
  } catch {
    return [];
  }
}

export function enqueueOfflineFieldCheckIn(item: Omit<OfflineFieldCheckIn, 'id' | 'queuedAt'>): OfflineFieldCheckIn {
  const queue = getOfflineFieldQueue();
  const next: OfflineFieldCheckIn = {
    ...item,
    id: `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    queuedAt: new Date().toISOString(),
  };
  queue.push(next);
  localStorage.setItem(STORAGE_KEY, JSON.stringify(queue));
  return next;
}

export async function flushOfflineFieldQueue(): Promise<number> {
  const queue = getOfflineFieldQueue();
  if (queue.length === 0) return 0;

  const remaining: OfflineFieldCheckIn[] = [];
  let synced = 0;
  for (const item of queue) {
    try {
      await api.startFieldWork(item.complaintId, {
        checkInLat: item.checkInLat,
        checkInLng: item.checkInLng,
        note: `${item.note} [Synced from offline queue]`,
      });
      synced++;
    } catch {
      remaining.push(item);
    }
  }
  localStorage.setItem(STORAGE_KEY, JSON.stringify(remaining));
  return synced;
}
