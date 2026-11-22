import * as Location from 'expo-location';
import { TRACKING_URL } from './config';
import { enqueuePosition, listPendingPositions, removePositions } from './db';
import { traceHeaders } from './trace';

export const REPORT_INTERVAL_MS = 60_000;

export async function reportCurrentPosition(licensePlate) {
  const coords = await readLocation();
  if (!coords) {
    return { ok: false, message: 'No hay ubicación. Activá el permiso y la simulación.' };
  }
  await enqueuePosition({
    id: uuid(),
    licensePlate,
    measuredAt: new Date().toISOString(),
    latitude: coords.latitude,
    longitude: coords.longitude,
  });
  return flushPositions();
}

export async function flushPositions() {
  const pending = await listPendingPositions();
  if (!TRACKING_URL) {
    return {
      ok: false,
      message: pending.length
        ? `${pending.length} en el teléfono. Falta EXPO_PUBLIC_TRACKING_URL.`
        : 'Falta EXPO_PUBLIC_TRACKING_URL, la dirección del nodo.',
    };
  }
  if (pending.length === 0) {
    return { ok: true, message: 'Sin posiciones pendientes.' };
  }
  try {
    const response = await fetch(`${TRACKING_URL}/positions`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', ...traceHeaders() },
      body: JSON.stringify(pending.map(toBody)),
    });
    if (response.status === 503) {
      return { ok: false, message: 'El nodo no confirmó. Quedaron en el teléfono.' };
    }
    const body = await readJson(response);
    if (response.status !== 202) {
      return { ok: false, message: body.error || 'No se pudo publicar la posición.' };
    }
    const rejected = new Set((body.rejected || []).map((item) => item.id).filter(Boolean));
    await removePositions(pending.map((item) => item.id));
    const accepted = body.accepted ?? pending.length - rejected.size;
    return {
      ok: rejected.size === 0,
      message: rejected.size
        ? `Publicadas ${accepted}. Rechazadas ${rejected.size}.`
        : accepted === 1
          ? 'Ubicación publicada.'
          : `${accepted} ubicaciones publicadas.`,
    };
  } catch {
    return { ok: false, message: `Sin señal. ${pending.length} posiciones quedaron en el teléfono.` };
  }
}

async function readLocation() {
  const permission = await Location.requestForegroundPermissionsAsync();
  if (!permission.granted) {
    return null;
  }
  const position = await Promise.race([
    Location.getCurrentPositionAsync({ accuracy: Location.Accuracy.High }),
    new Promise((resolve) => setTimeout(() => resolve(null), 8000)),
  ]);
  if (!position?.coords) {
    return null;
  }
  return { latitude: position.coords.latitude, longitude: position.coords.longitude };
}

function toBody(position) {
  return {
    id: position.id,
    licensePlate: position.licensePlate,
    measuredAt: position.measuredAt,
    coordinates: { latitude: position.latitude, longitude: position.longitude },
  };
}

async function readJson(response) {
  const text = await response.text();
  if (!text) {
    return {};
  }
  try {
    return JSON.parse(text);
  } catch {
    return {};
  }
}

function uuid() {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (char) => {
    const random = Math.floor(Math.random() * 16);
    const value = char === 'x' ? random : (random & 0x3) | 0x8;
    return value.toString(16);
  });
}
