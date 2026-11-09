import type { CaseStatus, PermitStatus, Role, ViolationType, WaybillStatus } from './types';

const ROLE: Partial<Record<Role, string>> = {
  CITIZEN: 'Ciudadano',
  DRIVER: 'Chofer',
  OFFICIAL: 'Funcionario',
  AUTHORITY: 'Autoridad',
  ADMIN: 'Administrador',
};

export function roleLabel(role: string): string {
  return ROLE[role as Role] ?? role;
}

const CASE_TYPE: Record<ViolationType, string> = {
  EXCESO_CARGA: 'Exceso de carga',
  VEHICULO_SIN_HABILITACION: 'Vehículo sin habilitación',
  VIAJE_SIN_GUIA: 'Viaje sin guía',
  DESVIO_DE_RUTA: 'Desvío de ruta',
};

const CASE_STATUS: Record<CaseStatus, string> = {
  DETECTADA: 'Detectada',
  NOTIFICADA: 'Notificada',
  EN_DESCARGO: 'En descargo',
  CONFIRMADA: 'Confirmada',
  DESESTIMADA: 'Desestimada',
};

export function caseTypeLabel(type: string): string {
  return CASE_TYPE[type as ViolationType] ?? type;
}

export function caseStatusLabel(status: string): string {
  return CASE_STATUS[status as CaseStatus] ?? status;
}

const WAYBILL_STATUS: Record<WaybillStatus, string> = {
  PENDING_ASSIGNMENT: 'Pendiente de asignación',
  ASSIGNED: 'Asignada',
  IN_PROGRESS: 'En curso',
  FINISHED: 'Finalizada',
};

export function waybillStatusLabel(status: string): string {
  return WAYBILL_STATUS[status as WaybillStatus] ?? status;
}

// El PNC es "el permiso" y la ITV "la inspección": cambia solo "vencido" o "vencida"
export function permitStatusLabel(status: PermitStatus, feminine = false): string {
  switch (status) {
    case 'VALID':
      return 'Vigente';
    case 'EXPIRING':
      return 'Por vencer';
    case 'EXPIRED':
      return feminine ? 'Vencida' : 'Vencido';
    case 'MISSING':
      return 'Sin dato';
  }
}

export function hourInUruguay(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return iso;
  }
  return date.toLocaleTimeString('es-UY', { timeZone: 'America/Montevideo', hour12: false });
}
