import { useEffect, useId, useMemo, useState } from 'react';
import { listInbox, loadCompanies, messageOf, RequestError } from '../api';
import { INBOX } from '../inboxCopy';
import { caseStatusLabel, caseTypeLabel } from '../labels';
import type { CaseStatus, CaseSummary, CompanyOption, InboxPage, InboxTab, ViolationType } from '../types';

const TYPES: ViolationType[] = [
  'EXCESO_CARGA',
  'VEHICULO_SIN_HABILITACION',
  'VIAJE_SIN_GUIA',
  'DESVIO_DE_RUTA',
];

const BANDEJA: CaseStatus[] = ['DETECTADA', 'NOTIFICADA', 'EN_DESCARGO'];
const RESUELTOS: CaseStatus[] = ['CONFIRMADA', 'DESESTIMADA'];

interface Filters {
  tipo: string;
  estado: string;
  empresaId: string;
}

const EMPTY: Filters = { tipo: '', estado: '', empresaId: '' };

type SortKey = 'id' | 'tipo' | 'estado' | 'fechaNotificacion' | 'empresa' | 'fechaResolucion' | 'funcionario';
type SortDir = 'asc' | 'desc';

function same(left: Filters, right: Filters): boolean {
  return left.tipo === right.tipo && left.estado === right.estado && left.empresaId === right.empresaId;
}

function statusesOf(tab: InboxTab): CaseStatus[] {
  return tab === 'bandeja' ? BANDEJA : RESUELTOS;
}

function dayText(iso: string | null): string {
  if (!iso) {
    return INBOX.noDate;
  }
  const [year, month, day] = iso.split('T')[0].split('-');
  if (!year || !month || !day) {
    return iso;
  }
  return `${day}/${month}/${year}`;
}

function whenText(iso: string | null): string {
  if (!iso) {
    return INBOX.noAudit;
  }
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return iso;
  }
  return new Intl.DateTimeFormat('es-UY', {
    dateStyle: 'short',
    timeStyle: 'short',
    timeZone: 'America/Montevideo',
  }).format(date);
}

function companyText(item: CaseSummary): string {
  return item.empresa?.trim() ? item.empresa : INBOX.noCompany;
}

function sortValue(item: CaseSummary, key: SortKey): string | number | null {
  switch (key) {
    case 'id':
      return item.id;
    case 'tipo':
      return caseTypeLabel(item.tipo);
    case 'estado':
      return caseStatusLabel(item.estado);
    case 'fechaNotificacion':
      return item.fechaNotificacion;
    case 'empresa':
      return companyText(item);
    case 'fechaResolucion':
      return item.fechaResolucion;
    case 'funcionario':
      return item.funcionario;
    default:
      return null;
  }
}

function compare(left: CaseSummary, right: CaseSummary, key: SortKey, dir: SortDir): number {
  const a = sortValue(left, key);
  const b = sortValue(right, key);
  const sign = dir === 'asc' ? 1 : -1;
  if (a == null && b == null) {
    return left.id - right.id;
  }
  if (a == null) {
    return 1;
  }
  if (b == null) {
    return -1;
  }
  if (typeof a === 'number' && typeof b === 'number') {
    return (a - b) * sign;
  }
  return String(a).localeCompare(String(b), 'es', { numeric: true, sensitivity: 'base' }) * sign;
}

function openCase(id: number) {
  window.location.hash = `#/caso/${id}`;
}

export function OfficialInboxScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const companyListId = useId();
  const [tab, setTab] = useState<InboxTab>('bandeja');
  const [draft, setDraft] = useState<Filters>(EMPTY);
  const [applied, setApplied] = useState<Filters>(EMPTY);
  const [companyQuery, setCompanyQuery] = useState('');
  const [companyOpen, setCompanyOpen] = useState(false);
  const [companies, setCompanies] = useState<CompanyOption[]>([]);
  const [optionsError, setOptionsError] = useState<string | null>(null);
  const [optionsAttempt, setOptionsAttempt] = useState(0);
  const [page, setPage] = useState<InboxPage | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [attempt, setAttempt] = useState(0);
  const [sort, setSort] = useState<{ key: SortKey; dir: SortDir } | null>(null);

  useEffect(() => {
    let active = true;
    loadCompanies()
      .then((options) => {
        if (active) {
          setCompanies([...options].sort((a, b) => a.name.localeCompare(b.name, 'es')));
          setOptionsError(null);
        }
      })
      .catch((err: unknown) => {
        if (active) {
          setOptionsError(messageOf(err, INBOX.optionsError));
        }
      });
    return () => {
      active = false;
    };
  }, [optionsAttempt]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setApplied((current) => (same(current, draft) ? current : draft));
    }, 300);
    return () => window.clearTimeout(timer);
  }, [draft]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    listInbox({ tab, ...applied })
      .then((result) => {
        if (active) {
          setPage(result);
          setError(null);
        }
      })
      .catch((err: unknown) => {
        if (!active) {
          return;
        }
        if (err instanceof RequestError && err.status === 401) {
          onSignedOut(messageOf(err, INBOX.session));
          return;
        }
        setPage(null);
        setError(messageOf(err, INBOX.loadError));
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [tab, applied, attempt, onSignedOut]);

  const rows = useMemo(() => {
    const cases = page?.casos ?? [];
    if (!sort) {
      return cases;
    }
    return [...cases].sort((left, right) => compare(left, right, sort.key, sort.dir));
  }, [page, sort]);

  const selectedCompany = companies.find((company) => String(company.id) === applied.empresaId);
  const query = companyQuery.trim().toLowerCase();
  const matches = companies.filter((company) => company.name.toLowerCase().includes(query)).slice(0, 12);
  const statusOptions = statusesOf(tab);
  const count = page?.casos.length ?? 0;

  function changeTab(next: InboxTab) {
    const allowed = statusesOf(next);
    const keep = (estado: string) => allowed.includes(estado as CaseStatus);
    setTab(next);
    setSort(null);
    setDraft((current) => ({ ...current, estado: keep(current.estado) ? current.estado : '' }));
    setApplied((current) => ({ ...current, estado: keep(current.estado) ? current.estado : '' }));
  }

  function toggleSort(key: SortKey) {
    setSort((current) => {
      if (current?.key !== key) {
        return { key, dir: 'asc' };
      }
      return { key, dir: current.dir === 'asc' ? 'desc' : 'asc' };
    });
  }

  function pickCompany(company: CompanyOption | null) {
    setDraft((current) => ({ ...current, empresaId: company ? String(company.id) : '' }));
    setCompanyQuery(company?.name ?? '');
    setCompanyOpen(false);
  }

  const columns: { key: SortKey; label: string }[] = [
    { key: 'id', label: INBOX.number },
    { key: 'tipo', label: INBOX.type },
    { key: 'estado', label: tab === 'resueltos' ? INBOX.resolution : INBOX.status },
    { key: 'fechaNotificacion', label: INBOX.notification },
    { key: 'empresa', label: INBOX.company },
    ...(tab === 'resueltos'
      ? ([
          { key: 'fechaResolucion', label: INBOX.resolvedAt },
          { key: 'funcionario', label: INBOX.official },
        ] as { key: SortKey; label: string }[])
      : []),
  ];

  return (
    <section className="report inbox">
      <header className="report-header">
        <div>
          <h2>{INBOX.title}</h2>
          <p className="note">{tab === 'bandeja' ? INBOX.bandejaHelp : INBOX.resueltosHelp}</p>
        </div>
      </header>

      <div className="report-tabs" role="tablist">
        <button type="button" role="tab" aria-selected={tab === 'bandeja'} onClick={() => changeTab('bandeja')}>
          {INBOX.bandeja} ({page?.bandeja ?? 0})
        </button>
        <button type="button" role="tab" aria-selected={tab === 'resueltos'} onClick={() => changeTab('resueltos')}>
          {INBOX.resueltos} ({page?.resueltos ?? 0})
        </button>
      </div>

      <div className="report-filters">
        <label>
          {INBOX.type}
          <select
            value={draft.tipo}
            onChange={(event) => setDraft((current) => ({ ...current, tipo: event.target.value }))}
          >
            <option value="">{INBOX.all}</option>
            {TYPES.map((type) => (
              <option key={type} value={type}>
                {caseTypeLabel(type)}
              </option>
            ))}
          </select>
        </label>
        <label>
          {INBOX.status}
          <select
            value={statusOptions.includes(draft.estado as CaseStatus) ? draft.estado : ''}
            onChange={(event) => setDraft((current) => ({ ...current, estado: event.target.value }))}
          >
            <option value="">{INBOX.all}</option>
            {statusOptions.map((status) => (
              <option key={status} value={status}>
                {caseStatusLabel(status)}
              </option>
            ))}
          </select>
        </label>
        <div className="inbox-company">
          <label htmlFor={companyListId}>
            {INBOX.company}
            <input
              id={companyListId}
              role="combobox"
              aria-expanded={companyOpen}
              aria-controls={`${companyListId}-list`}
              aria-autocomplete="list"
              placeholder={INBOX.companySearch}
              value={companyQuery}
              onFocus={() => setCompanyOpen(true)}
              onBlur={() => setCompanyOpen(false)}
              onChange={(event) => {
                const text = event.target.value;
                setCompanyQuery(text);
                setCompanyOpen(true);
                const match = companies.find((company) => company.name.toLowerCase() === text.trim().toLowerCase());
                setDraft((current) => ({ ...current, empresaId: match ? String(match.id) : '' }));
              }}
            />
          </label>
          {companyOpen && (
            <ul id={`${companyListId}-list`} role="listbox">
              <li>
                <button type="button" onMouseDown={(event) => event.preventDefault()} onClick={() => pickCompany(null)}>
                  {INBOX.allCompanies}
                </button>
              </li>
              {matches.map((company) => (
                <li key={company.id}>
                  <button
                    type="button"
                    role="option"
                    aria-selected={String(company.id) === draft.empresaId}
                    onMouseDown={(event) => event.preventDefault()}
                    onClick={() => pickCompany(company)}
                  >
                    {company.name}
                  </button>
                </li>
              ))}
              {matches.length === 0 && (
                <li>
                  <span>{INBOX.noMatches}</span>
                </li>
              )}
            </ul>
          )}
          {optionsError && (
            <p className="error">
              {optionsError}{' '}
              <button type="button" onClick={() => setOptionsAttempt((current) => current + 1)}>
                {INBOX.retry}
              </button>
            </p>
          )}
        </div>
        <div className="report-shortcuts">
          <button type="button" onClick={() => { setDraft(EMPTY); setCompanyQuery(''); }}>
            {INBOX.clear}
          </button>
        </div>
      </div>

      <div className="report-chips">
        {applied.tipo && (
          <button type="button" onClick={() => setDraft((current) => ({ ...current, tipo: '' }))}>
            {caseTypeLabel(applied.tipo)} · {INBOX.removeFilter}
          </button>
        )}
        {applied.estado && (
          <button type="button" onClick={() => setDraft((current) => ({ ...current, estado: '' }))}>
            {caseStatusLabel(applied.estado)} · {INBOX.removeFilter}
          </button>
        )}
        {applied.empresaId && (
          <button type="button" onClick={() => { setDraft((current) => ({ ...current, empresaId: '' })); setCompanyQuery(''); }}>
            {selectedCompany?.name ?? `${INBOX.companyNumber} ${applied.empresaId}`} · {INBOX.removeFilter}
          </button>
        )}
      </div>
      {!same(draft, applied) && <p className="report-pending">{INBOX.pending}</p>}
      {page && !error && (
        <p className="report-showing">
          {count.toLocaleString('es-UY')} {count === 1 ? INBOX.one : INBOX.many}
        </p>
      )}

      {error && (
        <p className="error">
          {error}{' '}
          <button type="button" onClick={() => setAttempt((current) => current + 1)}>
            {INBOX.retry}
          </button>
        </p>
      )}
      {loading && (
        <div className="report-skeleton inbox-skeleton" aria-hidden="true">
          <span />
          <span />
          <span />
          <span />
        </div>
      )}
      {!loading && !error && rows.length === 0 && <p className="note">{INBOX.empty}</p>}
      {!loading && !error && rows.length > 0 && (
        <div className="report-table-wrap">
          <table>
            <thead>
              <tr>
                {columns.map((column) => (
                  <th key={column.key} scope="col" aria-sort={sort?.key === column.key ? (sort.dir === 'asc' ? 'ascending' : 'descending') : 'none'}>
                    <button type="button" onClick={() => toggleSort(column.key)}>
                      {column.label}
                      {sort?.key === column.key ? (sort.dir === 'asc' ? ' ↑' : ' ↓') : ''}
                    </button>
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {rows.map((item) => (
                <tr
                  key={item.id}
                  className="inbox-row"
                  tabIndex={0}
                  onClick={() => openCase(item.id)}
                  onKeyDown={(event) => {
                    if (event.key === 'Enter' || event.key === ' ') {
                      event.preventDefault();
                      openCase(item.id);
                    }
                  }}
                >
                  <td>{item.id}</td>
                  <td>
                    <span className="inbox-type">
                      <TypeIcon type={item.tipo} />
                      {caseTypeLabel(item.tipo)}
                    </span>
                  </td>
                  <td>
                    <span className={`badge badge-${item.estado.toLowerCase().replace(/_/g, '-')}`}>{caseStatusLabel(item.estado)}</span>
                  </td>
                  <td>{dayText(item.fechaNotificacion)}</td>
                  <td title={item.empresaId != null ? `${INBOX.companyNumber} ${item.empresaId}` : undefined}>
                    {companyText(item)}
                  </td>
                  {tab === 'resueltos' && (
                    <>
                      <td>{whenText(item.fechaResolucion)}</td>
                      <td>{item.funcionario?.trim() ? item.funcionario : INBOX.noAudit}</td>
                    </>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

function TypeIcon({ type }: { type: ViolationType }) {
  const common = { width: 16, height: 16, viewBox: '0 0 16 16', 'aria-hidden': true as const, className: 'inbox-icon' };
  if (type === 'EXCESO_CARGA') {
    return (
      <svg {...common}>
        <path d="M3 13h10M4 13V7h8v6M6 7V4h4v3" fill="none" stroke="currentColor" strokeWidth="1.4" />
      </svg>
    );
  }
  if (type === 'VEHICULO_SIN_HABILITACION') {
    return (
      <svg {...common}>
        <path d="M2 10h12v2H2zM3 10l1.5-3h7L13 10M4.5 12.5a1 1 0 1 0 0-2 1 1 0 0 0 0 2zm7 0a1 1 0 1 0 0-2 1 1 0 0 0 0 2z" fill="none" stroke="currentColor" strokeWidth="1.2" />
      </svg>
    );
  }
  if (type === 'VIAJE_SIN_GUIA') {
    return (
      <svg {...common}>
        <path d="M4 2h6l3 3v9H4zM10 2v3h3" fill="none" stroke="currentColor" strokeWidth="1.4" />
      </svg>
    );
  }
  return (
    <svg {...common}>
      <path d="M2 12c3-6 4-6 6-2s3 4 6-4" fill="none" stroke="currentColor" strokeWidth="1.4" />
    </svg>
  );
}
