import { useEffect, useState, type FormEvent } from 'react';
import { getMyCompany, messageOf, RequestError, updateMyCompany } from '../api';
import type { CompanyProfileInput } from '../types';

interface FormState {
  rut: string;
  name: string;
  publicName: string;
  registrationNumber: string;
  address: string;
}

function fromCompany(company: {
  rut: string;
  name: string;
  publicName: string | null;
  registrationNumber: string | null;
  address: string | null;
}): FormState {
  return {
    rut: company.rut,
    name: company.name,
    publicName: company.publicName ?? '',
    registrationNumber: company.registrationNumber ?? '',
    address: company.address ?? '',
  };
}

function toInput(form: FormState): CompanyProfileInput {
  return {
    name: form.name.trim(),
    publicName: form.publicName.trim(),
    registrationNumber: form.registrationNumber.trim(),
    address: form.address.trim(),
  };
}

export function CompanyProfileScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [form, setForm] = useState<FormState | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let active = true;
    getMyCompany()
      .then((company) => {
        if (active) {
          setForm(fromCompany(company));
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
        setError(messageOf(err, 'No se pudo cargar la empresa.'));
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

  function setField(name: keyof Omit<FormState, 'rut'>, value: string) {
    setForm((current) => (current ? { ...current, [name]: value } : current));
  }

  async function save(event: FormEvent) {
    event.preventDefault();
    if (!form) {
      return;
    }
    setSaving(true);
    setError(null);
    setNotice(null);
    try {
      const saved = await updateMyCompany(toInput(form));
      setForm(fromCompany(saved));
      setNotice('Datos de la empresa actualizados.');
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut('La sesión venció. Entrá de nuevo.');
        return;
      }
      setError(messageOf(err, 'No se pudo guardar la empresa.'));
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <h2>Perfil de la empresa</h2>
      {loading && <p>Cargando…</p>}
      {!loading && !form && error && <p className="error">{error}</p>}
      {form && (
        <form autoComplete="off" onSubmit={(event) => void save(event)}>
          <div className="grid">
            <label>
              RUT
              <input value={form.rut} disabled readOnly />
            </label>
            <label>
              Razón social
              <input
                value={form.name}
                onChange={(event) => setField('name', event.target.value)}
                required
                maxLength={200}
                autoComplete="off"
              />
            </label>
            <label>
              Nombre público
              <input
                value={form.publicName}
                onChange={(event) => setField('publicName', event.target.value)}
                maxLength={200}
              />
            </label>
            <label>
              Número de empresa
              <input
                value={form.registrationNumber}
                onChange={(event) => setField('registrationNumber', event.target.value)}
                maxLength={50}
                autoComplete="off"
              />
            </label>
            <label>
              Dirección principal
              <input
                value={form.address}
                onChange={(event) => setField('address', event.target.value)}
                maxLength={300}
              />
            </label>
          </div>
          <div className="actions">
            <button type="submit" disabled={saving}>
              Guardar cambios
            </button>
          </div>
        </form>
      )}
      {notice && <p className="ok">{notice}</p>}
      {form && error && <p className="error">{error}</p>}
    </>
  );
}
