import { useEffect, useState, type FormEvent } from 'react';
import { getMyCase, messageOf, registerDefense, RequestError } from '../api';
import { caseDeadlineLabel, caseStatusLabel, caseTypeLabel } from '../labels';
import type { CaseDetail } from '../types';

export function CitizenCaseScreen({
  caseId,
  onSignedOut,
}: {
  caseId: number;
  onSignedOut: (message?: string) => void;
}) {
  const [detail, setDetail] = useState<CaseDetail | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [texto, setTexto] = useState('');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setDetail(null);
    setError(null);
    setNotice(null);
    setTexto('');
    getMyCase(caseId)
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
      const updated = await registerDefense(detail.id, texto);
      setDetail(updated);
      setTexto('');
      setNotice('Descargo presentado.');
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut(messageOf(err, 'La sesión venció. Entrá de nuevo.'));
        return;
      }
      setError(messageOf(err, 'No se pudo presentar el descargo.'));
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
        <p>
          <a href="#/casos">Volver a los casos</a>
        </p>
        <h2>Caso</h2>
        {error && <p className="error">{error}</p>}
      </>
    );
  }

  return (
    <>
      <p>
        <a href="#/casos">Volver a los casos</a>
      </p>
      <h2>Caso {detail.id}</h2>
      {notice && <p className="ok">{notice}</p>}
      {error && <p className="error">{error}</p>}
      <section className="case-sheet">
        <p>Tipo: {caseTypeLabel(detail.tipo)}</p>
        <p>
          Estado:{' '}
          <span className={`badge badge-${detail.estado.toLowerCase().replace(/_/g, '-')}`}>
            {caseStatusLabel(detail.estado)}
          </span>
        </p>
        <p>Matrícula: {detail.matricula ?? '—'}</p>
        <p>Guía: {detail.guiaId ?? 'Sin viaje asociado'}</p>
        <p>Notificado: {detail.fechaNotificacion ?? '—'}</p>
        <p>Plazo: {caseDeadlineLabel(detail.estado, detail.plazoVigente, detail.plazoHasta).text}</p>
      </section>
      <h3>Evidencia</h3>
      <p className="texto">{detail.evidencia?.trim() ? detail.evidencia : 'Sin evidencia cargada.'}</p>
      <h3>Descargo</h3>
      {detail.descargo?.trim() && <p className="texto">{detail.descargo}</p>}
      {detail.estado === 'NOTIFICADA' && detail.plazoVigente && (
        <form onSubmit={(event) => void submit(event)}>
          <label>
            Texto del descargo
            <textarea value={texto} onChange={(event) => setTexto(event.target.value)} required maxLength={2000} />
          </label>
          <div className="actions">
            <button type="submit" disabled={saving}>
              Presentar descargo
            </button>
          </div>
        </form>
      )}
      {detail.estado === 'NOTIFICADA' && !detail.plazoVigente && <p>El plazo de descargo está vencido.</p>}
      {!detail.descargo?.trim() && detail.estado !== 'NOTIFICADA' && <p>No hay descargo.</p>}
      {detail.fundamento?.trim() && (
        <>
          <h3>Fundamento de la resolución</h3>
          <p className="texto">{detail.fundamento}</p>
        </>
      )}
    </>
  );
}
