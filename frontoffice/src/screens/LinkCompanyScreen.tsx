import { useEffect, useState, type FormEvent } from 'react';
import { linkCompany, loadCompanies, messageOf, RequestError } from '../api';
import type { CompanyOption, Role, Session } from '../types';

export function LinkCompanyScreen({
  cedula,
  onLinked,
  onSignedOut,
}: {
  cedula: string | null;
  onLinked: (session: Session) => void;
  onSignedOut: (message?: string) => void;
}) {
  const [companies, setCompanies] = useState<CompanyOption[]>([]);
  const [companyId, setCompanyId] = useState('');
  const [role, setRole] = useState<Role>('CITIZEN');
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let active = true;
    loadCompanies()
      .then((list) => {
        if (!active) {
          return;
        }
        setCompanies(list);
        if (list[0]) {
          setCompanyId(String(list[0].id));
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
        setError(messageOf(err, 'No se pudieron cargar las empresas.'));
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

  async function submit(event: FormEvent) {
    event.preventDefault();
    setSaving(true);
    setError(null);
    try {
      onLinked(await linkCompany(Number(companyId), role));
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut(messageOf(err, 'La sesión venció. Entrá de nuevo.'));
        return;
      }
      setError(messageOf(err, 'No se pudo vincular la empresa.'));
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <h2>Con qué empresa te vinculás</h2>
      <p>
        Cédula informada por gub.uy: <strong>{cedula ?? 'sin dato'}</strong>
      </p>
      {loading && <p>Cargando…</p>}
      {error && <p className="error">{error}</p>}
      {!loading && companies.length === 0 && !error && (
        <p className="error">No hay empresas cargadas en el central.</p>
      )}
      {companies.length > 0 && (
        <form onSubmit={(event) => void submit(event)}>
          <label>
            Empresa
            <select value={companyId} onChange={(event) => setCompanyId(event.target.value)} required>
              {companies.map((company) => (
                <option key={company.id} value={company.id}>
                  {company.name}
                </option>
              ))}
            </select>
          </label>
          <label>
            Rol
            <select value={role} onChange={(event) => setRole(event.target.value as Role)} required>
              <option value="CITIZEN">Ciudadano (representante de empresa)</option>
              <option value="DRIVER">Chofer</option>
              <option value="OFFICIAL">Funcionario</option>
            </select>
          </label>
          <div className="actions">
            <button type="submit" disabled={saving}>
              Continuar
            </button>
          </div>
        </form>
      )}
    </>
  );
}
