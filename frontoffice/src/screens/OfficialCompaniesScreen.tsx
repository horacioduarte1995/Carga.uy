import { useEffect, useState, type FormEvent } from 'react';
import { createOfficialCompany, listOfficialCompanies, messageOf, RequestError } from '../api';
import type { Company, CompanyInput } from '../types';

const emptyForm: CompanyInput = { rut: '', name: '', publicName: '', registrationNumber: '', address: '' };

// RF-07: el funcionario ve las empresas transportistas y da de alta las nuevas
export function OfficialCompaniesScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [companies, setCompanies] = useState<Company[]>([]);
  const [form, setForm] = useState<CompanyInput>(emptyForm);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let active = true;
    listOfficialCompanies()
      .then((items) => {
        if (active) {
          setCompanies(items);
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

  function setField(name: keyof CompanyInput, value: string) {
    setForm((current) => ({ ...current, [name]: value }));
  }

  async function create(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSaving(true);
    setError(null);
    setNotice(null);
    try {
      const created = await createOfficialCompany(form);
      setCompanies(await listOfficialCompanies());
      setForm(emptyForm);
      setNotice(`Empresa ${created.name} dada de alta.`);
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut('La sesión venció. Entrá de nuevo.');
        return;
      }
      setError(messageOf(err, 'No se pudo dar de alta la empresa.'));
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <h2>Empresas de transporte</h2>
      {notice && <p className="ok">{notice}</p>}
      {error && <p className="error">{error}</p>}
      <table>
        <thead>
          <tr>
            <th>RUT</th>
            <th>Razón social</th>
            <th>Nombre público</th>
            <th>Nro. empresa</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          {loading && (
            <tr>
              <td colSpan={5}>Cargando…</td>
            </tr>
          )}
          {!loading && companies.length === 0 && !error && (
            <tr>
              <td colSpan={5}>No hay empresas.</td>
            </tr>
          )}
          {companies.map((company) => (
            <tr key={company.id}>
              <td>{company.rut}</td>
              <td>{company.name}</td>
              <td>{company.publicName ?? ''}</td>
              <td>{company.registrationNumber ?? ''}</td>
              <td>
                <a href={`#/empresas/${company.id}`}>Ver</a>
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      <h3>Nueva empresa</h3>
      <form onSubmit={(event) => void create(event)}>
        <label>
          RUT (12 dígitos)
          <input required value={form.rut} onChange={(event) => setField('rut', event.target.value)} />
        </label>
        <label>
          Razón social
          <input required maxLength={200} value={form.name} onChange={(event) => setField('name', event.target.value)} />
        </label>
        <label>
          Nombre público
          <input
            maxLength={200}
            value={form.publicName}
            onChange={(event) => setField('publicName', event.target.value)}
          />
        </label>
        <label>
          Nro. de empresa
          <input
            maxLength={50}
            value={form.registrationNumber}
            onChange={(event) => setField('registrationNumber', event.target.value)}
          />
        </label>
        <label>
          Dirección principal
          <input maxLength={300} value={form.address} onChange={(event) => setField('address', event.target.value)} />
        </label>
        <div className="actions">
          <button type="submit" disabled={saving}>
            Dar de alta
          </button>
        </div>
      </form>
    </>
  );
}
