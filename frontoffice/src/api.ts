import type { ApiError, Vehicle, VehicleInput } from './types';

export class RequestError extends Error {
  status: number;

  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(path, {
    ...init,
    headers: {
      Accept: 'application/json',
      ...(init?.body ? { 'Content-Type': 'application/json' } : {}),
      ...init?.headers,
    },
  });
  if (response.status === 204) {
    return undefined as T;
  }
  const text = await response.text();
  const body = text ? (JSON.parse(text) as T & ApiError) : undefined;
  if (!response.ok) {
    throw new RequestError(response.status, body?.mensaje || 'No se pudo completar la operación.');
  }
  return body as T;
}

export function listVehicles() {
  return request<Vehicle[]>('/api/vehicles');
}

export function createVehicle(input: VehicleInput) {
  return request<Vehicle>('/api/vehicles', { method: 'POST', body: JSON.stringify(input) });
}

export function updateVehicle(id: number, input: VehicleInput) {
  return request<Vehicle>(`/api/vehicles/${id}`, { method: 'PUT', body: JSON.stringify(input) });
}

export function deleteVehicle(id: number) {
  return request<void>(`/api/vehicles/${id}`, { method: 'DELETE' });
}

export function devLogin(perfil: 'ciudadano-a' | 'ciudadano-b') {
  return request<{ usuarioId: string; rol: string; empresaId: number | null }>(`/dev/login?perfil=${perfil}`, {
    method: 'POST',
  });
}
