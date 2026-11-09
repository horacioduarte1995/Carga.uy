import type {
  ApiError,
  CaseDetail,
  CaseSummary,
  DevProfile,
  ResolutionDecision,
  AssignableDriver,
  AssignableVehicle,
  AddressMatch,
  Locality,
  NamedRef,
  Role,
  Assignment,
  BackofficeUser,
  Company,
  CompanyDetail,
  CompanyInput,
  InspectionParameters,
  PeripheralNode,
  PeripheralNodeKind,
  RouteCollection,
  Session,
  Vehicle,
  VehicleInput,
  VehiclePermit,
  Waybill,
  WaybillInput,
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

export async function backofficeLogin(username: string, password: string): Promise<Session> {
  await request('/api/backoffice/login', {
    method: 'POST',
    body: JSON.stringify({ username, password }),
  });
  const session = await getSession();
  if (!session) {
    throw new RequestError(401, 'No se pudo iniciar sesión.');
  }
  return session;
}

export function listBackofficeUsers() {
  return request<BackofficeUser[]>('/api/backoffice/users');
}

export function createBackofficeUser(input: {
  username: string;
  fullName: string;
  password: string;
  role: 'AUTHORITY' | 'ADMIN';
}) {
  return request<BackofficeUser>('/api/backoffice/users', { method: 'POST', body: JSON.stringify(input) });
}

export function updateBackofficeUserName(id: number, fullName: string) {
  return request<BackofficeUser>(`/api/backoffice/users/${id}`, {
    method: 'PUT',
    body: JSON.stringify({ fullName }),
  });
}

export function changeBackofficeUserRole(id: number, role: 'AUTHORITY' | 'ADMIN') {
  return request<BackofficeUser>(`/api/backoffice/users/${id}/role`, {
    method: 'PUT',
    body: JSON.stringify({ role }),
  });
}

export function setBackofficeUserActive(id: number, active: boolean) {
  return request<BackofficeUser>(`/api/backoffice/users/${id}/active`, {
    method: 'PUT',
    body: JSON.stringify({ active }),
  });
}

export function resetBackofficeUserPassword(id: number, password: string) {
  return request<void>(`/api/backoffice/users/${id}/password`, { method: 'PUT', body: JSON.stringify({ password }) });
}

export function listOfficialCompanies() {
  return request<Company[]>('/api/official/companies');
}

export function createOfficialCompany(input: CompanyInput) {
  return request<Company>('/api/official/companies', { method: 'POST', body: JSON.stringify(input) });
}

// RF-08: los vehículos de todas las empresas con el estado de su PNC y su ITV
export function listVehiclePermits() {
  return request<VehiclePermit[]>('/api/official/vehicles');
}

export function getOfficialCompany(id: number) {
  return request<CompanyDetail>(`/api/official/companies/${id}`);
}

export function assignCompanyUser(companyId: number, input: { nationalId: string; name: string; role: 'CITIZEN' | 'DRIVER' }) {
  return request<Assignment>(`/api/official/companies/${companyId}/users`, {
    method: 'POST',
    body: JSON.stringify(input),
  });
}

export function listOfficials() {
  return request<Assignment[]>('/api/backoffice/officials');
}

export function assignOfficial(input: { nationalId: string; name: string }) {
  return request<Assignment>('/api/backoffice/officials', { method: 'POST', body: JSON.stringify(input) });
}

export function listPeripheralNodes() {
  return request<PeripheralNode[]>('/api/backoffice/peripheral-nodes');
}

export function createPeripheralNode(input: {
  kind: PeripheralNodeKind;
  name: string;
  baseUrl: string;
  apiKey: string;
  enabled: boolean;
}) {
  return request<PeripheralNode>('/api/backoffice/peripheral-nodes', {
    method: 'POST',
    body: JSON.stringify(input),
  });
}

export function updatePeripheralNode(
  id: number,
  input: { name: string; baseUrl: string; apiKey: string; enabled: boolean },
) {
  return request<PeripheralNode>(`/api/backoffice/peripheral-nodes/${id}`, {
    method: 'PUT',
    body: JSON.stringify(input),
  });
}

export function deletePeripheralNode(id: number) {
  return request<void>(`/api/backoffice/peripheral-nodes/${id}`, { method: 'DELETE' });
}

export function getInspectionParameters() {
  return request<InspectionParameters>('/api/backoffice/inspection-parameters');
}

export function updateInspectionParameters(input: {
  defenseDeadlineDays: number;
  excessWeightTolerancePercent: number;
  routeDeviationToleranceMeters: number;
}) {
  return request<InspectionParameters>('/api/backoffice/inspection-parameters', {
    method: 'PUT',
    body: JSON.stringify(input),
  });
}

export async function devLogin(perfil: DevProfile): Promise<Session> {
  await request(`/dev/login?perfil=${perfil}`, { method: 'POST' });
  const session = await getSession();
  if (!session) {
    throw new RequestError(401, 'No se pudo iniciar sesión.');
  }
  return session;
}

export async function getSession(): Promise<Session | null> {
  try {
    return asSession(await request<SessionBody>('/api/session'));
  } catch (err) {
    if (err instanceof RequestError && err.status === 401) {
      return null;
    }
    throw err;
  }
}

export function listMyCases() {
  return request<CaseSummary[]>('/api/inspection/my-cases');
}

export function getMyCase(id: number) {
  return request<CaseDetail>(`/api/inspection/my-cases/${id}`);
}

export function registerDefense(id: number, texto: string) {
  return request<CaseDetail>(`/api/inspection/cases/${id}/defense`, {
    method: 'POST',
    body: JSON.stringify({ texto }),
  });
}

export function listWaybills() {
  return request<Waybill[]>('/api/waybills');
}

export function getWaybill(id: number) {
  return request<Waybill>(`/api/waybills/${id}`);
}

export function createWaybill(input: WaybillInput) {
  return request<Waybill>('/api/waybills', { method: 'POST', body: JSON.stringify(input) });
}

export function assignWaybill(id: number, vehicleId: number, driverId: number) {
  return request<Waybill>(`/api/waybills/${id}/assignment`, {
    method: 'POST',
    body: JSON.stringify({ vehicleId, driverId }),
  });
}

export function listIndustries() {
  return request<NamedRef[]>('/api/waybills/catalogs/industries');
}

export function listCargoTypes() {
  return request<NamedRef[]>('/api/waybills/catalogs/cargo-types');
}

export function listLocalities() {
  return request<Locality[]>('/api/waybills/catalogs/localities');
}

export function searchAddresses(locality: string, query: string) {
  const params = new URLSearchParams({ locality, q: query });
  return request<AddressMatch[]>(`/api/waybills/catalogs/addresses?${params}`);
}

export function listAuthorizedVehicles(waybillId: number) {
  return request<AssignableVehicle[]>(`/api/waybills/${waybillId}/authorized-vehicles`);
}

export function listDrivers() {
  return request<AssignableDriver[]>('/api/waybills/catalogs/drivers');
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

interface SessionBody {
  usuarioId?: string | null;
  rol?: string | null;
  empresaId?: number | null;
  nombre?: string | null;
  cedula?: string | null;
  aviso?: string | null;
}

function asSession(body: SessionBody): Session {
  const rol = body.rol == null || body.rol === '' ? null : asRole(body.rol);
  return {
    usuarioId: body.usuarioId ?? null,
    rol,
    empresaId: body.empresaId ?? null,
    nombre: body.nombre ?? null,
    cedula: body.cedula ?? null,
    needsCompany:
      body.empresaId == null && rol !== 'OFFICIAL' && rol !== 'AUTHORITY' && rol !== 'ADMIN',
    aviso: body.aviso ?? null,
  };
}

function asRole(value: string): Role {
  if (value === 'CITIZEN' || value === 'DRIVER' || value === 'OFFICIAL' || value === 'AUTHORITY' || value === 'ADMIN') {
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
