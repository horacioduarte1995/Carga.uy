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

// Usuario asociado por cédula. pending: todavía no entró con gub.uy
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
  vehiculoId: number | null;
  fechaNotificacion: string | null;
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
