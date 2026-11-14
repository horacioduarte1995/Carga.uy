/** Textos de la bandeja interna de la empresa. */
export const NOTICES = {
  title: 'Avisos',
  unread: (count: number) => (count === 1 ? '1 sin leer' : `${count} sin leer`),
  empty: 'No hay avisos para tu empresa.',
  loadError: 'No se pudieron cargar los avisos.',
  markRead: 'Marcar como leído',
  read: 'Leído',
  markError: 'No se pudo marcar el aviso como leído.',
  generated: 'Caso generado',
  defense: 'Descargo presentado',
  resolved: 'Caso resuelto',
} as const;
