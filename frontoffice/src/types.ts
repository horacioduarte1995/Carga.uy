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

export type Role = 'CITIZEN' | 'DRIVER' | 'OFFICIAL';

export interface Session {
  usuarioId: string | null;
  rol: Role;
  empresaId: number | null;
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
}

export interface RouteCollection {
  type: 'FeatureCollection';
  features: RouteFeature[];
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
