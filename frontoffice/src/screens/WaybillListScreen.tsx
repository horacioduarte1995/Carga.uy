import { useEffect, useState } from 'react';
import { listWaybills, messageOf, RequestError } from '../api';
import { waybillStatusLabel } from '../labels';
import type { Waybill } from '../types';
import { tonnesText } from '../units';

function noticeOf(waybills: Waybill[], created: string | null, assigned: string | null): string | null {
  const id = assigned ?? created;
  if (!id) {
    return null;
  }
  return waybills.find((waybill) => String(waybill.id) === id)?.routeNotice ?? null;
}

export function WaybillListScreen({
  created,
  assigned,
  queryError,
  onSignedOut,
}: {
  created: string | null;
  assigned: string | null;
  queryError: string | null;
  onSignedOut: (message?: string) => void;
}) {
  const [waybills, setWaybills] = useState<Waybill[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    listWaybills()
      .then((items) => {
        if (active) {
          setWaybills(items);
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
        setError(messageOf(err, 'No se pudieron cargar las guías.'));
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
      <h2>Gestión de viajes de carga</h2>
      {created && <p className="ok">Guía #{created} creada (pendiente de asignación).</p>}
      {assigned && <p className="ok">Guía #{assigned} asignada correctamente.</p>}
      {noticeOf(waybills, created, assigned) && (
        <p className="error">{noticeOf(waybills, created, assigned)}</p>
      )}
      {queryError && <p className="error">{queryError}</p>}
      {error && <p className="error">{error}</p>}
      <table>
        <thead>
          <tr>
            <th>ID</th>
            <th>Fecha viaje</th>
            <th>Rubro</th>
            <th>Tipo carga</th>
            <th>Volumen (t)</th>
            <th>Origen</th>
            <th>Destino</th>
            <th>Estado</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          {loading && (
            <tr>
              <td colSpan={9}>Cargando…</td>
            </tr>
          )}
          {!loading && waybills.length === 0 && !error && (
            <tr>
              <td colSpan={9}>No hay guías. Creá una con Nueva guía.</td>
            </tr>
          )}
          {waybills.map((waybill) => (
            <tr key={waybill.id}>
              <td>{waybill.id}</td>
              <td>{waybill.tripDate}</td>
              <td>{waybill.industry?.name ?? ''}</td>
              <td>{waybill.cargoType?.name ?? ''}</td>
              <td>{tonnesText(waybill.volume)}</td>
              <td>{waybill.origin}</td>
              <td>{waybill.destination}</td>
              <td>{waybillStatusLabel(waybill.status)}</td>
              <td>
                {waybill.status === 'PENDING_ASSIGNMENT' && (
                  <a href={`#/guias/asignar?id=${waybill.id}`}>Asignar</a>
                )}
                {waybill.status === 'ASSIGNED' &&
                  `${waybill.vehicle?.licensePlate ?? ''} / ${waybill.driver?.name ?? ''}`}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}
