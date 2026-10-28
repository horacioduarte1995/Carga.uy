import { useEffect, useState, type FormEvent } from 'react';
import { getCase, messageOf, RequestError, resolveCase } from '../api';
import { caseStatusLabel, caseTypeLabel } from '../labels';
import type { CaseDetail, ResolutionDecision } from '../types';

const RESOLVABLE = new Set(['NOTIFICADA', 'EN_DESCARGO']);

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
          onSignedOut(messageOf(err, 'La sesión venció. Entrá de nuevo.'));
          return;
        }
        setError(messageOf(err, 'No se pudo cargar el caso.'));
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
      setNotice('Resolución registrada.');
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut(messageOf(err, 'La sesión venció. Entrá de nuevo.'));
        return;
      }
      setError(messageOf(err, 'No se pudo registrar la resolución.'));
    } finally {
      setSaving(false);
    }
  }

  if (loading) {
    return <p>Cargando…</p>;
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
        <a href="#/bandeja">Volver a la bandeja</a>
      </p>
      <h2>Caso {detail.id}</h2>
      {notice && <p className="ok">{notice}</p>}
      {error && <p className="error">{error}</p>}
      <p>Tipo: {caseTypeLabel(detail.tipo)}</p>
      <p>Estado: {caseStatusLabel(detail.estado)}</p>
      <p>
        Empresa: {detail.empresaId ?? '—'} · Vehículo: {detail.vehiculoId ?? '—'}
      </p>
      <p>Notificado: {detail.fechaNotificacion ?? '—'}</p>
      <h3>Evidencia</h3>
      <p className="texto">{detail.evidencia?.trim() ? detail.evidencia : 'Sin evidencia cargada.'}</p>
      <h3>Descargo</h3>
      <p className="texto">{detail.descargo?.trim() ? detail.descargo : 'La empresa no presentó descargo.'}</p>
      {detail.fundamento?.trim() && (
        <>
          <h3>Fundamento de la resolución</h3>
          <p className="texto">{detail.fundamento}</p>
        </>
      )}
      {RESOLVABLE.has(detail.estado) && (
        <form onSubmit={(event) => void submit(event)}>
          <label>
            Decisión
            <select value={decision} onChange={(event) => setDecision(event.target.value as ResolutionDecision)} required>
              <option value="CONFIRMAR">Confirmar la infracción</option>
              <option value="DESESTIMAR">Desestimar la infracción</option>
            </select>
          </label>
          <label>
            Fundamento
            <textarea value={fundamento} onChange={(event) => setFundamento(event.target.value)} required minLength={10} maxLength={2000} />
          </label>
          <div className="actions">
            <button type="submit" disabled={saving}>
              Resolver
            </button>
          </div>
        </form>
      )}
    </>
  );
}
