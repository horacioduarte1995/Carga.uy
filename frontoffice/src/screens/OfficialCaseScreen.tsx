import { useEffect, useState, type FormEvent } from 'react';
import { getCase, messageOf, RequestError, resolveCase } from '../api';
import { INBOX } from '../inboxCopy';
import { caseStatusLabel, caseTypeLabel } from '../labels';
import type { CaseDetail, CaseStatus, ResolutionDecision } from '../types';

const RESOLVABLE = new Set(['NOTIFICADA', 'EN_DESCARGO']);

function isResolved(status: CaseStatus): boolean {
  return status === 'CONFIRMADA' || status === 'DESESTIMADA';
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

function whenText(iso: string): string {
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

export function OfficialCaseScreen({
  caseId,
  onSignedOut,
}: {
  caseId: number;
  onSignedOut: (message?: string) => void;
}) {
  const [detail, setDetail] = useState<CaseDetail | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [decision, setDecision] = useState<ResolutionDecision>('CONFIRMAR');
  const [fundamento, setFundamento] = useState('');

  useEffect(() => {
    let active = true;
    setLoading(true);
    setDetail(null);
    setError(null);
    setNotice(null);
    setFundamento('');
    setDecision('CONFIRMAR');
    getCase(caseId)
      .then((item) => {
        if (active) {
          setDetail(item);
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
        setError(messageOf(err, INBOX.caseError));
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [caseId, onSignedOut]);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!detail) {
      return;
    }
    setSaving(true);
    setError(null);
    setNotice(null);
    try {
      const resolved = await resolveCase(detail.id, decision, fundamento, detail.version);
      setDetail(resolved);
      setFundamento('');
      setNotice(INBOX.resolvedNotice);
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut(messageOf(err, INBOX.session));
        return;
      }
      setError(messageOf(err, INBOX.resolveError));
    } finally {
      setSaving(false);
    }
  }

  if (loading) {
    return <p>{INBOX.loading}</p>;
  }

  if (!detail) {
    return (
      <>
        <h2>Caso</h2>
        {error && <p className="error">{error}</p>}
      </>
    );
  }

  return (
    <>
      <p>
        <a href="#/bandeja">{INBOX.back}</a>
      </p>
      <h2>Caso {detail.id}</h2>
      {notice && <p className="ok">{notice}</p>}
      {error && <p className="error">{error}</p>}
      {isResolved(detail.estado) && <p className="note">{INBOX.readOnly}</p>}
      <p>Tipo: {caseTypeLabel(detail.tipo)}</p>
      <p>
        Estado: <span className={`badge badge-${detail.estado.toLowerCase().replace(/_/g, '-')}`}>{caseStatusLabel(detail.estado)}</span>
      </p>
      <p>
        {INBOX.company}: {detail.empresa?.trim() ? detail.empresa : INBOX.noCompany}
        {' · '}
        {INBOX.plate}: {detail.matricula?.trim() ? detail.matricula : INBOX.noVehicle}
      </p>
      <p>{INBOX.notified}: {dayText(detail.fechaNotificacion)}</p>
      {isResolved(detail.estado) && (
        <p>
          {INBOX.resolvedAt}: {detail.fechaResolucion ? whenText(detail.fechaResolucion) : INBOX.noAudit}
          {' · '}
          {INBOX.official}: {detail.funcionario?.trim() ? detail.funcionario : INBOX.noAudit}
        </p>
      )}
      <h3>{INBOX.evidence}</h3>
      <p className="texto">{detail.evidencia?.trim() ? detail.evidencia : INBOX.noEvidence}</p>
      <h3>{INBOX.defense}</h3>
      <p className="texto">{detail.descargo?.trim() ? detail.descargo : INBOX.noDefense}</p>
      {detail.fundamento?.trim() && (
        <>
          <h3>{INBOX.grounds}</h3>
          <p className="texto">{detail.fundamento}</p>
        </>
      )}
      {RESOLVABLE.has(detail.estado) && (
        <form onSubmit={(event) => void submit(event)}>
          <label>
            {INBOX.decision}
            <select value={decision} onChange={(event) => setDecision(event.target.value as ResolutionDecision)} required>
              <option value="CONFIRMAR">{INBOX.confirm}</option>
              <option value="DESESTIMAR">{INBOX.dismiss}</option>
            </select>
          </label>
          <label>
            {INBOX.groundsLabel}
            <textarea value={fundamento} onChange={(event) => setFundamento(event.target.value)} required minLength={10} maxLength={2000} />
          </label>
          <div className="actions">
            <button type="submit" disabled={saving}>
              {INBOX.resolve}
            </button>
          </div>
        </form>
      )}
    </>
  );
}
