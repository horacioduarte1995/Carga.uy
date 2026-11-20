import { useEffect, useState } from 'react';
import { listCompanyNotifications, markCompanyNotificationRead, messageOf, RequestError } from '../api';
import { NOTICES } from '../noticeCopy';
import { Pager, slicePage } from '../pager';
import type { CompanyNotification, CompanyNotificationType } from '../types';

function when(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return date.toLocaleString('es-UY', { timeZone: 'America/Montevideo' });
}

function typeLabel(type: CompanyNotificationType): string {
  if (type === 'CASO_RESUELTO') {
    return NOTICES.resolved;
  }
  if (type === 'DESCARGO_PRESENTADO') {
    return NOTICES.defense;
  }
  return NOTICES.generated;
}

export function CompanyNoticesScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [notices, setNotices] = useState<CompanyNotification[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [marking, setMarking] = useState<number | null>(null);
  const [page, setPage] = useState(0);

  useEffect(() => {
    let active = true;
    listCompanyNotifications()
      .then((items) => {
        if (active) {
          setNotices(items);
        }
      })
      .catch((err: unknown) => {
        if (!active) {
          return;
        }
        if (err instanceof RequestError && err.status === 401) {
          onSignedOut(messageOf(err, 'La sesión venció. Entrá de nuevo.'));
          return;
        }
        setError(messageOf(err, NOTICES.loadError));
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [onSignedOut]);

  const unread = notices.filter((item) => item.fechaLectura == null).length;
  const visible = slicePage(notices, page);

  async function markRead(id: number) {
    setMarking(id);
    setError(null);
    try {
      const updated = await markCompanyNotificationRead(id);
      setNotices((current) => current.map((item) => (item.id === id ? updated : item)));
      window.dispatchEvent(new Event('carga:notices-changed'));
    } catch (err: unknown) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut(messageOf(err, 'La sesión venció. Entrá de nuevo.'));
        return;
      }
      setError(messageOf(err, NOTICES.markError));
    } finally {
      setMarking(null);
    }
  }

  return (
    <>
      <h2>
        {NOTICES.title}
        {!loading && !error ? ` (${NOTICES.unread(unread)})` : ''}
      </h2>
      {error && <p className="error">{error}</p>}
      <table>
        <thead>
          <tr>
            <th>Caso</th>
            <th>Tipo</th>
            <th>Mensaje</th>
            <th>Fecha</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          {loading && (
            <tr>
              <td colSpan={5}>Cargando…</td>
            </tr>
          )}
          {!loading && notices.length === 0 && !error && (
            <tr>
              <td colSpan={5}>{NOTICES.empty}</td>
            </tr>
          )}
          {visible.map((item) => (
            <tr key={item.id}>
              <td>{item.casoId}</td>
              <td>{typeLabel(item.tipo)}</td>
              <td>{item.mensaje}</td>
              <td>{when(item.creada)}</td>
              <td>
                {item.fechaLectura == null ? (
                  <button type="button" disabled={marking === item.id} onClick={() => void markRead(item.id)}>
                    {NOTICES.markRead}
                  </button>
                ) : (
                  NOTICES.read
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      <Pager page={page} total={notices.length} onPage={setPage} />
    </>
  );
}
