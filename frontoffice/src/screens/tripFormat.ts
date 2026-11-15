export function dayText(iso: string): string {
  const [year, month, day] = iso.split('T')[0].split('-');
  if (!year || !month || !day) {
    return iso;
  }
  return `${day}/${month}/${year}`;
}

export function whenText(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return iso;
  }
  return new Intl.DateTimeFormat('es-UY', {
    dateStyle: 'short',
    timeStyle: 'short',
    timeZone: 'America/Montevideo',
  }).format(date);
}

export function kilos(value: number): string {
  return `${value.toLocaleString('es-UY', { maximumFractionDigits: 0 })} kg`;
}

export function excessLabel(value: boolean | null): string {
  if (value === true) {
    return 'Exceso';
  }
  if (value === false) {
    return 'Dentro del límite';
  }
  return 'Sin dato';
}
