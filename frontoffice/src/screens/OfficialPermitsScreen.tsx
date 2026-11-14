import { useEffect, useState, type FormEvent } from 'react';
import { getPermitOverview, messageOf, RequestError } from '../api';
import type { PermitOverview } from '../types';

// En rojo o naranja si hay alguno; en cero, sin color
function Count({ value, tone }: { value: number; tone: 'expired' | 'expiring' }) {
  return <span className={value > 0 ? `permit permit-${tone}` : undefined}>{value}</span>;
}

// RF-08: el funcionario busca una empresa y ve cuántos de sus vehículos tienen el PNC o la ITV
// vencidos, sin dato o por vencer; el detalle de cada vehículo está en la ficha de la empresa.
// El central cuenta y pagina, así que con miles de empresas se traen 20 por vez.
export function OfficialPermitsScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [draft, setDraft] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [overview, setOverview] = useState<PermitOverview | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(null);
    getPermitOverview(search, page)
      .then((loaded) => {
        if (active) {
          setOverview(loaded);
        }
      })
      .catch((err: unknown) => {
        if (!active) {
          return;
        }
        if (err instanceof RequestError && err.status === 401) {
          onSignedOut('La sesión venció. Entrá de nuevo.');
          return;
        }
        setError(messageOf(err, 'No se pudieron cargar los permisos.'));
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [search, page, onSignedOut]);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSearch(draft.trim());
    setPage(0);
  }

  function showAll() {
    setDraft('');
    setSearch('');
    setPage(0);
  }

  const totals = overview?.totals;
  const matching = overview?.matchingCompanies ?? 0;
  const from = overview && matching > 0 ? overview.page * overview.pageSize + 1 : 0;
  const to = overview ? Math.min((overview.page + 1) * overview.pageSize, matching) : 0;

  return (
    <>
      <h2>Permisos y vehículos</h2>
      <p>
        Vigencia del Permiso Nacional de Circulación (PNC) y de la Inspección Técnica Vehicular (ITV) de los vehículos
        de cada empresa. Buscá una empresa y entrá a su ficha para ver cada vehículo. «Por vencer» quiere decir que vence
        en los próximos 30 días.
      </p>
      {totals && (
        <p>
          En total, <strong>{totals.vehicles}</strong> vehículos: <strong>{totals.upToDate}</strong> al día,{' '}
          <strong>{totals.expiring}</strong> por vencer y <strong>{totals.withProblems}</strong> con algún documento
          vencido o sin dato.
        </p>
      )}
      <form role="search" onSubmit={submit}>
        <label>
          Buscar empresa
          <input
            type="search"
            value={draft}
            maxLength={100}
            placeholder="Nombre, RUT, Nro. de empresa o matrícula"
            onChange={(event) => setDraft(event.target.value)}
          />
        </label>
        <div className="actions">
          <button type="submit">Buscar</button>
          {search && (
            <button type="button" onClick={showAll}>
              Ver todas
            </button>
          )}
        </div>
      </form>
      {error && <p className="error">{error}</p>}
      {!overview && !error && <p>Cargando…</p>}
      {overview && overview.companies.length === 0 && (
        <p>{search ? `No hay empresas que coincidan con «${search}».` : 'No hay empresas registradas.'}</p>
      )}
      {overview && overview.companies.length > 0 && (
        <>
          <table>
            <thead>
              <tr>
                <th>Empresa</th>
                <th>RUT</th>
                <th>Vehículos</th>
                <th>Vencidos o sin dato</th>
                <th>Por vencer</th>
              </tr>
            </thead>
            <tbody>
              {overview.companies.map((company) => (
                <tr key={company.companyId}>
                  <td>
                    <a href={`#/empresas/${company.companyId}`}>{company.name}</a>
                  </td>
                  <td>{company.rut}</td>
                  <td>{company.counts.vehicles}</td>
                  <td>
                    <Count value={company.counts.withProblems} tone="expired" />
                  </td>
                  <td>
                    <Count value={company.counts.expiring} tone="expiring" />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className="pager">
            <button type="button" disabled={loading || overview.page === 0} onClick={() => setPage(overview.page - 1)}>
              Anterior
            </button>
            <span>
              Empresas {from} a {to} de {matching}
              {search && ` que coinciden con «${search}»`}
            </span>
            <button type="button" disabled={loading || to >= matching} onClick={() => setPage(overview.page + 1)}>
              Siguiente
            </button>
          </div>
        </>
      )}
    </>
  );
}
