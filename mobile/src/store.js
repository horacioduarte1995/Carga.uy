import AsyncStorage from '@react-native-async-storage/async-storage';
import { File, Paths } from 'expo-file-system';

const TRIPS = 'carga.trips';
const QUEUE = 'carga.queue';
const TOKEN = 'carga.token';

export async function loadTrips() {
  return read(TRIPS, []);
}

export async function saveTrips(trips) {
  await AsyncStorage.setItem(TRIPS, JSON.stringify(trips));
}

export async function loadQueue() {
  return read(QUEUE, []);
}

export async function saveQueue(queue) {
  await AsyncStorage.setItem(QUEUE, JSON.stringify(queue));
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
  return queue;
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
