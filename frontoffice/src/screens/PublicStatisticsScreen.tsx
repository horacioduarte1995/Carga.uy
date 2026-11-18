import { useMemo, useState, useEffect } from 'react';
import { messageOf, publicStatistics } from '../api';
import { SearchIcon, ShieldIcon } from '../icons';
import type { PublicStatisticRow, PublicStatistics } from '../types';

const PAGE = 8;

type SortKey = 'companies' | 'trips' | 'volumeKg';
type Period = 'month' | 'twelve' | 'five';

const CHART_TITLE: Record<string, string> = {
  week: 'Viajes por semana',
  month: 'Viajes por mes',
  year: 'Viajes por año',
};

const CLOSED_LABEL: Record<string, string> = {
  week: 'Semana cerrada',
  month: 'Mes cerrado',
  year: 'Año cerrado',
};

const OPEN_LABEL: Record<string, string> = {
  week: 'Semana en curso',
  month: 'Mes en curso',
  year: 'Año en curso',
};

function tonnes(volumeKg: number): string {
  return (volumeKg / 1000).toLocaleString('es-UY', { maximumFractionDigits: 1 });
}

function count(value: number): string {
  return value.toLocaleString('es-UY');
}

function sum(rows: PublicStatisticRow[], pick: (row: PublicStatisticRow) => number): number {
  return rows.reduce((total, row) => total + pick(row), 0);
}

function percent(part: number, total: number): string {
  if (total <= 0) {
    return '—';
  }
  return `${((part / total) * 100).toLocaleString('es-UY', { maximumFractionDigits: 1, minimumFractionDigits: 1 })} %`;
}

// AC020: estadísticas que no identifican empresa, vehículo ni chofer
export function PublicStatisticsScreen() {
  const [industry, setIndustry] = useState('');
  const [cargoType, setCargoType] = useState('');
  const [period, setPeriod] = useState<Period>('twelve');
  const [tab, setTab] = useState<'industry' | 'cargo'>('industry');
  const [query, setQuery] = useState('');
  const [sort, setSort] = useState<SortKey>('volumeKg');
  const [dir, setDir] = useState<'asc' | 'desc'>('desc');
  const [page, setPage] = useState(0);
  const [data, setData] = useState<PublicStatistics | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(null);
    publicStatistics(industry, cargoType, period)
      .then((loaded) => {
        if (active) {
          setData(loaded);
        }
      })
      .catch((err: unknown) => {
        if (active) {
          setData(null);
          setError(messageOf(err, 'No se pudo cargar el listado.'));
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [industry, cargoType, period]);

  const source = tab === 'industry' ? data?.byIndustry ?? [] : data?.byCargo ?? [];
  const rows = useMemo(() => {
    const text = query.trim().toLocaleLowerCase('es');
    const filtered = text
      ? source.filter((row) => row.label.toLocaleLowerCase('es').includes(text))
      : source.slice();
    const sign = dir === 'desc' ? -1 : 1;
    filtered.sort((a, b) => (a[sort] - b[sort]) * sign || a.label.localeCompare(b.label, 'es'));
    return filtered;
  }, [source, query, sort, dir]);

  const pages = Math.max(1, Math.ceil(rows.length / PAGE));
  const current = Math.min(page, pages - 1);
  const pageRows = rows.slice(current * PAGE, current * PAGE + PAGE);
  const trips = data ? sum(data.byIndustry.length > 0 ? data.byIndustry : data.byCargo, (row) => row.trips) : 0;
  const volume = data ? sum(data.byIndustry.length > 0 ? data.byIndustry : data.byCargo, (row) => row.volumeKg) : 0;
  const companies = data ? sum(data.byIndustry.length > 0 ? data.byIndustry : data.byCargo, (row) => row.companies) : 0;
  const volumeTotal = sum(source, (row) => row.volumeKg);
  const buckets = data?.byTime ?? [];
  const peakTrips = Math.max(1, ...buckets.filter((bucket) => bucket.published).map((bucket) => bucket.trips));
  const peakVolume = Math.max(1, ...source.map((row) => row.volumeKg));
  const grain = data?.grain ?? 'month';
  const noun = tab === 'industry' ? 'rubros' : 'tipos de carga';

  function showTab(next: 'industry' | 'cargo') {
    setTab(next);
    setQuery('');
    setPage(0);
  }

  function toggleSort(key: SortKey) {
    setDir(sort === key && dir === 'desc' ? 'asc' : 'desc');
    setSort(key);
    setPage(0);
  }

  function mark(key: SortKey): string {
    if (sort !== key) {
      return '';
    }
    return dir === 'desc' ? ' ↓' : ' ↑';
  }

  function ariaSort(key: SortKey): 'ascending' | 'descending' | 'none' {
    if (sort !== key) {
      return 'none';
    }
    return dir === 'desc' ? 'descending' : 'ascending';
  }

  return (
    <section className="dashboard">
      <div className="hero">
        <h2 className="page-title">Bienvenido a carga.uy</h2>
        <p className="lead">Gestor de transporte de carga del Uruguay</p>
      </div>
      <form className="filters" onSubmit={(event) => event.preventDefault()}>
        <label>
          Período
          <select value={period} aria-label="Período" onChange={(event) => { setPeriod(event.target.value as Period); setPage(0); }}>
            <option value="month">Último mes</option>
            <option value="twelve">Últimos 12 meses</option>
            <option value="five">Últimos 5 años</option>
          </select>
        </label>
        <label>
          Rubro
          <select value={industry} onChange={(event) => { setIndustry(event.target.value); setPage(0); }}>
            <option value="">Todos los rubros</option>
            {(data?.industries ?? []).map((name) => (
              <option key={name} value={name}>
                {name}
              </option>
            ))}
          </select>
        </label>
        <label>
          Tipo de carga
          <select value={cargoType} onChange={(event) => { setCargoType(event.target.value); setPage(0); }}>
            <option value="">Todos los tipos</option>
            {(data?.cargoTypes ?? []).map((name) => (
              <option key={name} value={name}>
                {name}
              </option>
            ))}
          </select>
        </label>
          <button
          type="button"
          className="linkish"
          onClick={() => { setIndustry(''); setCargoType(''); setPeriod('twelve'); setQuery(''); setPage(0); }}
        >
          Limpiar filtros
        </button>
      </form>
      {loading && <p className="status">Cargando…</p>}
      {error && <p className="error">{error}</p>}
      {data && !data.published && !loading && (
        <p className="error">Para proteger la privacidad de las empresas, este recorte no se muestra: hay menos de {data.threshold} empresas.</p>
      )}
      {data?.published && !loading && (
        <>
          <div className="kpis">
            <article className="kpi">
              <span>Viajes declarados</span>
              <strong>{count(trips)}</strong>
            </article>
            <article className="kpi">
              <span>Toneladas transportadas</span>
              <strong>{tonnes(volume)}</strong>
            </article>
            <article className="kpi">
              <span>Empresas con viajes</span>
              <strong>{count(companies)}</strong>
            </article>
          </div>
          <section className="panel" aria-labelledby="viajes-titulo">
            <div className="panel-head">
              <h3 id="viajes-titulo">{CHART_TITLE[grain] ?? 'Viajes en el tiempo'}</h3>
              <p className="legend">
                <span><i />{CLOSED_LABEL[grain] ?? 'Cerrado'}</span>
                <span><i className="current" />{OPEN_LABEL[grain] ?? 'En curso'}</span>
              </p>
            </div>
            <div className="bars" role="img" aria-label={buckets.filter((bucket) => bucket.published).map((bucket) => `${bucket.label} ${bucket.trips}`).join(', ')}>
              {buckets.map((bucket, index) => (
                <div className={bucket.current ? 'bar current' : 'bar'} key={`${bucket.label}-${index}`}>
                  {bucket.published && <em>{count(bucket.trips)}</em>}
                  <i
                    className={bucket.published ? undefined : 'empty'}
                    style={bucket.published ? { height: `${Math.max(4, Math.round((bucket.trips / peakTrips) * 140))}px` } : undefined}
                  />
                  <b>{bucket.label}</b>
                </div>
              ))}
            </div>
          </section>
          <section className="panel" aria-labelledby="detalle-titulo">
            <div className="detail-head">
              <div className="detail-tools">
                <h3 id="detalle-titulo">Detalle</h3>
                <div className="segment" role="group" aria-label="Agrupar por">
                  <button type="button" aria-pressed={tab === 'industry'} onClick={() => showTab('industry')}>
                    Por rubro
                  </button>
                  <button type="button" aria-pressed={tab === 'cargo'} onClick={() => showTab('cargo')}>
                    Por tipo de carga
                  </button>
                </div>
              </div>
              <div className="searchbox">
                <SearchIcon />
                <label className="sr" htmlFor="buscar-grupo">
                  {tab === 'industry' ? 'Buscar un rubro' : 'Buscar un tipo de carga'}
                </label>
                <input
                  id="buscar-grupo"
                  type="search"
                  value={query}
                  placeholder={tab === 'industry' ? 'Buscar un rubro' : 'Buscar un tipo de carga'}
                  onChange={(event) => { setQuery(event.target.value); setPage(0); }}
                />
              </div>
            </div>
            <div className="table-scroll">
              <table>
                <caption className="sr">Viajes y toneladas por {tab === 'industry' ? 'rubro' : 'tipo de carga'}</caption>
                <thead>
                  <tr>
                    <th scope="col">{tab === 'industry' ? 'Rubro' : 'Tipo de carga'}</th>
                    <th scope="col" aria-sort={ariaSort('companies')}>
                      <button type="button" onClick={() => toggleSort('companies')}>Empresas{mark('companies')}</button>
                    </th>
                    <th scope="col" aria-sort={ariaSort('trips')}>
                      <button type="button" onClick={() => toggleSort('trips')}>Viajes{mark('trips')}</button>
                    </th>
                    <th scope="col" aria-sort={ariaSort('volumeKg')}>
                      <button type="button" onClick={() => toggleSort('volumeKg')}>Toneladas{mark('volumeKg')}</button>
                    </th>
                    <th scope="col">Participación en toneladas</th>
                  </tr>
                </thead>
                <tbody>
                  {pageRows.map((row) => (
                    <tr key={row.label}>
                      <th scope="row">{row.label}</th>
                      <td>{count(row.companies)}</td>
                      <td>{count(row.trips)}</td>
                      <td>{tonnes(row.volumeKg)}</td>
                      <td>
                        <div className="share">
                          <i>
                            <b style={{ width: `${Math.max(1, Math.round((row.volumeKg / peakVolume) * 100))}%` }} />
                          </i>
                          <span>{percent(row.volumeKg, volumeTotal)}</span>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            {rows.length === 0 && (
              <p className="empty">No hay {noun} que coincidan con “{query}”.</p>
            )}
            <div className="pager">
              <p aria-live="polite">
                {rows.length === 0
                  ? 'Sin resultados'
                  : `Mostrando ${current * PAGE + 1} a ${Math.min(current * PAGE + PAGE, rows.length)} de ${rows.length} ${noun}`}
              </p>
              <nav aria-label="Páginas de la tabla">
                <button type="button" className="ghost" disabled={current === 0} onClick={() => setPage(current - 1)}>
                  Anterior
                </button>
                <button type="button" className="ghost" disabled={current >= pages - 1} onClick={() => setPage(current + 1)}>
                  Siguiente
                </button>
              </nav>
            </div>
          </section>
          <aside className="note">
            <ShieldIcon />
            <p>
              Para proteger los datos de cada empresa, solo se publican grupos de {data.threshold} empresas o más. Los
              grupos más chicos no se muestran.
            </p>
          </aside>
        </>
      )}
    </section>
  );
}
