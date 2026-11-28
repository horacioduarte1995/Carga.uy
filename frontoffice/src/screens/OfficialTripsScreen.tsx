import { useEffect, useState, type FormEvent } from 'react';
import { listOfficialTrips, loadCompanies, messageOf, RequestError, type TripQuery } from '../api';
import { hourInUruguay, waybillStatusLabel } from '../labels';
import type { CompanyOption, TripPage, TripSummary } from '../types';

const EMPTY: TripQuery = { status: 'IN_PROGRESS', desde: '', hasta: '', empresa: '', matricula: '', pagina: 1 };

function dayText(iso: string): string {
  const [year, month, day] = iso.split('-');
  if (!year || !month || !day) {
    return iso;
  }
  return `${day}/${month}/${year}`;
}

function positionText(trip: TripSummary): string {
  if (trip.latitud == null || trip.longitud == null) {
    return 'Sin posición';
  }
  const when = trip.ultimaPosicion ? ` · ${hourInUruguay(trip.ultimaPosicion)}` : '';
  return `${trip.latitud.toFixed(4)}, ${trip.longitud.toFixed(4)}${when}`;
}

export function OfficialTripsScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [draft, setDraft] = useState<TripQuery>(EMPTY);
  const [query, setQuery] = useState<TripQuery>(EMPTY);
  const [page, setPage] = useState<TripPage | null>(null);
  const [companies, setCompanies] = useState<CompanyOption[]>([]);
  const [companiesError, setCompaniesError] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    loadCompanies()
      .then((items) => {
        if (active) {
          setCompanies(items);
          setCompaniesError(null);
        }
      })
      .catch((err: unknown) => {
        if (active) {
          setCompanies([]);
          setCompaniesError(messageOf(err, 'No se pudieron cargar las empresas.'));
        }
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    let active = true;
    const load = () => {
      listOfficialTrips(query)
        .then((result) => {
          if (!active) {
            return;
          }
          setPage(result);
          setError(null);
        })
        .catch((err: unknown) => {
          if (!active) {
            return;
          }
          if (err instanceof RequestError && err.status === 401) {
            onSignedOut('La sesión venció. Entrá de nuevo.');
            return;
          }
          setError(messageOf(err, 'No se pudieron cargar los viajes.'));
        })
        .finally(() => {
          if (active) {
            setLoading(false);
          }
        });
    };
    setLoading(true);
    load();
    const timer = query.status === 'IN_PROGRESS' ? window.setInterval(load, 8000) : 0;
    return () => {
      active = false;
      if (timer) {
        window.clearInterval(timer);
      }
    };
  }, [query, onSignedOut]);

  function apply(event: FormEvent) {
    event.preventDefault();
    setQuery({ ...draft, pagina: 1 });
  }

  function tab(status: TripQuery['status']) {
    const next = { ...draft, status, pagina: 1 };
    setDraft(next);
    setQuery(next);
  }

  const trips = page?.viajes ?? [];
  const pageSize = Math.max(1, page?.tamano ?? 20);
  const total = page?.total ?? 0;
  const lastPage = Math.max(1, Math.ceil(total / pageSize));
  const from = total === 0 ? 0 : (query.pagina - 1) * pageSize + 1;
  const to = Math.min(query.pagina * pageSize, total);

  return (
    <>
      <h2>Viajes</h2>
      <div role="tablist" className="trip-tabs">
        <button type="button" role="tab" aria-selected={query.status === 'IN_PROGRESS'} onClick={() => tab('IN_PROGRESS')}>
          En curso
        </button>
        <button type="button" role="tab" aria-selected={query.status === 'FINISHED'} onClick={() => tab('FINISHED')}>
          Realizados
        </button>
      </div>
      <form className="trip-filters" onSubmit={apply}>
        <label>
          Desde
          <input type="date" value={draft.desde} onChange={(event) => setDraft({ ...draft, desde: event.target.value })} />
        </label>
        <label>
          Hasta
          <input type="date" value={draft.hasta} onChange={(event) => setDraft({ ...draft, hasta: event.target.value })} />
        </label>
        <label>
          Empresa
          <select value={draft.empresa} onChange={(event) => setDraft({ ...draft, empresa: event.target.value })}>
            <option value="">Todas</option>
            {companies.map((company) => (
              <option key={company.id} value={company.id}>
                {company.name}
              </option>
            ))}
          </select>
          {companiesError && <span className="error">{companiesError}</span>}
        </label>
        <label>
          Matrícula
          <input
            value={draft.matricula}
            onChange={(event) => setDraft({ ...draft, matricula: event.target.value })}
          />
        </label>
        <button type="submit">Filtrar</button>
      </form>
      {query.status === 'IN_PROGRESS' && <p className="note">Se actualiza cada 8 segundos.</p>}
      {error && <p className="error">{error}</p>}
      {loading && !page && <p>Cargando viajes…</p>}
      {page && (
        <p className="note">
          {page.total === 0
            ? 'No hay viajes con esos filtros.'
            : `${page.total} ${page.total === 1 ? 'viaje' : 'viajes'}.`}
        </p>
      )}
      {trips.length > 0 && (
        <table>
          <thead>
            <tr>
              <th>Guía</th>
              <th>Fecha</th>
              <th>Empresa</th>
              <th>Matrícula</th>
              <th>Recorrido</th>
              <th>Estado</th>
              <th>Última posición</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            {trips.map((trip) => (
              <tr key={trip.id}>
                <td>{trip.id}</td>
                <td>{dayText(trip.fecha)}</td>
                <td>{trip.empresa}</td>
                <td>{trip.matricula ?? '—'}</td>
                <td>
                  {trip.origen} → {trip.destino}
                </td>
                <td>{waybillStatusLabel(trip.estado)}</td>
                <td>
                  {positionText(trip)}
                  {trip.pesajesDesactualizados && <span className="warn-inline"> Pesajes atrasados</span>}
                </td>
                <td>
                  <a href={`#/viajes/${trip.id}`}>Ver</a>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      {page && total > 0 && (
        <div className="pager">
          <button
            type="button"
            disabled={loading || query.pagina <= 1}
            onClick={() => setQuery({ ...query, pagina: query.pagina - 1 })}
          >
            Anterior
          </button>
          <span>
            Viajes {from} a {to} de {total}
          </span>
          <button
            type="button"
            disabled={loading || query.pagina >= lastPage}
            onClick={() => setQuery({ ...query, pagina: query.pagina + 1 })}
          >
            Siguiente
          </button>
        </div>
      )}
    </>
  );
}
