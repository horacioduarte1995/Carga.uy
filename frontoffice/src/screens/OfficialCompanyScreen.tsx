import { useEffect, useState } from 'react';
import { getOfficialCompany, messageOf, RequestError } from '../api';
import { caseStatusLabel, caseTypeLabel, roleLabel } from '../labels';
import type { CompanyDetail } from '../types';

// Hoy en Uruguay, como YYYY-MM-DD, para comparar con las fechas de vigencia
function todayInUruguay(): string {
  return new Date().toLocaleDateString('en-CA', { timeZone: 'America/Montevideo' });
}

function whenInUruguay(iso: string): string {
  return new Date(iso).toLocaleString('es-UY', { timeZone: 'America/Montevideo', dateStyle: 'short', timeStyle: 'short' });
}

function validity(date: string | null | undefined, today: string): string {
  if (!date) {
    return 'Sin dato';
  }
  return date < today ? `${date} (vencido)` : date;
}

// RF-07: lo que el funcionario consulta de una empresa: sus usuarios y choferes, sus vehículos con
// la vigencia del PNC y la ITV, y sus casos de fiscalización
export function OfficialCompanyScreen({
  companyId,
  onSignedOut,
}: {
  companyId: number;
  onSignedOut: (message?: string) => void;
}) {
  const [detail, setDetail] = useState<CompanyDetail | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    setDetail(null);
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
  }, [companyId, onSignedOut]);

  const today = todayInUruguay();

  return (
    <>
      <p>
        <a href="#/empresas">Volver a las empresas</a>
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
              </tr>
            </thead>
            <tbody>
              {detail.users.length === 0 && (
                <tr>
                  <td colSpan={3}>Sin usuarios asociados.</td>
                </tr>
              )}
              {detail.users.map((user) => (
                <tr key={user.id}>
                  <td>{user.name ?? ''}</td>
                  <td>{user.nationalId ?? ''}</td>
                  <td>{user.role ? roleLabel(user.role) : ''}</td>
                </tr>
              ))}
            </tbody>
          </table>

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

          <h3>Vehículos y permisos</h3>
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
                <tr key={vehicle.id}>
                  <td>{vehicle.licensePlate}</td>
                  <td>{[vehicle.brand, vehicle.model].filter(Boolean).join(' ')}</td>
                  <td>{validity(vehicle.pncValidUntil, today)}</td>
                  <td>{validity(vehicle.itvValidUntil, today)}</td>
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
