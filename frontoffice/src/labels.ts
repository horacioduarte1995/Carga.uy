import type { CaseStatus, Granularity, PermitStatus, Role, ViolationType, WaybillStatus } from './types';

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

function calendarDay(iso: string): string {
  const [year, month, day] = iso.split('T')[0].split('-');
  if (!year || !month || !day) {
    return iso;
  }
  return `${day}/${month}/${year}`;
}

/** El plazo lo calcula el servicio. Acá solo se elige el texto. */
export function caseDeadlineLabel(
  status: string,
  open: boolean,
  until: string | null,
): { text: string; tone: 'open' | 'expired' | 'plain' } {
  if (status === 'NOTIFICADA' && open && until) {
    return { text: `Vigente hasta ${calendarDay(until)}`, tone: 'open' };
  }
  if (status === 'NOTIFICADA') {
    return { text: 'Vencido', tone: 'expired' };
  }
  if (until) {
    return { text: `Hasta ${calendarDay(until)}`, tone: 'plain' };
  }
  return { text: '—', tone: 'plain' };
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

const GRANULARITY: Record<Granularity, string> = {
  DAY: 'Día',
  WEEK: 'Semana',
  MONTH: 'Mes',
};

export function granularityLabel(granularity: Granularity): string {
  return GRANULARITY[granularity];
}

const MONTHS = [
  'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
  'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre',
];

/** period llega como yyyy-MM-dd: el día, el lunes de la semana o el primer día del mes. */
export function periodLabel(period: string, granularity: Granularity): string {
  const [year, month, day] = period.split('-');
  const monthName = MONTHS[Number(month) - 1];
  if (!year || !day || !monthName) {
    return period;
  }
  if (granularity === 'MONTH') {
    return `${monthName} ${year}`;
  }
  const date = `${day}/${month}/${year}`;
  return granularity === 'WEEK' ? `Semana del ${date}` : date;
}

/**
 * El central guarda kilos: el reporte los muestra en toneladas, con un decimal y separador de
 * miles, igual que los archivos exportados. No usa tonnesText, que es de las pantallas de guías.
 */
export function reportTonnesText(kg: number): string {
  return (kg / 1000).toLocaleString('es-UY', { minimumFractionDigits: 1, maximumFractionDigits: 1 });
}

/** La tasa llega de 0 a 1. */
export function percentText(rate: number): string {
  return `${(rate * 100).toLocaleString('es-UY', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} %`;
}

export function hourInUruguay(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return iso;
  }
  return date.toLocaleTimeString('es-UY', { timeZone: 'America/Montevideo', hour12: false });
}
