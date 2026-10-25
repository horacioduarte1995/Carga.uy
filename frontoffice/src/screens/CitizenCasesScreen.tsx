import { useEffect, useState } from 'react';
import { listMyCases, messageOf, RequestError } from '../api';
import { caseStatusLabel, caseTypeLabel } from '../labels';
import type { CaseSummary } from '../types';

export function CitizenCasesScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [cases, setCases] = useState<CaseSummary[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    listMyCases()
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
        setError(messageOf(err, 'No se pudieron cargar los casos.'));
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
      <h2>Casos de fiscalización</h2>
      {error && <p className="error">{error}</p>}
      <table>
        <thead>
          <tr>
            <th>N°</th>
            <th>Tipo</th>
            <th>Estado</th>
            <th>Notificación</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          {loading && (
            <tr>
              <td colSpan={5}>Cargando…</td>
            </tr>
          )}
          {!loading && cases.length === 0 && !error && (
            <tr>
              <td colSpan={5}>No hay casos para tu empresa.</td>
            </tr>
          )}
          {cases.map((item) => (
            <tr key={item.id}>
              <td>{item.id}</td>
              <td>{caseTypeLabel(item.tipo)}</td>
              <td>{caseStatusLabel(item.estado)}</td>
              <td>{item.fechaNotificacion ?? ''}</td>
              <td>
                <a href={`#/casos/${item.id}`}>Ver</a>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}
