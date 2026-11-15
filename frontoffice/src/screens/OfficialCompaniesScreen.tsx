import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { createOfficialCompany, listOfficialCompanies, messageOf, RequestError } from '../api';
import type { Company, CompanyInput } from '../types';

const emptyForm: CompanyInput = { rut: '', name: '', publicName: '', registrationNumber: '', address: '' };
const PAGE = 10;

function matches(company: Company, query: string): boolean {
  return [company.rut, company.name, company.publicName, company.registrationNumber]
    .some((value) => (value ?? '').toLocaleLowerCase('es').includes(query));
}

// RF-07: el funcionario ve las empresas transportistas y da de alta las nuevas
export function OfficialCompaniesScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [companies, setCompanies] = useState<Company[]>([]);
  const [form, setForm] = useState<CompanyInput>(emptyForm);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [listOpen, setListOpen] = useState(true);
  const [formOpen, setFormOpen] = useState(true);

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
      const items = await listOfficialCompanies();
      setCompanies(items);
      setForm(emptyForm);
      setQuery('');
      const index = items.findIndex((company) => company.id === created.id);
      setPage(index < 0 ? 0 : Math.floor(index / PAGE));
      setListOpen(true);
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

  const text = query.trim().toLocaleLowerCase('es');
  const filtered = useMemo(
    () => (text ? companies.filter((company) => matches(company, text)) : companies),
    [companies, text],
  );
  const pages = Math.max(1, Math.ceil(filtered.length / PAGE));
  const current = Math.min(page, pages - 1);
  const visible = filtered.slice(current * PAGE, current * PAGE + PAGE);
  const from = filtered.length === 0 ? 0 : current * PAGE + 1;
  const to = Math.min(filtered.length, current * PAGE + PAGE);

  return (
    <>
      {notice && <p className="ok">{notice}</p>}
      {error && <p className="error">{error}</p>}
      <h2 className="fold-head">
        <button
          type="button"
          aria-expanded={listOpen}
          aria-controls="empresas-listado"
          onClick={() => setListOpen((open) => !open)}
        >
          Empresas de transporte
          <span aria-hidden="true">{listOpen ? '▾' : '▸'}</span>
        </button>
      </h2>
      {listOpen && (
        <div id="empresas-listado">
          <label>
            Buscar empresa
            <input
              type="search"
              value={query}
              placeholder="RUT, razón social, nombre o número"
              onChange={(event) => { setQuery(event.target.value); setPage(0); }}
            />
          </label>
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
              {!loading && companies.length > 0 && filtered.length === 0 && (
                <tr>
                  <td colSpan={5}>Ninguna empresa coincide con la búsqueda.</td>
                </tr>
              )}
              {visible.map((company) => (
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
          {!loading && filtered.length > 0 && (
            <div className="pager">
              <p aria-live="polite">
                {`Mostrando ${from} a ${to} de ${filtered.length} empresas`}
              </p>
              <nav aria-label="Páginas de empresas">
                <button type="button" className="ghost" disabled={current === 0} onClick={() => setPage(current - 1)}>
                  Anterior
                </button>
                <button type="button" className="ghost" disabled={current >= pages - 1} onClick={() => setPage(current + 1)}>
                  Siguiente
                </button>
              </nav>
            </div>
          )}
        </div>
      )}

      <h3 className="fold-head">
        <button
          type="button"
          aria-expanded={formOpen}
          aria-controls="nueva-empresa"
          onClick={() => setFormOpen((open) => !open)}
        >
          Nueva empresa
          <span aria-hidden="true">{formOpen ? '▾' : '▸'}</span>
        </button>
      </h3>
      {formOpen && (
      <form id="nueva-empresa" onSubmit={(event) => void create(event)}>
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
      )}
    </>
  );
}
