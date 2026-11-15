import { File } from 'expo-file-system';
import * as Linking from 'expo-linking';
import * as WebBrowser from 'expo-web-browser';
import { Platform } from 'react-native';
import { toPayload } from './queue';

WebBrowser.maybeCompleteAuthSession();

const host = Platform.OS === 'android' ? '10.0.2.2' : 'localhost';

export const API_ROOT = `http://${host}:8080`;

// El central arma el redirect con este mismo host. En Android es 10.0.2.2, que Keycloak tiene registrado.
const LOGIN_ROOT = API_ROOT;

export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.status = status;
  }
}

export async function loginWithKeycloak() {
  const returnUrl = Linking.createURL('auth');
  const start = `${LOGIN_ROOT}/login/keycloak?client=mobile&return=${encodeURIComponent(returnUrl)}`;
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
    throw new Error('Keycloak no devolvió el token.');
  }
  return token;
}

// gub.uy rechaza el cliente de prueba (invalid_client). Se vuelve a conectar si ID Uruguay lo acepta.
// export async function loginWithGubuy() {
//   const returnUrl = Linking.createURL('auth');
//   const start = `${LOGIN_ROOT}/login/gubuy?client=mobile&return=${encodeURIComponent(returnUrl)}`;
//   const result = await WebBrowser.openAuthSessionAsync(start, returnUrl);
//   if (result.type !== 'success' || !result.url) {
//     throw new Error('No se completó el ingreso.');
//   }
//   const error = queryValue(result.url, 'error');
//   if (error) {
//     throw new Error(error);
//   }
//   const token = queryValue(result.url, 'token');
//   if (!token) {
//     throw new Error('gub.uy no devolvió el token.');
//   }
//   return token;
// }

// Juan Perez, cédula 12345678, chofer del STP 4521. El central le emite el token de la API móvil.
export async function loginWithMock() {
  const response = await fetch(`${API_ROOT}/dev/login?perfil=chofer`, { method: 'POST' });
  const body = await readJson(response);
  if (!response.ok || !body.token) {
    throw new ApiError(body.mensaje || 'No se pudo ingresar con el chofer de prueba.', response.status);
  }
  return body.token;
}

export async function listAssignedTrips(token) {
  const response = await fetch(`${API_ROOT}/api/v1/mobile/trips/assigned`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  const body = await readJson(response);
  if (!response.ok) {
    throw new ApiError(body.error || 'No se pudieron cargar los viajes.', response.status);
  }
  return body;
}

export async function sendTripEvents(token, events) {
  const response = await fetch(`${API_ROOT}/api/v1/mobile/trip-events`, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ events: toPayload(events) }),
  });
  const body = await readJson(response);
  if (!response.ok) {
    throw new ApiError(body.error || 'No se pudo registrar el evento.', response.status);
  }
  return body.results ?? [];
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
  throw new ApiError(body.error || 'No se pudo subir la foto.', response.status);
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

async function readJson(response) {
  const text = await response.text();
  if (!text) {
    return {};
  }
  try {
    return JSON.parse(text);
  } catch {
    throw new ApiError('El central respondió algo que no es JSON.', response.status);
  }
}
