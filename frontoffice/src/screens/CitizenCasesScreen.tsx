import { Fragment, useEffect, useState } from 'react';
import { getMyCase, listMyCases, messageOf, RequestError } from '../api';
import { caseDeadlineLabel, caseStatusLabel, caseTypeLabel } from '../labels';
import type { CaseDetail, CaseSummary } from '../types';

const COLUMNS = 7;

export function CitizenCasesScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [cases, setCases] = useState<CaseSummary[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [openId, setOpenId] = useState<number | null>(null);
  const [details, setDetails] = useState<Record<number, CaseDetail>>({});
  const [detailLoadingId, setDetailLoadingId] = useState<number | null>(null);
  const [detailError, setDetailError] = useState<{ id: number; message: string } | null>(null);

  useEffect(() => {
    let active = true;
    listMyCases()
      .then((items) => {
        if (active) {
          setCases(items);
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
        setError(messageOf(err, 'No se pudieron cargar los casos.'));
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [onSignedOut]);

  const pending = cases.filter((item) => item.estado === 'NOTIFICADA' && item.plazoVigente).length;

  async function toggleEvidence(id: number) {
    if (openId === id) {
      setOpenId(null);
      setDetailError(null);
      return;
    }
    setOpenId(id);
    setDetailError(null);
    if (details[id]) {
      return;
    }
    setDetailLoadingId(id);
    try {
      const item = await getMyCase(id);
      setDetails((current) => ({ ...current, [id]: item }));
    } catch (err: unknown) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut(messageOf(err, 'La sesión venció. Entrá de nuevo.'));
        return;
      }
      setDetailError({ id, message: messageOf(err, 'No se pudo cargar la evidencia.') });
    } finally {
      setDetailLoadingId((current) => (current === id ? null : current));
    }
  }

  return (
    <>
      <h2>
        Casos de fiscalización
        {!loading && !error ? ` (${pending === 1 ? '1 pendiente de descargo' : `${pending} pendientes de descargo`})` : ''}
      </h2>
      {error && <p className="error">{error}</p>}
      <div className="case-table">
        <table>
          <thead>
            <tr>
              <th>N°</th>
              <th>Tipo</th>
              <th>Matrícula</th>
              <th>Guía</th>
              <th>Estado</th>
              <th>Plazo</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            {loading && (
              <tr>
                <td colSpan={COLUMNS}>Cargando…</td>
              </tr>
            )}
            {!loading && cases.length === 0 && !error && (
              <tr>
                <td colSpan={COLUMNS}>No hay casos para tu empresa.</td>
              </tr>
            )}
            {cases.map((item) => {
              const plazo = caseDeadlineLabel(item.estado, item.plazoVigente, item.plazoHasta);
              const open = openId === item.id;
              const detail = details[item.id];
              return (
                <Fragment key={item.id}>
                  <tr>
                    <td>{item.id}</td>
                    <td>{caseTypeLabel(item.tipo)}</td>
                    <td>{item.matricula ?? '—'}</td>
                    <td>{item.guiaId ?? '—'}</td>
                    <td>
                      <span className={`badge badge-${item.estado.toLowerCase().replace(/_/g, '-')}`}>
                        {caseStatusLabel(item.estado)}
                      </span>
                    </td>
                    <td>
                      {plazo.tone === 'plain' ? (
                        plazo.text
                      ) : (
                        <span className={`badge badge-plazo-${plazo.tone === 'open' ? 'vigente' : 'vencido'}`}>
                          {plazo.text}
                        </span>
                      )}
                    </td>
                    <td>
                      <button
                        type="button"
                        aria-expanded={open}
                        onClick={() => void toggleEvidence(item.id)}
                      >
                        {open ? 'Ocultar' : 'Evidencia'}
                      </button>
                      {item.estado === 'NOTIFICADA' && item.plazoVigente ? (
                        <a href={`#/casos/${item.id}`}>Presentar descargo</a>
                      ) : (
                        <a href={`#/casos/${item.id}`}>Ver</a>
                      )}
                    </td>
                  </tr>
                  {open && (
                    <tr className="case-evidence">
                      <td colSpan={COLUMNS}>
                        {detailLoadingId === item.id && <p>Cargando evidencia…</p>}
                        {detailError?.id === item.id && <p className="error">{detailError.message}</p>}
                        {detail && (
                          <p className="texto">
                            {detail.evidencia?.trim() ? detail.evidencia : 'Sin evidencia cargada.'}
                          </p>
                        )}
                      </td>
                    </tr>
                  )}
                </Fragment>
              );
            })}
          </tbody>
        </table>
      </div>
    </>
  );
}
