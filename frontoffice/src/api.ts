import type {
  ApiError,
  CaseDetail,
  CaseSummary,
  CompanyNotification,
  UnreadNotifications,
  InboxPage,
  InboxQuery,
  DevProfile,
  ResolutionDecision,
  AssignableDriver,
  AssignableVehicle,
  CompanyOption,
  AddressMatch,
  Locality,
  NamedRef,
  ReportFilters,
  ReportSummary,
  Role,
  Assignment,
  BackofficeUser,
  DirectoryPerson,
  Company,
  CompanyDetail,
  CompanyInput,
  CompanyProfileInput,
  InspectionParameters,
  PeripheralNode,
  PeripheralNodeKind,
  RouteCollection,
  Session,
  TripDetail,
  TripPage,
  Vehicle,
  VehicleInput,
  PublicPermit,
  PublicStatistics,
  PermitOverview,
  Waybill,
  WaybillInput,
  WeighingPage,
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
    cache: 'no-store',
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

export function getMyCompany() {
  return request<Company>('/api/company');
}

export function updateMyCompany(input: CompanyProfileInput) {
  return request<Company>('/api/company', { method: 'PUT', body: JSON.stringify(input) });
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

// RF-08: los totales y una página de empresas con cuántos vehículos tienen el PNC o la ITV
// vencidos, sin dato o por vencer. page empieza en 0
export function getPermitOverview(search: string, page: number) {
  const params = new URLSearchParams({ page: String(page) });
  if (search) {
    params.set('q', search);
  }
  return request<PermitOverview>(`/api/official/permits?${params}`);
}

export interface TripQuery {
  status: 'IN_PROGRESS' | 'FINISHED';
  desde: string;
  hasta: string;
  empresa: string;
  matricula: string;
  pagina: number;
}

export const LIST_PAGE_SIZE = 20;

export function listOfficialTrips(query: TripQuery) {
  const params = new URLSearchParams({
    status: query.status,
    pagina: String(query.pagina),
    tamano: String(LIST_PAGE_SIZE),
  });
  if (query.desde) {
    params.set('desde', query.desde);
  }
  if (query.hasta) {
    params.set('hasta', query.hasta);
  }
  if (query.empresa) {
    params.set('empresa', query.empresa);
  }
  if (query.matricula) {
    params.set('matricula', query.matricula);
  }
  return request<TripPage>(`/api/official/trips?${params}`);
}

export function getOfficialTrip(id: number) {
  return request<TripDetail>(`/api/official/trips/${id}`);
}

export interface WeighingQuery {
  desde: string;
  hasta: string;
  matricula: string;
  pagina: number;
}

export function listOfficialWeighings(query: WeighingQuery) {
  const params = new URLSearchParams({
    pagina: String(query.pagina),
    tamano: String(LIST_PAGE_SIZE),
  });
  if (query.desde) {
    params.set('desde', query.desde);
  }
  if (query.hasta) {
    params.set('hasta', query.hasta);
  }
  if (query.matricula) {
    params.set('matricula', query.matricula);
  }
  return request<WeighingPage>(`/api/official/weighings?${params}`);
}

// Consulta pública, sin sesión: RUT o Nro. de empresa
export function lookupPublicPermits(query: string) {
  const params = new URLSearchParams({ q: query });
  return request<PublicPermit>(`/api/public/permits?${params}`);
}

// Listado público, sin sesión. industry y cargoType vacíos no filtran.
export function publicStatistics(industry: string, cargoType: string, period: string) {
  const params = new URLSearchParams();
  if (industry) {
    params.set('industry', industry);
  }
  if (cargoType) {
    params.set('cargoType', cargoType);
  }
  if (period) {
    params.set('period', period);
  }
  const query = params.toString();
  return request<PublicStatistics>(`/api/public/statistics${query ? `?${query}` : ''}`);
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

export function listDirectory() {
  return request<DirectoryPerson[]>('/api/backoffice/directory');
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

export function listCompanyNotifications() {
  return request<CompanyNotification[]>('/api/inspection/notifications');
}

export function unreadCompanyNotifications() {
  return request<UnreadNotifications>('/api/inspection/notifications/unread');
}

export function markCompanyNotificationRead(id: number) {
  return request<CompanyNotification>(`/api/inspection/notifications/${id}/read`, { method: 'POST' });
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

export interface DriverTrip {
  id: number;
  tripDate: string;
  origin: string;
  destination: string;
  industry: string;
  cargoType: string;
  volume: number;
  status: string;
  licensePlate: string | null;
}

export function listDriverTrips() {
  return request<DriverTrip[]>('/api/driver/trips');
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

export function loadCompanies() {
  return request<Array<CompanyOption & { publicName?: string | null }>>('/api/official/companies').then((items) => {
    const list = Array.isArray(items) ? items : [];
    return list
      .flatMap((company) => {
        if (company == null || company.id == null) {
          return [];
        }
        const name = (company.name ?? company.publicName ?? '').trim();
        return name ? [{ id: company.id, name }] : [];
      })
      .sort((left, right) => left.name.localeCompare(right.name, 'es'));
  });
}

export async function linkCompany(companyId: number, role: Role) {
  return asSession(
    await request<SessionBody>('/api/profile/company', {
      method: 'POST',
      body: JSON.stringify({ companyId, role }),
    }),
  );
}

export function listInbox(query: InboxQuery) {
  const params = new URLSearchParams({ tab: query.tab });
  if (query.tipo) {
    params.set('tipo', query.tipo);
  }
  if (query.estado) {
    params.set('estado', query.estado);
  }
  if (query.empresaId) {
    params.set('empresaId', query.empresaId);
  }
  return request<InboxPage>(`/api/inspection/inbox?${params}`);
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

// Los mismos parámetros para el tablero y para la exportación
function reportParams(filters: ReportFilters): URLSearchParams {
  const params = new URLSearchParams({ granularity: filters.granularity });
  if (filters.cargoTypeId) {
    params.set('cargoTypeId', filters.cargoTypeId);
  }
  if (filters.department) {
    params.set('department', filters.department);
  }
  if (filters.from) {
    params.set('from', filters.from);
  }
  if (filters.to) {
    params.set('to', filters.to);
  }
  if (filters.vehicleCompanyId) {
    params.set('vehicleCompanyId', filters.vehicleCompanyId);
  }
  return params;
}

export function getReportSummary(filters: ReportFilters) {
  return request<ReportSummary>(`/api/reports/summary?${reportParams(filters)}`);
}

export type ReportFormat = 'csv' | 'pdf';

/** El archivo del reporte con los filtros dados, y el nombre que le puso el servidor. */
export async function downloadReport(
  filters: ReportFilters,
  format: ReportFormat,
  section?: 'companies' | 'vehicles',
): Promise<{ blob: Blob; fileName: string }> {
  const params = reportParams(section === 'vehicles' ? filters : { ...filters, vehicleCompanyId: '' });
  params.set('format', format);
  if (section) {
    params.set('section', section);
  }
  const response = await fetch(`/api/reports/export?${params}`, { headers: { Accept: '*/*' } });
  if (!response.ok) {
    // Los errores vienen como JSON, igual que en el resto de la API
    const text = await response.text();
    let body: ApiError | undefined;
    try {
      body = text ? (JSON.parse(text) as ApiError) : undefined;
    } catch {
      body = undefined;
    }
    throw new RequestError(response.status, body?.mensaje || body?.error || 'No se pudo descargar el reporte.');
  }
  const disposition = response.headers.get('Content-Disposition') ?? '';
  const fileName = /filename="([^"]+)"/.exec(disposition)?.[1] ?? `indicadores.${format}`;
  return { blob: await response.blob(), fileName };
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
