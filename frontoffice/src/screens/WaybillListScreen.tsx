import { useEffect, useMemo, useState } from 'react';
import { listWaybills, messageOf, RequestError } from '../api';
import { waybillStatusLabel } from '../labels';
import type { Waybill, WaybillStatus } from '../types';
import { tonnesText } from '../units';

const STATUS_ORDER: WaybillStatus[] = ['PENDING_ASSIGNMENT', 'ASSIGNED', 'IN_PROGRESS', 'FINISHED'];

type SortKey = 'date' | 'status';
type SortDir = 'asc' | 'desc';

function statusRank(status: string): number {
  const index = STATUS_ORDER.indexOf(status as WaybillStatus);
  return index < 0 ? STATUS_ORDER.length : index;
}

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
  const [sort, setSort] = useState<{ key: SortKey; dir: SortDir } | null>(null);

  const rows = useMemo(() => {
    if (!sort) {
      return waybills;
    }
    const sign = sort.dir === 'asc' ? 1 : -1;
    return [...waybills].sort((left, right) => {
      const byKey = sort.key === 'date'
        ? left.tripDate.localeCompare(right.tripDate)
        : statusRank(left.status) - statusRank(right.status);
      return byKey * sign || right.tripDate.localeCompare(left.tripDate) || left.id - right.id;
    });
  }, [waybills, sort]);

  function toggleSort(key: SortKey) {
    setSort((current) => {
      if (current?.key !== key) {
        return { key, dir: key === 'date' ? 'desc' : 'asc' };
      }
      return { key, dir: current.dir === 'asc' ? 'desc' : 'asc' };
    });
  }

  function ariaSort(key: SortKey): 'ascending' | 'descending' | 'none' {
    if (sort?.key !== key) {
      return 'none';
    }
    return sort.dir === 'asc' ? 'ascending' : 'descending';
  }

  function mark(key: SortKey): string {
    if (sort?.key !== key) {
      return '';
    }
    return sort.dir === 'asc' ? ' ↑' : ' ↓';
  }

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
      <table className="waybills">
        <thead>
          <tr>
            <th>ID</th>
            <th scope="col" aria-sort={ariaSort('date')}>
              <button type="button" className="sort" onClick={() => toggleSort('date')}>
                Fecha viaje{mark('date')}
              </button>
            </th>
            <th>Rubro</th>
            <th>Tipo carga</th>
            <th>Volumen (t)</th>
            <th>Origen</th>
            <th>Destino</th>
            <th scope="col" aria-sort={ariaSort('status')}>
              <button type="button" className="sort" onClick={() => toggleSort('status')}>
                Estado{mark('status')}
              </button>
            </th>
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
          {rows.map((waybill) => (
            <tr key={waybill.id}>
              <td>{waybill.id}</td>
              <td>{waybill.tripDate}</td>
              <td>{waybill.industry?.name ?? ''}</td>
              <td>{waybill.cargoType?.name ?? ''}</td>
              <td>{tonnesText(waybill.volume)}</td>
              <td>{waybill.origin}</td>
              <td>{waybill.destination}</td>
              <td>
                <span className={`state state-${waybill.status.toLowerCase().replaceAll('_', '-')}`}>
                  {waybillStatusLabel(waybill.status)}
                </span>
              </td>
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
