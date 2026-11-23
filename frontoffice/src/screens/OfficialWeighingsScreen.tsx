import { useEffect, useState } from 'react';
import { listOfficialWeighings, messageOf, RequestError, type WeighingQuery } from '../api';
import type { WeighingPage } from '../types';
import { excessLabel, kilos, whenText } from './tripFormat';

const EMPTY: WeighingQuery = { desde: '', hasta: '', matricula: '', pagina: 1 };

export function OfficialWeighingsScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [draft, setDraft] = useState<WeighingQuery>(EMPTY);
  const [query, setQuery] = useState<WeighingQuery>(EMPTY);
  const [page, setPage] = useState<WeighingPage | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    setLoading(true);
    listOfficialWeighings(query)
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
        setError(messageOf(err, 'No se pudieron cargar los pesajes.'));
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [query, onSignedOut]);

  const rows = page?.pesajes ?? [];
  const stale = rows.some((row) => row.desactualizado);
  const pageSize = Math.max(1, page?.tamano ?? 20);
  const total = page?.total ?? 0;
  const lastPage = Math.max(1, Math.ceil(total / pageSize));
  const from = total === 0 ? 0 : (query.pagina - 1) * pageSize + 1;
  const to = Math.min(query.pagina * pageSize, total);

  return (
    <>
      <h2>Pesajes</h2>
      <form
        className="trip-filters"
        onSubmit={(event) => {
          event.preventDefault();
          setQuery({ ...draft, pagina: 1 });
        }}
      >
        <label>
          Desde
          <input type="date" value={draft.desde} onChange={(event) => setDraft({ ...draft, desde: event.target.value })} />
        </label>
        <label>
          Hasta
          <input type="date" value={draft.hasta} onChange={(event) => setDraft({ ...draft, hasta: event.target.value })} />
        </label>
        <label>
          Matrícula
          <input value={draft.matricula} onChange={(event) => setDraft({ ...draft, matricula: event.target.value })} />
        </label>
        <button type="submit">Filtrar</button>
      </form>
      {error && <p className="error">{error}</p>}
      {stale && (
        <p className="warn">Hay pesajes de viajes cuya última consulta a Balanzas no respondió. Lo guardado puede estar atrasado.</p>
      )}
      {loading && !page && <p>Cargando pesajes…</p>}
      {page && page.total === 0 && <p className="note">No hay pesajes guardados con esos filtros.</p>}
      {rows.length > 0 && (
        <table>
          <thead>
            <tr>
              <th>Matrícula</th>
              <th>Balanza</th>
              <th>Fecha</th>
              <th>Peso bruto</th>
              <th>Exceso</th>
              <th>Guía</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr key={row.id}>
                <td>{row.matricula}</td>
                <td>{row.balanza}</td>
                <td>{whenText(row.fecha)}</td>
                <td>{kilos(row.pesoBrutoKg)}</td>
                <td className={row.exceso ? 'excess' : undefined}>{excessLabel(row.exceso)}</td>
                <td>{row.guiaId ? <a href={`#/viajes/${row.guiaId}`}>{row.guiaId}</a> : '—'}</td>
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
            Pesajes {from} a {to} de {total}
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
