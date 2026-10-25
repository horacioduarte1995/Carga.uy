import type {
  ApiError,
  CaseDetail,
  CaseSummary,
  DevProfile,
  ResolutionDecision,
  Role,
  RouteCollection,
  Session,
  Vehicle,
  VehicleInput,
} from './types';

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
    throw new RequestError(response.status, body?.mensaje || body?.error || 'No se pudo completar la operación.');
  }
  return body as T;
}

export function messageOf(err: unknown, fallback: string): string {
  return err instanceof Error ? err.message : fallback;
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

export async function devLogin(perfil: DevProfile): Promise<Session> {
  const body = await request<{ usuarioId: string; rol: string; empresaId: number | null }>(
    `/dev/login?perfil=${perfil}`,
    { method: 'POST' },
  );
  return { usuarioId: body.usuarioId, rol: asRole(body.rol), empresaId: body.empresaId };
}

export function listInbox() {
  return request<CaseSummary[]>('/api/inspection/inbox');
}

export function getCase(id: number) {
  return request<CaseDetail>(`/api/inspection/cases/${id}`);
}

export function resolveCase(id: number, decision: ResolutionDecision, fundamento: string, version: number) {
  return request<CaseDetail>(`/api/inspection/cases/${id}/resolution`, {
    method: 'POST',
    body: JSON.stringify({ decision, fundamento, version }),
  });
}

export async function getRoute(id: string): Promise<RouteCollection> {
  try {
    return asRoute(await request<unknown>(`/api/waybills/${encodeURIComponent(id)}/route`));
  } catch (err) {
    if (err instanceof RequestError) {
      if (err.status === 401) {
        throw new RequestError(401, 'La sesión venció. Entrá de nuevo como funcionario.');
      }
      if (err.status === 403) {
        throw new RequestError(403, 'Solo un funcionario puede ver la ruta de un viaje.');
      }
      if (err.status === 404) {
        throw new RequestError(404, `No existe la Guía ${id}.`);
      }
      if (err.message === 'No se pudo completar la operación.') {
        throw new RequestError(err.status, `El central respondió ${err.status}. Probá de nuevo.`);
      }
    }
    throw err;
  }
}

export async function logout() {
  const response = await fetch('/logout');
  if (!response.ok) {
    throw new RequestError(response.status, 'No se pudo cerrar la sesión.');
  }
}

/** La sesión no dice el rol. Vehículos identifica al ciudadano; la bandeja, al funcionario. */
export async function detectRole(): Promise<Role | null> {
  try {
    await listVehicles();
    return 'CITIZEN';
  } catch (err) {
    if (!(err instanceof RequestError)) {
      throw err;
    }
    if (err.status === 401) {
      return null;
    }
    if (err.status !== 403) {
      throw err;
    }
  }
  try {
    await listInbox();
    return 'OFFICIAL';
  } catch (err) {
    if (!(err instanceof RequestError)) {
      throw err;
    }
    if (err.status === 401) {
      return null;
    }
    if (err.status === 403) {
      return 'DRIVER';
    }
    throw err;
  }
}

function asRole(value: string): Role {
  if (value === 'CITIZEN' || value === 'DRIVER' || value === 'OFFICIAL') {
    return value;
  }
  throw new RequestError(400, 'El servidor devolvió un rol desconocido.');
}

function asRoute(body: unknown): RouteCollection {
  const value = typeof body === 'string' ? (JSON.parse(body) as unknown) : body;
  if (!value || typeof value !== 'object' || !Array.isArray((value as RouteCollection).features)) {
    throw new RequestError(502, 'La ruta no tiene el formato esperado.');
  }
  return value as RouteCollection;
}
