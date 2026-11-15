import { useEffect, useState, type FormEvent } from 'react';
import { assignOfficial, listOfficials, messageOf, RequestError } from '../api';
import type { Assignment } from '../types';

// RF-07: el administrador da el rol de funcionario por cédula. Si la persona nunca entró con
// Keycloak, queda pendiente y se aplica en su primer ingreso.
export function OfficialsScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [officials, setOfficials] = useState<Assignment[]>([]);
  const [form, setForm] = useState({ nationalId: '', name: '' });
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let active = true;
    listOfficials()
      .then((items) => {
        if (active) {
          setOfficials(items);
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
        setError(messageOf(err, 'No se pudieron cargar los funcionarios.'));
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

  async function assign(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSaving(true);
    setNotice(null);
    setError(null);
    try {
      const assigned = await assignOfficial(form);
      setOfficials(await listOfficials());
      setForm({ nationalId: '', name: '' });
      setNotice(
        assigned.pending
          ? `Cédula ${assigned.nationalId}: será funcionario cuando entre por primera vez con Keycloak.`
          : `Cédula ${assigned.nationalId}: ya es funcionario.`,
      );
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut('La sesión venció. Entrá de nuevo.');
        return;
      }
      setError(messageOf(err, 'No se pudo dar el rol de funcionario.'));
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <h2>Funcionarios</h2>
      {notice && <p className="ok">{notice}</p>}
      {error && <p className="error">{error}</p>}
      <table>
        <thead>
          <tr>
            <th>Nombre</th>
            <th>Cédula</th>
            <th>Estado</th>
          </tr>
        </thead>
        <tbody>
          {loading && (
            <tr>
              <td colSpan={3}>Cargando…</td>
            </tr>
          )}
          {!loading && officials.length === 0 && !error && (
            <tr>
              <td colSpan={3}>No hay funcionarios.</td>
            </tr>
          )}
          {officials.map((official) => (
            <tr key={`${official.nationalId ?? official.name}-${official.pending}`}>
              <td>{official.name ?? ''}</td>
              <td>{official.nationalId ?? ''}</td>
              <td>{official.pending ? 'Pendiente: todavía no entró' : 'Activo'}</td>
            </tr>
          ))}
        </tbody>
      </table>

      <h3>Dar el rol de funcionario</h3>
      <form onSubmit={(event) => void assign(event)}>
        <label>
          Cédula
          <input required value={form.nationalId} onChange={(event) => setForm({ ...form, nationalId: event.target.value })} />
        </label>
        <label>
          Nombre
          <input maxLength={150} value={form.name} onChange={(event) => setForm({ ...form, name: event.target.value })} />
        </label>
        <div className="actions">
          <button type="submit" disabled={saving}>
            Dar el rol
          </button>
        </div>
      </form>
    </>
  );
}
