/** Lo que envía el alta y la modificación. */
export interface VehicleInput {
  licensePlate: string;
  brand: string;
  model: string;
  tareWeightKg: number;
  loadCapacityKg: number;
  configuration?: string;
  pncNumber?: string;
  pncValidUntil?: string;
  itvValidUntil?: string;
}

/** Lo que devuelve el listado y el detalle. */
export interface Vehicle extends VehicleInput {
  id: number;
  companyId: number;
}

export interface ApiError {
  codigo?: string;
  mensaje?: string;
  error?: string;
}

export type DevProfile = 'ciudadano-a' | 'ciudadano-b' | 'funcionario' | 'chofer';

export type Role = 'CITIZEN' | 'DRIVER' | 'OFFICIAL' | 'AUTHORITY' | 'ADMIN';

// RF-07: empresa transportista que gestiona el funcionario. name es la razón social
export interface Company {
  id: number;
  rut: string;
  name: string;
  publicName: string | null;
  registrationNumber: string | null;
  address: string | null;
}

export interface CompanyInput {
  rut: string;
  name: string;
  publicName: string;
  registrationNumber: string;
  address: string;
}

/** Lo que envía el ciudadano al editar su empresa. Sin RUT: el servidor no lo cambia. */
export interface CompanyProfileInput {
  name: string;
  publicName: string;
  registrationNumber: string;
  address: string;
}

// Usuario asociado por cédula. pending: todavía no entró con Keycloak
export interface Assignment {
  // Vacía en un funcionario cargado sin cédula, como el de las pruebas
  nationalId: string | null;
  name: string | null;
  role: Role;
  companyId: number | null;
  pending: boolean;
}

export interface CompanyDetail {
  company: Company;
  users: { id: number | null; name: string | null; nationalId: string | null; role: Role | null; pending: boolean }[];
  drivers: { id: number; name: string; nationalId: string }[];
  vehicles: VehiclePermit[];
  cases: { id: number; type: string; status: string; licensePlate: string | null; detectedAt: string | null }[];
}

// RF-08: estado de un PNC o una ITV al día de hoy. Por vencer: vence en los próximos 30 días
export type PermitStatus = 'VALID' | 'EXPIRING' | 'EXPIRED' | 'MISSING';

// Listado público (AC020). Cada fila junta al menos `threshold` empresas y no identifica a ninguna.
export interface PublicStatisticRow {
  label: string;
  companies: number;
  trips: number;
  volumeKg: number;
}

export interface PublicTimeBucket {
  label: string;
  trips: number;
  published: boolean;
  current: boolean;
}

export interface PublicStatistics {
  threshold: number;
  industry: string | null;
  cargoType: string | null;
  published: boolean;
  byIndustry: PublicStatisticRow[];
  byCargo: PublicStatisticRow[];
  industries: string[];
  cargoTypes: string[];
  period: string | null;
  grain: 'week' | 'month' | 'year' | null;
  from: string | null;
  to: string | null;
  byTime: PublicTimeBucket[];
}

// RF-08: vehículos por su peor documento. withProblems: alguno vencido o sin fecha; expiring:
// ninguno vencido pero alguno vence en los próximos 30 días; upToDate: el resto
export interface PermitCounts {
  vehicles: number;
  upToDate: number;
  expiring: number;
  withProblems: number;
}

export interface PermitCompanyRow {
  companyId: number;
  name: string;
  rut: string;
  counts: PermitCounts;
}

// Los totales son de todos los vehículos; companies, una página de las empresas que coinciden
export interface PermitOverview {
  totals: PermitCounts;
  companies: PermitCompanyRow[];
  matchingCompanies: number;
  page: number;
  pageSize: number;
}

// Consulta pública: una transportista y la vigencia del PNC y la ITV de sus vehículos
export interface PublicPermit {
  rut: string;
  name: string;
  publicName: string | null;
  registrationNumber: string | null;
  permitsCurrent: boolean;
  vehicles: VehiclePermit[];
}

export interface VehiclePermit {
  vehicleId: number;
  companyId: number;
  companyName: string;
  licensePlate: string;
  brand: string | null;
  model: string | null;
  pncNumber: string | null;
  pncValidUntil: string | null;
  pncStatus: PermitStatus;
  itvValidUntil: string | null;
  itvStatus: PermitStatus;
}

// RF-14: parámetros de fiscalización que cambia el administrador
export type PeripheralNodeKind = 'BALANZA' | 'TRACKING';

export interface PeripheralNode {
  id: number;
  kind: PeripheralNodeKind;
  name: string;
  baseUrl: string;
  apiKey: string | null;
  enabled: boolean;
}

export interface InspectionParameters {
  defenseDeadlineDays: number;
  excessWeightTolerancePercent: number;
  routeDeviationToleranceMeters: number;
  updatedBy: string | null;
  updatedAt: string | null;
}

export interface DirectoryPerson {
  nationalId: string | null;
  name: string | null;
  role: Role | null;
  companyId: number | null;
  companyName: string | null;
  pending: boolean;
}

export interface BackofficeUser {
  id: number;
  username: string;
  fullName: string | null;
  role: Role;
  active: boolean;
}

export interface Session {
  usuarioId: string | null;
  rol: Role | null;
  empresaId: number | null;
  nombre?: string | null;
  cedula?: string | null;
  /** Todavía no eligió empresa. El funcionario no tiene empresa y no entra acá. */
  needsCompany?: boolean;
  /** La PDI no respondió, o la cédula no está en la DNIC. El login igual quedó hecho. */
  aviso?: string | null;
}

export type ViolationType =
  | 'EXCESO_CARGA'
  | 'VEHICULO_SIN_HABILITACION'
  | 'VIAJE_SIN_GUIA'
  | 'DESVIO_DE_RUTA';

export type CaseStatus = 'DETECTADA' | 'NOTIFICADA' | 'EN_DESCARGO' | 'CONFIRMADA' | 'DESESTIMADA';

export type ResolutionDecision = 'CONFIRMAR' | 'DESESTIMAR';

export interface CaseSummary {
  id: number;
  tipo: ViolationType;
  estado: CaseStatus;
  version: number;
  empresaId: number | null;
  /** Razón social. Nula si no hay empresa o el nombre viene vacío. */
  empresa: string | null;
  vehiculoId: number | null;
  matricula: string | null;
  fechaNotificacion: string | null;
  /** Última resolución de la auditoría. Nula si el caso sigue abierto. */
  fechaResolucion: string | null;
  funcionario: string | null;
  /** Guía del viaje. Nula si el caso no tiene viaje. */
  guiaId: number | null;
  /** Último día inclusive del plazo, yyyy-MM-dd. Nulo sin fecha de notificación. */
  plazoHasta: string | null;
  /** Verdadero solo si está notificada y el plazo sigue abierto. */
  plazoVigente: boolean;
}

export type CompanyNotificationType = 'CASO_GENERADO' | 'DESCARGO_PRESENTADO' | 'CASO_RESUELTO';

export interface CompanyNotification {
  id: number;
  casoId: number;
  tipo: CompanyNotificationType;
  mensaje: string;
  creada: string;
  fechaLectura: string | null;
}

export interface UnreadNotifications {
  noLeidas: number;
}

export type InboxTab = 'bandeja' | 'resueltos';

export interface InboxQuery {
  tab: InboxTab;
  tipo: string;
  estado: string;
  empresaId: string;
}

export interface InboxPage {
  casos: CaseSummary[];
  bandeja: number;
  resueltos: number;
}

export interface CaseDetail extends CaseSummary {
  evidencia: string | null;
  descargo: string | null;
  fundamento: string | null;
}

export interface RouteCollection {
  type: 'FeatureCollection';
  features: RouteFeature[];
}

export interface TripSummary {
  id: number;
  estado: WaybillStatus;
  fecha: string;
  origen: string;
  destino: string;
  empresaId: number;
  empresa: string;
  matricula: string | null;
  latitud: number | null;
  longitud: number | null;
  ultimaPosicion: string | null;
  pesajesDesactualizados: boolean;
}

export interface TripPage {
  viajes: TripSummary[];
  total: number;
  pagina: number;
  tamano: number;
}

export interface WeighingRow {
  id: string;
  matricula: string;
  balanza: string;
  fecha: string;
  pesoBrutoKg: number;
  exceso: boolean | null;
  guiaId: number | null;
  desactualizado: boolean;
}

export interface WeighingPage {
  pesajes: WeighingRow[];
  total: number;
  pagina: number;
  tamano: number;
}

export interface RouteDeviationPoint {
  latitud: number;
  longitud: number;
  hora: string;
  metros: number;
}

export interface TripDetail extends TripSummary {
  pesajes: WeighingRow[];
  recorrida: string;
  prevista: string | null;
  desvios: RouteDeviationPoint[];
  toleranciaMetros: number;
}

export interface NamedRef {
  id: number;
  name: string;
}

// Origen y destino de la guía: sus coordenadas las usa el central para el desvío de ruta
export interface Locality extends NamedRef {
  department: string;
}

export type WaybillStatus = 'PENDING_ASSIGNMENT' | 'ASSIGNED' | 'IN_PROGRESS' | 'FINISHED';

export interface Waybill {
  id: number;
  tripDate: string;
  volume: number;
  origin: string;
  destination: string;
  originAddress?: string | null;
  destinationAddress?: string | null;
  status: WaybillStatus;
  routeNotice?: string | null;
  industry?: NamedRef | null;
  cargoType?: NamedRef | null;
  vehicle?: { licensePlate?: string | null } | null;
  driver?: { name?: string | null } | null;
}

/** Una dirección que Nominatim encontró dentro de la localidad. */
export interface AddressMatch {
  label: string;
  latitude: number;
  longitude: number;
}

export interface WaybillInput {
  industryId: number;
  cargoTypeId: number;
  volume: number;
  tripDate: string;
  origin: string;
  destination: string;
  originAddress: string;
  destinationAddress: string;
  originLatitude: number;
  originLongitude: number;
  destinationLatitude: number;
  destinationLongitude: number;
}

export interface AssignableVehicle {
  id: number;
  licensePlate: string;
  configuration?: string | null;
}

export interface AssignableDriver {
  id: number;
  name: string;
  nationalId: string;
}

export interface CompanyOption {
  id: number;
  name: string;
}

export type Granularity = 'DAY' | 'WEEK' | 'MONTH';

/** Filtros del tablero. Vacío es "todos". vehicleCompanyId solo recorta el listado de vehículos. */
export interface ReportFilters {
  cargoTypeId: string;
  department: string;
  from: string;
  to: string;
  granularity: Granularity;
  vehicleCompanyId: string;
}

export interface EnabledCompany {
  id: number;
  name: string;
  vehicles: number;
}

export interface EnabledVehicle {
  id: number;
  companyId: number;
  licensePlate: string;
  company: string;
  pncValidUntil: string;
  itvValidUntil: string;
}

export interface ReportTypeCount {
  type: ViolationType;
  count: number;
}

/** rate va de 0 a 1: confirmados sobre detectados. */
export interface InfractionBlock {
  byType: ReportTypeCount[];
  detected: number;
  confirmed: number;
  rate: number;
}

export interface ReportSummary {
  enabled: {
    companies: number;
    vehicles: number;
    companyRows?: EnabledCompany[];
    vehicleRows?: EnabledVehicle[];
  };
  /** period es el día, el lunes de la semana o el primer día del mes. */
  trips: { period: string; trips: number }[];
  /** volume está en kilos, como el de la guía. */
  volumeByIndustry: { industryId: number; industry: string; volume: number }[];
  infractions: {
    withWaybill: InfractionBlock;
    withoutWaybill: InfractionBlock;
    /** No viene si hay filtro de carga o de ubicación. */
    total?: InfractionBlock;
  };
}

export interface RouteFeature {
  type: 'Feature';
  id?: string | number;
  geometry?: {
    type?: string;
    coordinates?: [number, number];
  };
  properties?: {
    measuredAt?: string;
  };
}
