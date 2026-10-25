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
}
