import { useEffect, useId, useMemo, useState, type ReactNode } from 'react';
import {
  downloadReport,
  getReportSummary,
  listCargoTypes,
  listLocalities,
  messageOf,
  RequestError,
  type ReportFormat,
} from '../api';
import { caseTypeLabel, granularityLabel, percentText, periodLabel, reportTonnesText } from '../labels';
import { REPORT } from '../reportCopy';
import type {
  EnabledCompany,
  EnabledVehicle,
  Granularity,
  InfractionBlock,
  NamedRef,
  ReportFilters,
  ReportSummary,
  ViolationType,
} from '../types';

const GRANULARITIES: Granularity[] = ['DAY', 'WEEK', 'MONTH'];
const PAGE = 25;

type ScreenSection = 'reportes' | 'habilitados';
type EnabledList = 'empresas' | 'vehiculos';

const INITIAL: ReportFilters = {
  cargoTypeId: '',
  department: '',
  from: '',
  to: '',
  granularity: 'MONTH',
  vehicleCompanyId: '',
};

type DetailTab = 'companies' | 'vehicles';
type SortDir = 'asc' | 'desc';

function dateText(iso: string): string {
  const [year, month, day] = iso.split('-');
  if (!year || !month || !day) {
    return iso;
  }
  return `${day}/${month}/${year}`;
}

function integerText(value: number): string {
  return value.toLocaleString('es-UY');
}

function uruguayToday(): { year: number; month: number; day: number } {
  const iso = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'America/Montevideo',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(new Date());
  const [year, month, day] = iso.split('-').map(Number);
  return { year, month, day };
}

function isoDate(year: number, month: number, day: number): string {
  return `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
}

function lastDay(year: number, month: number): number {
  return new Date(Date.UTC(year, month, 0)).getUTCDate();
}

function shiftMonth(year: number, month: number, delta: number): { year: number; month: number } {
  const date = new Date(Date.UTC(year, month - 1 + delta, 1));
  return { year: date.getUTCFullYear(), month: date.getUTCMonth() + 1 };
}

function periodShortcut(kind: 'this' | 'previous' | 'last3' | 'year' | 'all'): Pick<ReportFilters, 'from' | 'to'> {
  if (kind === 'all') {
    return { from: '', to: '' };
  }
  const today = uruguayToday();
  if (kind === 'year') {
    return { from: isoDate(today.year, 1, 1), to: isoDate(today.year, 12, 31) };
  }
  if (kind === 'previous') {
    const previous = shiftMonth(today.year, today.month, -1);
    return {
      from: isoDate(previous.year, previous.month, 1),
      to: isoDate(previous.year, previous.month, lastDay(previous.year, previous.month)),
    };
  }
  const start = kind === 'last3' ? shiftMonth(today.year, today.month, -2) : today;
  return {
    from: isoDate(start.year, start.month, 1),
    to: isoDate(today.year, today.month, lastDay(today.year, today.month)),
  };
}

function showingText(filters: ReportFilters): string {
  if (!filters.from && !filters.to) {
    return `${REPORT.showing} ${REPORT.allHistory}`;
  }
  const from = filters.from ? dateText(filters.from) : REPORT.allHistory;
  const to = filters.to ? dateText(filters.to) : REPORT.allHistory;
  return `${REPORT.showing} ${from} a ${to}`;
}

function sameFilters(left: ReportFilters, right: ReportFilters): boolean {
  return (Object.keys(INITIAL) as (keyof ReportFilters)[]).every((key) => left[key] === right[key]);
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

function DownloadIcon() {
  return (
    <svg className="report-icon" viewBox="0 0 24 24" aria-hidden="true">
      <path d="M12 4v10m0 0 4-4m-4 4-4-4M5 19h14" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
    </svg>
  );
}

function CalendarIcon() {
  return (
    <svg className="report-icon" viewBox="0 0 24 24" aria-hidden="true">
      <rect x="4" y="5" width="16" height="15" rx="2" fill="none" stroke="currentColor" strokeWidth="1.8" />
      <path d="M8 3v4M16 3v4M4 10h16" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
    </svg>
  );
}

export function AuthorityHomeScreen({
  onSignedOut,
  section,
  lista,
}: {
  onSignedOut: (message?: string) => void;
  section: ScreenSection;
  lista: EnabledList;
}) {
  const [draft, setDraft] = useState<ReportFilters>(INITIAL);
  const [applied, setApplied] = useState<ReportFilters>(INITIAL);
  const [summary, setSummary] = useState<ReportSummary | null>(null);
  const [cargoTypes, setCargoTypes] = useState<NamedRef[]>([]);
  const [departments, setDepartments] = useState<string[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [attempt, setAttempt] = useState(0);
  const [exporting, setExporting] = useState<string | null>(null);
  const today = dateText(
    new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Montevideo' }).format(new Date()),
  );

  const rangeInverted = Boolean(draft.from && draft.to && draft.from > draft.to);

  useEffect(() => {
    if (section !== 'reportes') {
      return;
    }
    let active = true;
    Promise.all([listCargoTypes(), listLocalities()])
      .then(([types, localities]) => {
        if (!active) {
          return;
        }
        setCargoTypes(types);
        setDepartments([...new Set(localities.map((locality) => locality.department))].sort((a, b) => a.localeCompare(b, 'es')));
        setError((current) => (current === REPORT.optionsError ? null : current));
      })
      .catch((err: unknown) => {
        if (active) {
          setError((current) => (current === REPORT.rangeError ? current : messageOf(err, REPORT.optionsError)));
        }
      });
    return () => {
      active = false;
    };
  }, [attempt, section]);

  useEffect(() => {
    if (draft.from && draft.to && draft.from > draft.to) {
      setError(REPORT.rangeError);
      return;
    }
    const timer = window.setTimeout(() => {
      setError((current) => (current === REPORT.rangeError ? null : current));
      setApplied(draft);
    }, 300);
    return () => window.clearTimeout(timer);
  }, [draft]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    getReportSummary(applied)
      .then((report) => {
        if (active) {
          setSummary(report);
          setError((current) => (
            current === REPORT.rangeError || current === REPORT.optionsError ? current : null
          ));
        }
      })
      .catch((err: unknown) => {
        if (!active) {
          return;
        }
        if (err instanceof RequestError && err.status === 401) {
          onSignedOut(REPORT.session);
          return;
        }
        setError(messageOf(err, REPORT.loadError));
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [applied, attempt, onSignedOut]);

  function clear() {
    setDraft((current) => ({ ...INITIAL, vehicleCompanyId: current.vehicleCompanyId }));
  }

  function openDetail(next: DetailTab) {
    window.location.hash = next === 'vehicles' ? '#/habilitados?lista=vehiculos' : '#/habilitados';
  }

  async function exportReport(format: ReportFormat, section?: 'companies' | 'vehicles') {
    if (draft.from && draft.to && draft.from > draft.to) {
      return;
    }
    const key = section ? `${section}-${format}` : format;
    setExporting(key);
    try {
      const { blob, fileName } = await downloadReport(applied, format, section);
      saveFile(blob, fileName);
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut(REPORT.session);
        return;
      }
      setError(messageOf(err, REPORT.exportError));
    } finally {
      setExporting(null);
    }
  }

  const cargoName = cargoTypes.find((type) => String(type.id) === applied.cargoTypeId)?.name;
  const pending = !sameFilters(draft, applied);

  return (
    <div className="report">
      {section === 'reportes' && (
      <>
      <header className="report-header">
        <h2>{REPORT.title}</h2>
        <div className="report-exports">
          <p>{REPORT.complete}</p>
          <div>
            <button type="button" disabled={loading || exporting !== null || rangeInverted} onClick={() => void exportReport('csv')}>
              <DownloadIcon />
              {exporting === 'csv' ? REPORT.generating : REPORT.exportCsv}
            </button>
            <button type="button" disabled={loading || exporting !== null || rangeInverted} onClick={() => void exportReport('pdf')}>
              <DownloadIcon />
              {exporting === 'pdf' ? REPORT.generating : REPORT.exportPdf}
            </button>
          </div>
        </div>
      </header>

      <form className="report-filters" onSubmit={(event) => event.preventDefault()}>
        <div className="report-filter-row">
        <label>
          {REPORT.cargo}
          <select value={draft.cargoTypeId} onChange={(event) => setDraft({ ...draft, cargoTypeId: event.target.value })}>
            <option value="">{REPORT.all}</option>
            {cargoTypes.map((type) => (
              <option key={type.id} value={type.id}>
                {type.name}
              </option>
            ))}
          </select>
        </label>
        <label>
          {REPORT.department}
          <select value={draft.department} onChange={(event) => setDraft({ ...draft, department: event.target.value })}>
            <option value="">{REPORT.all}</option>
            {departments.map((department) => (
              <option key={department} value={department}>
                {department}
              </option>
            ))}
          </select>
        </label>
        <label>
          {REPORT.from}
          <input type="date" value={draft.from} onChange={(event) => setDraft({ ...draft, from: event.target.value })} />
        </label>
        <label>
          {REPORT.to}
          <input type="date" value={draft.to} onChange={(event) => setDraft({ ...draft, to: event.target.value })} />
        </label>
        <button type="button" onClick={clear}>{REPORT.clear}</button>
        </div>
        <div className="report-shortcuts" role="group" aria-label={REPORT.showing}>
          <button type="button" onClick={() => setDraft({ ...draft, ...periodShortcut('this') })}>{REPORT.thisMonth}</button>
          <button type="button" onClick={() => setDraft({ ...draft, ...periodShortcut('previous') })}>{REPORT.previousMonth}</button>
          <button type="button" onClick={() => setDraft({ ...draft, ...periodShortcut('last3') })}>{REPORT.last3}</button>
          <button type="button" onClick={() => setDraft({ ...draft, ...periodShortcut('year') })}>{REPORT.thisYear}</button>
          <button type="button" onClick={() => setDraft({ ...draft, ...periodShortcut('all') })}>{REPORT.allTime}</button>
        </div>
      </form>
      <p className="report-showing">{showingText(applied)}</p>
      <div className="report-chips">
        {cargoName && (
          <button type="button" onClick={() => setDraft({ ...draft, cargoTypeId: '' })}>
            {REPORT.cargo}: {cargoName} <span aria-hidden="true">×</span>
            <span className="report-sr">{REPORT.removeFilter}</span>
          </button>
        )}
        {applied.department && (
          <button type="button" onClick={() => setDraft({ ...draft, department: '' })}>
            {REPORT.department}: {applied.department} <span aria-hidden="true">×</span>
            <span className="report-sr">{REPORT.removeFilter}</span>
          </button>
        )}
        {(applied.from || applied.to) && (
          <button type="button" onClick={() => setDraft({ ...draft, from: '', to: '' })}>
            {dateText(applied.from) || '…'} – {dateText(applied.to) || '…'} <span aria-hidden="true">×</span>
            <span className="report-sr">{REPORT.removeFilter}</span>
          </button>
        )}
        {pending && <span className="report-pending">{REPORT.pending}</span>}
      </div>
      </>
      )}
      {section === 'habilitados' && (
        <header className="report-header">
          <div>
            <h2>{REPORT.detailTitle}</h2>
            <p className="report-showing">{REPORT.habilitadosLead}</p>
          </div>
        </header>
      )}

      {error && (
        <p className="error" role="alert">
          {error}{' '}
          <button type="button" onClick={() => setAttempt((value) => value + 1)}>{REPORT.retry}</button>
        </p>
      )}
      {loading && !summary && <ReportSkeleton />}
      {summary && section === 'reportes' && (
        <ReportBody
          summary={summary}
          filters={applied}
          today={today}
          onOpen={openDetail}
          onGranularity={(granularity) => setDraft({ ...draft, granularity })}
        />
      )}
      {summary && section === 'habilitados' && (
        <EnabledLists
          lista={lista}
          companies={summary.enabled.companyRows ?? []}
          vehicles={summary.enabled.vehicleRows ?? []}
          exporting={exporting}
          exportsLocked={rangeInverted}
          onExport={(format, list) => void exportReport(format, list)}
        />
      )}
    </div>
  );
}

function ReportSkeleton() {
  return (
    <div className="report-skeleton" aria-busy="true" aria-label={REPORT.loading}>
      <span />
      <span />
      <span />
      <span />
      <span />
    </div>
  );
}

function ReportBody({
  summary,
  filters,
  today,
  onOpen,
  onGranularity,
}: {
  summary: ReportSummary;
  filters: ReportFilters;
  today: string;
  onOpen: (tab: DetailTab) => void;
  onGranularity: (granularity: Granularity) => void;
}) {
  const trips = summary.trips.reduce((sum, item) => sum + item.trips, 0);
  const volume = summary.volumeByIndustry.reduce((sum, item) => sum + item.volume, 0);
  const headline = summary.infractions.total ?? summary.infractions.withWaybill;
  const [infractionsOpen, setInfractionsOpen] = useState(true);
  const infractionId = useId();

  return (
    <>
      <section className="report-block report-block-current">
        <h3>{REPORT.currentTitle}</h3>
        <div className="report-cards">
          <article className="report-card">
            <span>{REPORT.companies}</span>
            <strong>{integerText(summary.enabled.companies)}</strong>
            <small><CalendarIcon /> {REPORT.currentAsOf} {today}</small>
            <button type="button" className="report-link" title={REPORT.unaffected} onClick={() => onOpen('companies')}>
              {REPORT.seeDetail}
            </button>
          </article>
          <article className="report-card">
            <span>{REPORT.vehicles}</span>
            <strong>{integerText(summary.enabled.vehicles)}</strong>
            <small><CalendarIcon /> {REPORT.vehiclesAsOf} {today}</small>
            <button type="button" className="report-link" title={REPORT.unaffected} onClick={() => onOpen('vehicles')}>
              {REPORT.seeDetail}
            </button>
          </article>
        </div>
      </section>

      <section className="report-block report-block-activity">
        <h3>{REPORT.activityTitle}</h3>
        <div className="report-cards">
          <article className="report-card">
            <span>{REPORT.trips}</span>
            <strong>{integerText(trips)}</strong>
            <small>{REPORT.accordingToFilters}</small>
          </article>
          <article className="report-card">
            <span>{REPORT.volume}</span>
            <strong>{reportTonnesText(volume)} {REPORT.tonnesUnit}</strong>
            <small>{REPORT.accordingToFilters}</small>
            <small>{REPORT.finishedOnly}</small>
          </article>
          <article className="report-card report-card-wide">
            <span>{REPORT.infractionsTitle}</span>
            <strong>{integerText(headline.detected)}</strong>
            <small>{REPORT.detected}</small>
            <p className="report-rate">
              <span>{REPORT.rateLabel}</span>
              <strong>{percentText(headline.rate)}</strong>
            </p>
            <div className="report-meter" role="img" aria-label={`${REPORT.rateLabel}: ${percentText(headline.rate)}`}>
              <span style={{ width: `${Math.min(100, Math.max(0, headline.rate * 100))}%` }} />
            </div>
            <small>{REPORT.rateHelp}</small>
            <button
              type="button"
              className="report-link"
              aria-expanded={infractionsOpen}
              aria-controls={infractionId}
              onClick={() => setInfractionsOpen((open) => !open)}
            >
              {REPORT.byType} {infractionsOpen ? '▾' : '▸'}
            </button>
            {infractionsOpen && (
              <div id={infractionId}>
                <InfractionTypes block={headline} />
                <WaybillSplit summary={summary} />
              </div>
            )}
          </article>
        </div>
      </section>

      <section className="report-block report-block-activity">
        <h3>{REPORT.chartsTitle}</h3>
        <TripChart
          trips={summary.trips}
          granularity={filters.granularity}
          onGranularity={onGranularity}
        />
        <VolumeChart rows={summary.volumeByIndustry} />
      </section>
    </>
  );
}

function EnabledLists({
  lista,
  companies,
  vehicles,
  exporting,
  exportsLocked,
  onExport,
}: {
  lista: EnabledList;
  companies: EnabledCompany[];
  vehicles: EnabledVehicle[];
  exporting: string | null;
  exportsLocked: boolean;
  onExport: (format: ReportFormat, section?: 'companies' | 'vehicles') => void;
}) {
  return (
    <section className="report-detail">
      <div className="report-tabs" role="tablist">
        <button
          type="button"
          role="tab"
          aria-selected={lista === 'empresas'}
          onClick={() => { window.location.hash = '#/habilitados'; }}
        >
          {REPORT.companies}
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={lista === 'vehiculos'}
          onClick={() => { window.location.hash = '#/habilitados?lista=vehiculos'; }}
        >
          {REPORT.vehicles}
        </button>
      </div>
      {lista === 'empresas' && (
        <CompanyTable rows={companies} exporting={exporting} exportsLocked={exportsLocked} onExport={onExport} />
      )}
      {lista === 'vehiculos' && (
        <VehicleTable rows={vehicles} exporting={exporting} exportsLocked={exportsLocked} onExport={onExport} />
      )}
    </section>
  );
}

function InfractionTypes({ block }: { block: InfractionBlock }) {
  return (
    <div className="report-table-wrap">
      <table>
        <thead>
          <tr>
            <th>{REPORT.type}</th>
            <th>{REPORT.count}</th>
            <th>{REPORT.share}</th>
          </tr>
        </thead>
        <tbody>
          {block.byType.map((item) => (
            <tr key={item.type}>
              <td>{caseTypeLabel(item.type)}</td>
              <td>{integerText(item.count)}</td>
              <td>{block.detected === 0 ? percentText(0) : percentText(item.count / block.detected)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function WaybillSplit({ summary }: { summary: ReportSummary }) {
  const { withWaybill, withoutWaybill, total } = summary.infractions;
  return (
    <>
      <div className="report-table-wrap">
        <table>
          <thead>
            <tr>
              <th>{REPORT.type}</th>
              <th>{REPORT.withWaybill}</th>
              <th>{REPORT.withoutWaybill}</th>
              {total && <th>{REPORT.total}</th>}
            </tr>
          </thead>
          <tbody>
            {withWaybill.byType.map((item) => (
              <tr key={item.type}>
                <td>{caseTypeLabel(item.type)}</td>
                <td>{integerText(item.count)}</td>
                <td>{integerText(countOf(withoutWaybill, item.type))}</td>
                {total && <td>{integerText(countOf(total, item.type))}</td>}
              </tr>
            ))}
            <tr>
              <th>{REPORT.detectedRow}</th>
              <td>{integerText(withWaybill.detected)}</td>
              <td>{integerText(withoutWaybill.detected)}</td>
              {total && <td>{integerText(total.detected)}</td>}
            </tr>
            <tr>
              <th>{REPORT.confirmed}</th>
              <td>{integerText(withWaybill.confirmed)}</td>
              <td>{integerText(withoutWaybill.confirmed)}</td>
              {total && <td>{integerText(total.confirmed)}</td>}
            </tr>
            <tr>
              <th>{REPORT.rateRow}</th>
              <td>{percentText(withWaybill.rate)}</td>
              <td>{percentText(withoutWaybill.rate)}</td>
              {total && <td>{percentText(total.rate)}</td>}
            </tr>
          </tbody>
        </table>
      </div>
      <p className="note"><strong>{REPORT.noteTitle}</strong> {REPORT.note}</p>
    </>
  );
}

function TripChart({
  trips,
  granularity,
  onGranularity,
}: {
  trips: ReportSummary['trips'];
  granularity: Granularity;
  onGranularity: (granularity: Granularity) => void;
}) {
  const [asTable, setAsTable] = useState(false);
  const max = Math.max(1, ...trips.map((item) => item.trips));
  return (
    <div className="report-chart">
      <div className="report-chart-head">
        <h4>{REPORT.tripsChart}</h4>
        <label>
          {REPORT.groupBy}
          <select value={granularity} onChange={(event) => onGranularity(event.target.value as Granularity)}>
            {GRANULARITIES.map((item) => (
              <option key={item} value={item}>{granularityLabel(item)}</option>
            ))}
          </select>
        </label>
        <button type="button" aria-pressed={asTable} onClick={() => setAsTable((value) => !value)}>
          {asTable ? REPORT.asChart : REPORT.asTable}
        </button>
      </div>
      <p className="report-unit">{REPORT.tripsUnit}</p>
      {trips.length === 0 && <p>{REPORT.empty}</p>}
      {!asTable && trips.length > 0 && (
        <div className="report-vbars" role="img" aria-label={REPORT.tripsChart}>
          {trips.map((item) => (
            <div key={item.period} className="report-vbar" title={`${periodLabel(item.period, granularity)}: ${item.trips}`}>
              <span>{item.trips}</span>
              <i style={{ height: `${(item.trips / max) * 100}%` }} />
              <small>{periodLabel(item.period, granularity)}</small>
            </div>
          ))}
        </div>
      )}
      {asTable && (
        <SimpleTable
          headers={[REPORT.period, REPORT.tripCount]}
          rows={trips.map((item) => [periodLabel(item.period, granularity), integerText(item.trips)])}
        />
      )}
    </div>
  );
}

function VolumeChart({ rows }: { rows: ReportSummary['volumeByIndustry'] }) {
  const [asTable, setAsTable] = useState(false);
  const ordered = useMemo(
    () => [...rows].sort((left, right) => right.volume - left.volume),
    [rows],
  );
  const max = Math.max(1, ...ordered.map((item) => item.volume));
  return (
    <div className="report-chart">
      <div className="report-chart-head">
        <h4>{REPORT.volumeChart}</h4>
        <button type="button" aria-pressed={asTable} onClick={() => setAsTable((value) => !value)}>
          {asTable ? REPORT.asChart : REPORT.asTable}
        </button>
      </div>
      <p className="report-unit">{REPORT.volumeUnit}</p>
      {ordered.length === 0 && <p>{REPORT.empty}</p>}
      {!asTable && ordered.length > 0 && (
        <div className="report-hbars" role="img" aria-label={REPORT.volumeChart}>
          {ordered.map((item) => (
            <div key={item.industryId} title={`${item.industry}: ${reportTonnesText(item.volume)} ${REPORT.tonnesUnit}`}>
              <span>{item.industry}</span>
              <i style={{ width: `${(item.volume / max) * 100}%` }} />
              <strong>{reportTonnesText(item.volume)} {REPORT.tonnesUnit}</strong>
            </div>
          ))}
        </div>
      )}
      {asTable && (
        <SimpleTable
          headers={[REPORT.industry, REPORT.tonnes]}
          rows={ordered.map((item) => [item.industry, reportTonnesText(item.volume)])}
        />
      )}
    </div>
  );
}

function SimpleTable({ headers, rows }: { headers: string[]; rows: string[][] }) {
  if (rows.length === 0) {
    return <p>{REPORT.empty}</p>;
  }
  return (
    <div className="report-table-wrap">
      <table>
        <thead>
          <tr>{headers.map((header) => <th key={header}>{header}</th>)}</tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.join('|')}>
              {row.map((cell, index) => <td key={`${index}-${cell}`}>{cell}</td>)}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function pageSlice<T>(rows: T[], page: number): { current: number; pages: number; visible: T[] } {
  const pages = Math.max(1, Math.ceil(rows.length / PAGE));
  const current = Math.min(page, pages - 1);
  return { current, pages, visible: rows.slice(current * PAGE, current * PAGE + PAGE) };
}

function CompanyTable({
  rows,
  exporting,
  exportsLocked,
  onExport,
}: {
  rows: EnabledCompany[];
  exporting: string | null;
  exportsLocked: boolean;
  onExport: (format: ReportFormat, section?: 'companies' | 'vehicles') => void;
}) {
  const [query, setQuery] = useState('');
  const [sort, setSort] = useState<SortDir>('asc');
  const [page, setPage] = useState(0);
  const ordered = useMemo(() => {
    const text = query.trim().toLocaleLowerCase('es');
    const filtered = text
      ? rows.filter((company) => company.name.toLocaleLowerCase('es').includes(text))
      : rows;
    return [...filtered].sort((left, right) => left.name.localeCompare(right.name, 'es') * (sort === 'asc' ? 1 : -1));
  }, [rows, query, sort]);
  const { current, pages, visible } = pageSlice(ordered, page);
  return (
    <>
      <div className="report-vehicle-filter">
        <label>
          {REPORT.companySearch}
          <input
            type="search"
            value={query}
            onChange={(event) => { setQuery(event.target.value); setPage(0); }}
          />
        </label>
        <ListExports section="companies" exporting={exporting} exportsLocked={exportsLocked} onExport={onExport} />
      </div>
      <SortedTable
        headers={[{ key: 'name', label: REPORT.company }]}
        sortKey="name"
        sortDir={sort}
        onSort={() => { setSort((dir) => (dir === 'asc' ? 'desc' : 'asc')); setPage(0); }}
        empty={query.trim() ? REPORT.noMatches : REPORT.noCompanies}
      >
        {visible.map((company) => (
          <tr key={company.id}><td>{company.name}</td></tr>
        ))}
      </SortedTable>
      <TablePager page={current} pages={pages} total={ordered.length} noun="empresas" onPage={setPage} />
    </>
  );
}

function VehicleTable({
  rows,
  exporting,
  exportsLocked,
  onExport,
}: {
  rows: EnabledVehicle[];
  exporting: string | null;
  exportsLocked: boolean;
  onExport: (format: ReportFormat, section?: 'companies' | 'vehicles') => void;
}) {
  const [query, setQuery] = useState('');
  const [sortKey, setSortKey] = useState<keyof EnabledVehicle>('company');
  const [sortDir, setSortDir] = useState<SortDir>('asc');
  const [page, setPage] = useState(0);
  const ordered = useMemo(() => {
    const text = query.trim().toLocaleLowerCase('es');
    const filtered = text
      ? rows.filter((vehicle) => (
        vehicle.licensePlate.toLocaleLowerCase('es').includes(text)
        || vehicle.company.toLocaleLowerCase('es').includes(text)
      ))
      : rows;
    const copy = [...filtered];
    copy.sort((left, right) => String(left[sortKey]).localeCompare(String(right[sortKey]), 'es', { numeric: true }));
    return sortDir === 'asc' ? copy : copy.reverse();
  }, [rows, query, sortKey, sortDir]);
  const { current, pages, visible } = pageSlice(ordered, page);

  function sortBy(key: keyof EnabledVehicle) {
    if (key === sortKey) {
      setSortDir((dir) => (dir === 'asc' ? 'desc' : 'asc'));
    } else {
      setSortKey(key);
      setSortDir('asc');
    }
    setPage(0);
  }

  return (
    <>
      <div className="report-vehicle-filter">
        <label>
          {REPORT.vehicleSearch}
          <input
            type="search"
            value={query}
            onChange={(event) => { setQuery(event.target.value); setPage(0); }}
          />
        </label>
        <ListExports section="vehicles" exporting={exporting} exportsLocked={exportsLocked} onExport={onExport} />
      </div>
      <SortedTable
        headers={[
          { key: 'licensePlate', label: REPORT.plate },
          { key: 'company', label: REPORT.company },
          { key: 'pncValidUntil', label: REPORT.pnc },
          { key: 'itvValidUntil', label: REPORT.itv },
        ]}
        sortKey={sortKey}
        sortDir={sortDir}
        onSort={(key) => sortBy(key as keyof EnabledVehicle)}
        empty={query.trim() ? REPORT.noMatches : REPORT.noVehicles}
      >
        {visible.map((vehicle) => (
          <tr key={vehicle.id}>
            <td>{vehicle.licensePlate}</td>
            <td>{vehicle.company}</td>
            <td>{dateText(vehicle.pncValidUntil)}</td>
            <td>{dateText(vehicle.itvValidUntil)}</td>
          </tr>
        ))}
      </SortedTable>
      <TablePager page={current} pages={pages} total={ordered.length} noun="vehículos" onPage={setPage} />
    </>
  );
}

function TablePager({
  page,
  pages,
  total,
  noun,
  onPage,
}: {
  page: number;
  pages: number;
  total: number;
  noun: string;
  onPage: (page: number) => void;
}) {
  const from = total === 0 ? 0 : page * PAGE + 1;
  const to = Math.min(total, page * PAGE + PAGE);
  return (
    <div className="pager">
      <p aria-live="polite">
        {total === 0
          ? 'Sin resultados'
          : `Mostrando ${integerText(from)} a ${integerText(to)} de ${integerText(total)} ${noun}`}
      </p>
      <nav aria-label="Páginas de la tabla">
        <button type="button" disabled={page === 0} onClick={() => onPage(page - 1)}>{REPORT.previousPage}</button>
        <button type="button" disabled={page >= pages - 1} onClick={() => onPage(page + 1)}>{REPORT.nextPage}</button>
      </nav>
    </div>
  );
}

function ListExports({
  section,
  exporting,
  exportsLocked,
  onExport,
}: {
  section: 'companies' | 'vehicles';
  exporting: string | null;
  exportsLocked: boolean;
  onExport: (format: ReportFormat, section?: 'companies' | 'vehicles') => void;
}) {
  const disabled = exporting !== null || exportsLocked;
  return (
    <div className="report-exports">
      <button type="button" disabled={disabled} onClick={() => onExport('csv', section)}>
        <DownloadIcon />
        {exporting === `${section}-csv` ? REPORT.generating : REPORT.exportCsv}
      </button>
      <button type="button" disabled={disabled} onClick={() => onExport('pdf', section)}>
        <DownloadIcon />
        {exporting === `${section}-pdf` ? REPORT.generating : REPORT.exportPdf}
      </button>
    </div>
  );
}

function SortedTable({
  headers,
  sortKey,
  sortDir,
  onSort,
  empty,
  children,
}: {
  headers: { key: string; label: string }[];
  sortKey: string;
  sortDir: SortDir;
  onSort: (key: string) => void;
  empty: string;
  children: ReactNode;
}) {
  const hasRows = Array.isArray(children) ? children.length > 0 : Boolean(children);
  return (
    <div className="report-table-wrap report-table-paged">
      <table>
        <thead>
          <tr>
            {headers.map((header) => (
              <th key={header.key} aria-sort={sortKey === header.key ? (sortDir === 'asc' ? 'ascending' : 'descending') : 'none'}>
                <button type="button" onClick={() => onSort(header.key)}>
                  {header.label}{sortKey === header.key ? (sortDir === 'asc' ? ' ↑' : ' ↓') : ''}
                </button>
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {!hasRows && (
            <tr><td colSpan={headers.length}>{empty}</td></tr>
          )}
          {children}
        </tbody>
      </table>
    </div>
  );
}
