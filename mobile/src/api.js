import { File } from 'expo-file-system';
import { Platform } from 'react-native';

// El emulador ve a la PC como 10.0.2.2.
const host = Platform.OS === 'android' ? '10.0.2.2' : 'localhost';

export const API_ROOT = `http://${host}:8080`;

// gub.uy está caído. Mientras tanto el teléfono usa el token del chofer Juan Perez,
// que ya está cargado en la base. Para volver al ingreso real, descomentar loginWithGubuy.
export const DEMO_DRIVER_TOKEN = 'demo-chofer-juan-perez';

/*
import * as Linking from 'expo-linking';
import * as WebBrowser from 'expo-web-browser';

WebBrowser.maybeCompleteAuthSession();

const LOGIN_ROOT = 'http://localhost:8080';

export async function loginWithGubuy() {
  const returnUrl = Linking.createURL('auth');
  const start = `${LOGIN_ROOT}/login/gubuy?client=mobile&return=${encodeURIComponent(returnUrl)}`;
  const result = await WebBrowser.openAuthSessionAsync(start, returnUrl);
  if (result.type !== 'success' || !result.url) {
    throw new Error('No se completó el ingreso.');
  }
  const error = queryValue(result.url, 'error');
  if (error) {
    throw new Error(error);
  }
  const token = queryValue(result.url, 'token');
  if (!token) {
    throw new Error('gub.uy no devolvió el token.');
  }
  return token;
}

function queryValue(url, name) {
  const parsed = Linking.parse(url);
  const value = parsed.queryParams?.[name];
  if (typeof value === 'string' && value) {
    return value;
  }
  const match = new RegExp(`[?&]${name}=([^&]*)`).exec(url);
  return match ? decodeURIComponent(match[1].replace(/\+/g, ' ')) : null;
}
*/

export async function listAssignedTrips(token) {
  const response = await fetch(`${API_ROOT}/api/v1/mobile/trips/assigned`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  const body = await readJson(response);
  if (!response.ok) {
    throw new Error(body.error || 'No se pudieron cargar los viajes.');
  }
  return body;
}

export async function sendTripEvent(token, trip, type, description, hasPhoto = false) {
  const id = uuid();
  const response = await fetch(`${API_ROOT}/api/v1/mobile/trip-events`, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      events: [
        {
          id,
          tripId: trip.tripId,
          driverId: trip.driverId,
          knownTripVersion: trip.version,
          type,
          occurredAt: new Date().toISOString(),
          description: description || undefined,
          hasPhoto,
        },
      ],
    }),
  });
  const body = await readJson(response);
  if (!response.ok) {
    throw new Error(body.error || 'No se pudo registrar el evento.');
  }
  return { ...(body.results?.[0] ?? {}), eventId: id };
}

export async function uploadIncidentPhoto(token, eventId, uri) {
  const response = await fetch(`${API_ROOT}/api/v1/mobile/trip-events/${eventId}/photo`, {
    method: 'PUT',
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'image/jpeg',
    },
    body: new File(uri),
  });
  if (response.status === 204) {
    return;
  }
  const body = await readJson(response);
  throw new Error(body.error || 'No se pudo subir la foto.');
}

function uuid() {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (char) => {
    const random = Math.floor(Math.random() * 16);
    const value = char === 'x' ? random : (random & 0x3) | 0x8;
    return value.toString(16);
  });
}

async function readJson(response) {
  const text = await response.text();
  if (!text) {
    return {};
  }
  try {
    return JSON.parse(text);
  } catch {
    throw new Error('El central respondió algo que no es JSON.');
  }
}
