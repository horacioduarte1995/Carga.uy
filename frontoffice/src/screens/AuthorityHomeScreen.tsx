import { useEffect, useState, type FormEvent } from 'react';
import {
  downloadReport,
  getReportSummary,
  listCargoTypes,
  listLocalities,
  loadCompanies,
  messageOf,
  RequestError,
  type ReportFormat,
} from '../api';
import { caseTypeLabel, granularityLabel, percentText, periodLabel, reportTonnesText } from '../labels';
import type {
  CompanyOption,
  Granularity,
  InfractionBlock,
  NamedRef,
  ReportFilters,
  ReportSummary,
  ViolationType,
} from '../types';

const NO_WAYBILL_NOTE =
  'Viaje sin guía no tiene guía, así que no tiene tipo de carga ni departamento. Con esos filtros esa fila queda en 0; el período y la empresa sí la acotan.';

const GRANULARITIES: Granularity[] = ['DAY', 'WEEK', 'MONTH'];

const NO_FILTERS: ReportFilters = {
  cargoTypeId: '',
  companyId: '',
  department: '',
  from: '',
  to: '',
  granularity: 'DAY',
};

type Detail = 'companies' | 'vehicles' | 'trips' | 'volume';

function dateText(iso: string): string {
  const [year, month, day] = iso.split('-');
  if (!year || !month || !day) {
    return iso;
  }
  return `${day}/${month}/${year}`;
}

function countOf(block: InfractionBlock, type: ViolationType): number {
  return block.byType.find((item) => item.type === type)?.count ?? 0;
}

function saveFile(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

export function AuthorityHomeScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [draft, setDraft] = useState<ReportFilters>(NO_FILTERS);
  // Los filtros con los que se pidió el reporte que se ve: la agrupación define cómo se rotula el período
  const [applied, setApplied] = useState<ReportFilters>(NO_FILTERS);
  const [summary, setSummary] = useState<ReportSummary | null>(null);
  const [cargoTypes, setCargoTypes] = useState<NamedRef[]>([]);
  const [companies, setCompanies] = useState<CompanyOption[]>([]);
  const [departments, setDepartments] = useState<string[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [exporting, setExporting] = useState<ReportFormat | null>(null);

  useEffect(() => {
    let active = true;
    Promise.all([listCargoTypes(), listLocalities(), loadCompanies()])
      .then(([types, localities, companyOptions]) => {
        if (active) {
          setCargoTypes(types);
          setCompanies([...companyOptions].sort((a, b) => a.name.localeCompare(b.name, 'es')));
          setDepartments([...new Set(localities.map((locality) => locality.department))].sort());
        }
      })
      .catch((err: unknown) => {
        if (active) {
          setError(messageOf(err, 'No se pudieron cargar las opciones de los filtros.'));
        }
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    let active = true;
    setLoading(true);
    getReportSummary(applied)
      .then((report) => {
        if (active) {
          setSummary(report);
          setError(null);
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
        setError(messageOf(err, 'No se pudo cargar el reporte.'));
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [applied, onSignedOut]);

  function apply(event: FormEvent) {
    event.preventDefault();
    if (draft.from && draft.to && draft.from > draft.to) {
      setError('La fecha desde no puede ser posterior a la fecha hasta.');
      return;
    }
    setError(null);
    setApplied(draft);
  }

  function clear() {
    setError(null);
    setDraft(NO_FILTERS);
    setApplied(NO_FILTERS);
  }

  // Exporta lo que se ve: los filtros aplicados, no los que están escritos en la barra sin aplicar
  async function exportReport(format: ReportFormat) {
    setError(null);
    setExporting(format);
    try {
      const { blob, fileName } = await downloadReport(applied, format);
      saveFile(blob, fileName);
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut('La sesión venció. Entrá de nuevo.');
        return;
      }
      setError(messageOf(err, 'No se pudo descargar el reporte.'));
    } finally {
      setExporting(null);
    }
  }

  return (
    <>
      <h2>Reportes</h2>
      <form className="route-form" onSubmit={apply}>
        <label>
          Tipo de carga
          <select value={draft.cargoTypeId} onChange={(e) => setDraft({ ...draft, cargoTypeId: e.target.value })}>
            <option value="">Todos</option>
            {cargoTypes.map((type) => (
              <option key={type.id} value={type.id}>
                {type.name}
              </option>
            ))}
          </select>
        </label>
        <label>
          Empresa
          <select value={draft.companyId} onChange={(e) => setDraft({ ...draft, companyId: e.target.value })}>
            <option value="">Todas</option>
            {companies.map((company) => (
              <option key={company.id} value={company.id}>
                {company.name}
              </option>
            ))}
          </select>
        </label>
        <label>
          Departamento
          <select value={draft.department} onChange={(e) => setDraft({ ...draft, department: e.target.value })}>
            <option value="">Todos</option>
            {departments.map((department) => (
              <option key={department} value={department}>
                {department}
              </option>
            ))}
          </select>
        </label>
        <label>
          Desde
          <input type="date" value={draft.from} onChange={(e) => setDraft({ ...draft, from: e.target.value })} />
        </label>
        <label>
          Hasta
          <input type="date" value={draft.to} onChange={(e) => setDraft({ ...draft, to: e.target.value })} />
        </label>
        <label>
          Agrupar viajes por
          <select
            value={draft.granularity}
            onChange={(e) => setDraft({ ...draft, granularity: e.target.value as Granularity })}
          >
            {GRANULARITIES.map((granularity) => (
              <option key={granularity} value={granularity}>
                {granularityLabel(granularity)}
              </option>
            ))}
          </select>
        </label>
        <button type="submit">Aplicar</button>
        <button type="button" onClick={clear}>
          Limpiar
        </button>
      </form>
      <div className="actions">
        <button type="button" disabled={loading || exporting !== null} onClick={() => void exportReport('csv')}>
          {exporting === 'csv' ? 'Exportando…' : 'Exportar CSV'}
        </button>
        <button type="button" disabled={loading || exporting !== null} onClick={() => void exportReport('pdf')}>
          {exporting === 'pdf' ? 'Exportando…' : 'Exportar PDF'}
        </button>
        <span className="muted">Se exporta con los filtros aplicados.</span>
      </div>
      {error && <p className="error">{error}</p>}
      {loading && <p>Cargando…</p>}
      {summary && <Report summary={summary} granularity={applied.granularity} />}
    </>
  );
}

function Report({ summary, granularity }: { summary: ReportSummary; granularity: Granularity }) {
  const [detail, setDetail] = useState<Detail | null>(null);
  const trips = summary.trips.reduce((sum, item) => sum + item.trips, 0);
  const volume = summary.volumeByIndustry.reduce((sum, item) => sum + item.volume, 0);
  const { withWaybill, withoutWaybill, total } = summary.infractions;
  const companies = summary.enabled.companyRows ?? [];
  const vehicles = summary.enabled.vehicleRows ?? [];

  function toggle(next: Detail) {
    setDetail((current) => (current === next ? null : next));
  }

  return (
    <>
      <div className="cards">
        <button type="button" className={detail === 'companies' ? 'card is-open' : 'card'} onClick={() => toggle('companies')}>
          <span>Empresas habilitadas</span>
          <strong>{summary.enabled.companies}</strong>
          <small>A hoy. No depende de los filtros. Clic para ver cuáles.</small>
        </button>
        <button type="button" className={detail === 'vehicles' ? 'card is-open' : 'card'} onClick={() => toggle('vehicles')}>
          <span>Vehículos habilitados</span>
          <strong>{summary.enabled.vehicles}</strong>
          <small>A hoy. No depende de los filtros. Clic para ver cuáles.</small>
        </button>
        <button type="button" className={detail === 'trips' ? 'card is-open' : 'card'} onClick={() => toggle('trips')}>
          <span>Viajes finalizados</span>
          <strong>{trips}</strong>
          <small>Con los filtros aplicados. Clic para ver el período.</small>
        </button>
        <button type="button" className={detail === 'volume' ? 'card is-open' : 'card'} onClick={() => toggle('volume')}>
          <span>Volumen transportado (viajes finalizados)</span>
          <strong>{reportTonnesText(volume)} t</strong>
          <small>Con los filtros aplicados. Clic para ver el rubro.</small>
        </button>
        <div className="card">
          <span>Infracciones detectadas</span>
          {total ? (
            <strong>{total.detected}</strong>
          ) : (
            <small>
              Con guía: {withWaybill.detected} · Sin guía asociada: {withoutWaybill.detected}
            </small>
          )}
        </div>
        <div className="card">
          <span>Tasa de infracciones confirmadas</span>
          {total ? (
            <strong>{percentText(total.rate)}</strong>
          ) : (
            <small>
              Con guía: {percentText(withWaybill.rate)} · Sin guía asociada: {percentText(withoutWaybill.rate)}
            </small>
          )}
        </div>
      </div>

      {detail === 'companies' && (
        <>
          <h3>Empresas habilitadas</h3>
          <table>
            <thead>
              <tr>
                <th>Empresa</th>
                <th>Vehículos habilitados</th>
              </tr>
            </thead>
            <tbody>
              {companies.length === 0 && (
                <tr>
                  <td colSpan={2}>No hay empresas habilitadas a hoy.</td>
                </tr>
              )}
              {companies.map((company) => (
                <tr key={company.id}>
                  <td>{company.name}</td>
                  <td>{company.vehicles}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}

      {detail === 'vehicles' && (
        <>
          <h3>Vehículos habilitados</h3>
          <table>
            <thead>
              <tr>
                <th>Matrícula</th>
                <th>Empresa</th>
                <th>PNC vigente hasta</th>
                <th>ITV vigente hasta</th>
              </tr>
            </thead>
            <tbody>
              {vehicles.length === 0 && (
                <tr>
                  <td colSpan={4}>No hay vehículos habilitados a hoy.</td>
                </tr>
              )}
              {vehicles.map((vehicle) => (
                <tr key={vehicle.id}>
                  <td>{vehicle.licensePlate}</td>
                  <td>{vehicle.company}</td>
                  <td>{dateText(vehicle.pncValidUntil)}</td>
                  <td>{dateText(vehicle.itvValidUntil)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}

      {detail === 'trips' && (
        <>
          <h3>Viajes finalizados por período</h3>
          <table>
            <thead>
              <tr>
                <th>Período</th>
                <th>Viajes</th>
              </tr>
            </thead>
            <tbody>
              {summary.trips.length === 0 && (
                <tr>
                  <td colSpan={2}>Sin datos para los filtros elegidos.</td>
                </tr>
              )}
              {summary.trips.map((item) => (
                <tr key={item.period}>
                  <td>{periodLabel(item.period, granularity)}</td>
                  <td>{item.trips}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}

      {detail === 'volume' && (
        <>
          <h3>Volumen transportado (viajes finalizados) por rubro</h3>
          <table>
            <thead>
              <tr>
                <th>Rubro</th>
                <th>Volumen (t)</th>
              </tr>
            </thead>
            <tbody>
              {summary.volumeByIndustry.length === 0 && (
                <tr>
                  <td colSpan={2}>Sin datos para los filtros elegidos.</td>
                </tr>
              )}
              {summary.volumeByIndustry.map((item) => (
                <tr key={item.industryId}>
                  <td>{item.industry}</td>
                  <td>{reportTonnesText(item.volume)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}

      <h3>Infracciones por tipo</h3>
      <table>
        <thead>
          <tr>
            <th>Tipo</th>
            <th>Con guía</th>
            <th>Sin guía asociada</th>
            {total && <th>Total</th>}
          </tr>
        </thead>
        <tbody>
          {withWaybill.byType.map((item) => (
            <tr key={item.type}>
              <td>{caseTypeLabel(item.type)}</td>
              <td>{item.count}</td>
              <td>{countOf(withoutWaybill, item.type)}</td>
              {total && <td>{countOf(total, item.type)}</td>}
            </tr>
          ))}
          <tr>
            <th>Detectadas</th>
            <td>{withWaybill.detected}</td>
            <td>{withoutWaybill.detected}</td>
            {total && <td>{total.detected}</td>}
          </tr>
          <tr>
            <th>Confirmadas</th>
            <td>{withWaybill.confirmed}</td>
            <td>{withoutWaybill.confirmed}</td>
            {total && <td>{total.confirmed}</td>}
          </tr>
          <tr>
            <th>Tasa de confirmadas</th>
            <td>{percentText(withWaybill.rate)}</td>
            <td>{percentText(withoutWaybill.rate)}</td>
            {total && <td>{percentText(total.rate)}</td>}
          </tr>
        </tbody>
      </table>
      <p className="note">
        <strong>Sin guía asociada:</strong> {NO_WAYBILL_NOTE}
      </p>
    </>
  );
}
