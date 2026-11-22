import AsyncStorage from '@react-native-async-storage/async-storage';
import { File, Paths } from 'expo-file-system';
import { loadAssignedTrips, saveAssignedTrips } from './db';

const TRIPS = 'carga.trips';
const QUEUE = 'carga.queue';
const TOKEN = 'carga.token';
const LOG = 'carga.log';
const DRIVER = 'carga.driver';

export async function loadTrips() {
  const stored = await loadAssignedTrips();
  if (stored.length > 0) {
    return stored;
  }
  const legacy = await read(TRIPS, []);
  if (legacy.length > 0) {
    await saveAssignedTrips(legacy);
    await AsyncStorage.removeItem(TRIPS);
  }
  return legacy;
}

export async function saveTrips(trips) {
  await saveAssignedTrips(trips);
}

export async function loadLog() {
  return read(LOG, []);
}

export async function loadQueue() {
  return read(QUEUE, []);
}

export async function saveQueue(queue) {
  await AsyncStorage.setItem(QUEUE, JSON.stringify(queue));
}

export async function loadDriverName() {
  return AsyncStorage.getItem(DRIVER);
}

export async function saveDriverName(name) {
  const text = String(name || '').trim();
  if (!text) {
    return;
  }
  await AsyncStorage.setItem(DRIVER, text);
}

export async function clearDriverName() {
  await AsyncStorage.removeItem(DRIVER);
}

export async function loadToken() {
  return AsyncStorage.getItem(TOKEN);
}

export async function saveToken(token) {
  if (token) {
    await AsyncStorage.setItem(TOKEN, token);
    return;
  }
  await AsyncStorage.removeItem(TOKEN);
}

export async function remember(event) {
  const queue = await loadQueue();
  const stored = { ...event };
  if (stored.photoUri) {
    stored.photoUri = keepPhoto(stored.id, stored.photoUri);
  }
  queue.push(stored);
  await saveQueue(queue);
  const log = await loadLog();
  log.push({ ...stored, synced: false });
  await AsyncStorage.setItem(LOG, JSON.stringify(log));
  return queue;
}

export async function syncLog(results, queue) {
  const rejected = new Set((results || []).filter((item) => item.result === 'REJECTED').map((item) => item.eventId));
  const waiting = new Set(queue.map((event) => event.id));
  const log = (await loadLog())
    .filter((event) => !rejected.has(event.id))
    .map((event) => ({ ...event, synced: !waiting.has(event.id) }));
  await AsyncStorage.setItem(LOG, JSON.stringify(log));
  return log;
}

function keepPhoto(id, uri) {
  try {
    const dest = new File(Paths.document, `${id}.jpg`);
    const source = new File(uri);
    if (typeof source.copySync === 'function') {
      source.copySync(dest);
    } else {
      source.copy(dest);
    }
    return dest.uri;
  } catch {
    return uri;
  }
}

async function read(key, fallback) {
  const raw = await AsyncStorage.getItem(key);
  if (!raw) {
    return fallback;
  }
  try {
    return JSON.parse(raw);
  } catch {
    return fallback;
  }
}
