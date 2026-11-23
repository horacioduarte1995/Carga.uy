import { useEffect, useRef, useState, type FormEvent } from 'react';
import { assignCompanyUser, getOfficialCompany, messageOf, RequestError } from '../api';
import { caseStatusLabel, caseTypeLabel, roleLabel } from '../labels';
import type { CompanyDetail } from '../types';
import { PermitCell } from './PermitCell';

function whenInUruguay(iso: string): string {
  return new Date(iso).toLocaleString('es-UY', { timeZone: 'America/Montevideo', dateStyle: 'short', timeStyle: 'short' });
}

// RF-07: lo que el funcionario consulta de una empresa: sus usuarios y choferes, sus vehículos con
// la vigencia y el estado del PNC y la ITV (RF-08), y sus casos de fiscalización
export function OfficialCompanyScreen({
  companyId,
  focusPermits,
  onSignedOut,
}: {
  companyId: number;
  focusPermits?: boolean;
  onSignedOut: (message?: string) => void;
}) {
  const [detail, setDetail] = useState<CompanyDetail | null>(null);
  const [error, setError] = useState<string | null>(null);
  // Sube después de asociar a alguien, para volver a cargar el detalle
  const [version, setVersion] = useState(0);
  const [form, setForm] = useState({ nationalId: '', name: '', role: 'CITIZEN' as 'CITIZEN' | 'DRIVER' });
  const [notice, setNotice] = useState<string | null>(null);
  const [assignError, setAssignError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const permitsRef = useRef<HTMLHeadingElement>(null);

  useEffect(() => {
    let active = true;
    setError(null);
    getOfficialCompany(companyId)
      .then((loaded) => {
        if (active) {
          setDetail(loaded);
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
      });
    return () => {
      active = false;
    };
  }, [companyId, onSignedOut, version]);

  useEffect(() => {
    if (!focusPermits || !detail) {
      return;
    }
    permitsRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }, [focusPermits, detail]);

  async function assign(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSaving(true);
    setNotice(null);
    setAssignError(null);
    try {
      const assigned = await assignCompanyUser(companyId, form);
      setNotice(
        assigned.pending
          ? `Cédula ${assigned.nationalId} asociada. Queda pendiente hasta que entre por primera vez con Keycloak.`
          : `Cédula ${assigned.nationalId} asociada.`,
      );
      setForm({ nationalId: '', name: '', role: form.role });
      setVersion((current) => current + 1);
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut('La sesión venció. Entrá de nuevo.');
        return;
      }
      setAssignError(messageOf(err, 'No se pudo asociar el usuario.'));
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <p>
        <a href={focusPermits ? '#/permisos' : '#/empresas'}>
          {focusPermits ? 'Volver a los permisos' : 'Volver a las empresas'}
        </a>
      </p>
      {error && <p className="error">{error}</p>}
      {!detail && !error && <p>Cargando…</p>}
      {detail && (
        <>
          <h2>{detail.company.publicName ?? detail.company.name}</h2>
          <p>
            Razón social: {detail.company.name} · RUT: {detail.company.rut}
            {detail.company.registrationNumber && ` · Nro. empresa: ${detail.company.registrationNumber}`}
          </p>
          {detail.company.address && <p>Dirección: {detail.company.address}</p>}

          <h3>Usuarios</h3>
          <table>
            <thead>
              <tr>
                <th>Nombre</th>
                <th>Cédula</th>
                <th>Rol</th>
                <th>Estado</th>
              </tr>
            </thead>
            <tbody>
              {detail.users.length === 0 && (
                <tr>
                  <td colSpan={4}>Sin usuarios asociados.</td>
                </tr>
              )}
              {detail.users.map((user) => (
                <tr key={`${user.nationalId ?? user.id}-${user.pending}`}>
                  <td>{user.name ?? ''}</td>
                  <td>{user.nationalId ?? ''}</td>
                  <td>{user.role ? roleLabel(user.role) : ''}</td>
                  <td>{user.pending ? 'Pendiente: todavía no entró' : 'Activo'}</td>
                </tr>
              ))}
            </tbody>
          </table>

          <h4>Asociar usuario</h4>
          {notice && <p className="ok">{notice}</p>}
          {assignError && <p className="error">{assignError}</p>}
          <form onSubmit={(event) => void assign(event)}>
            <label>
              Cédula
              <input
                required
                value={form.nationalId}
                onChange={(event) => setForm({ ...form, nationalId: event.target.value })}
              />
            </label>
            <label>
              Nombre (obligatorio para un chofer que todavía no entró)
              <input maxLength={150} value={form.name} onChange={(event) => setForm({ ...form, name: event.target.value })} />
            </label>
            <label>
              Rol
              <select
                value={form.role}
                onChange={(event) => setForm({ ...form, role: event.target.value === 'DRIVER' ? 'DRIVER' : 'CITIZEN' })}
              >
                <option value="CITIZEN">Ciudadano (responsable de la empresa)</option>
                <option value="DRIVER">Chofer</option>
              </select>
            </label>
            <div className="actions">
              <button type="submit" disabled={saving}>
                Asociar
              </button>
            </div>
          </form>

          <h3>Choferes</h3>
          <table>
            <thead>
              <tr>
                <th>Nombre</th>
                <th>Cédula</th>
              </tr>
            </thead>
            <tbody>
              {detail.drivers.length === 0 && (
                <tr>
                  <td colSpan={2}>Sin choferes.</td>
                </tr>
              )}
              {detail.drivers.map((driver) => (
                <tr key={driver.id}>
                  <td>{driver.name}</td>
                  <td>{driver.nationalId}</td>
                </tr>
              ))}
            </tbody>
          </table>

          <h3 id="vehiculos-y-permisos" ref={permitsRef}>
            Vehículos y permisos
          </h3>
          <table>
            <thead>
              <tr>
                <th>Matrícula</th>
                <th>Marca y modelo</th>
                <th>PNC vigente hasta</th>
                <th>ITV vigente hasta</th>
              </tr>
            </thead>
            <tbody>
              {detail.vehicles.length === 0 && (
                <tr>
                  <td colSpan={4}>Sin vehículos.</td>
                </tr>
              )}
              {detail.vehicles.map((vehicle) => (
                <tr key={vehicle.vehicleId}>
                  <td>{vehicle.licensePlate}</td>
                  <td>{[vehicle.brand, vehicle.model].filter(Boolean).join(' ')}</td>
                  <td>
                    <PermitCell validUntil={vehicle.pncValidUntil} status={vehicle.pncStatus} />
                  </td>
                  <td>
                    <PermitCell validUntil={vehicle.itvValidUntil} status={vehicle.itvStatus} feminine />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>

          <h3>Casos de fiscalización</h3>
          <table>
            <thead>
              <tr>
                <th>N°</th>
                <th>Tipo</th>
                <th>Estado</th>
                <th>Vehículo</th>
                <th>Detectado</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {detail.cases.length === 0 && (
                <tr>
                  <td colSpan={6}>Sin casos.</td>
                </tr>
              )}
              {detail.cases.map((item) => (
                <tr key={item.id}>
                  <td>{item.id}</td>
                  <td>{caseTypeLabel(item.type)}</td>
                  <td>{caseStatusLabel(item.status)}</td>
                  <td>{item.licensePlate ?? ''}</td>
                  <td>{item.detectedAt ? whenInUruguay(item.detectedAt) : ''}</td>
                  <td>
                    <a href={`#/caso/${item.id}`}>Abrir</a>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}
    </>
  );
}
