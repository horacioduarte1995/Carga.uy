import { useEffect, useState } from 'react';
import { listInbox, messageOf, RequestError } from '../api';
import { caseStatusLabel, caseTypeLabel } from '../labels';
import type { CaseSummary } from '../types';

export function OfficialInboxScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [cases, setCases] = useState<CaseSummary[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    listInbox()
      .then((items) => {
        if (active) {
          setCases(items);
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
        setError(messageOf(err, 'No se pudo cargar la bandeja.'));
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

  return (
    <>
      <h2>Casos pendientes de resolución</h2>
      <p className="muted">En descargo, y notificados cuyo plazo de descargo ya venció.</p>
      {error && <p className="error">{error}</p>}
      <table>
        <thead>
          <tr>
            <th>N°</th>
            <th>Tipo</th>
            <th>Estado</th>
            <th>Notificación</th>
            <th>Empresa</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          {loading && (
            <tr>
              <td colSpan={6}>Cargando…</td>
            </tr>
          )}
          {!loading && cases.length === 0 && !error && (
            <tr>
              <td colSpan={6}>No hay casos pendientes.</td>
            </tr>
          )}
          {cases.map((item) => (
            <tr key={item.id}>
              <td>{item.id}</td>
              <td>{caseTypeLabel(item.tipo)}</td>
              <td>{caseStatusLabel(item.estado)}</td>
              <td>{item.fechaNotificacion ?? ''}</td>
              <td>{item.empresaId ?? ''}</td>
              <td>
                <a href={`#/caso/${item.id}`}>Abrir</a>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}
