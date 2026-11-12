import { useEffect, useState } from 'react';
import { listVehiclePermits, messageOf, RequestError } from '../api';
import { permitStatusLabel } from '../labels';
import type { PermitStatus, VehiclePermit } from '../types';

// YYYY-MM-DD a DD/MM/YYYY
function day(date: string): string {
  const [year, month, dayOfMonth] = date.split('-');
  return `${dayOfMonth}/${month}/${year}`;
}

function needsAttention(vehicle: VehiclePermit): boolean {
  return vehicle.pncStatus !== 'VALID' || vehicle.itvStatus !== 'VALID';
}

// Vencido o sin dato pesa más que por vencer: es lo que hace que un viaje abra un caso
function hasProblem(vehicle: VehiclePermit): boolean {
  const bad: PermitStatus[] = ['EXPIRED', 'MISSING'];
  return bad.includes(vehicle.pncStatus) || bad.includes(vehicle.itvStatus);
}

// La fecha de vigencia y su estado. El estado lo calcula el central (RF-08)
export function PermitCell({
  validUntil,
  status,
  feminine = false,
}: {
  validUntil: string | null;
  status: PermitStatus;
  feminine?: boolean;
}) {
  return (
    <>
      {validUntil && <>{day(validUntil)} </>}
      <span className={`permit permit-${status.toLowerCase()}`}>{permitStatusLabel(status, feminine)}</span>
    </>
  );
}

// Agrupa respetando el orden del central: por empresa y matrícula
function byCompany(vehicles: VehiclePermit[]): { companyId: number; companyName: string; vehicles: VehiclePermit[] }[] {
  const groups: { companyId: number; companyName: string; vehicles: VehiclePermit[] }[] = [];
  for (const vehicle of vehicles) {
    const last = groups[groups.length - 1];
    if (last && last.companyId === vehicle.companyId) {
      last.vehicles.push(vehicle);
    } else {
      groups.push({ companyId: vehicle.companyId, companyName: vehicle.companyName, vehicles: [vehicle] });
    }
  }
  return groups;
}

// RF-08: el funcionario fiscaliza los permisos y el estado de los vehículos de todas las empresas
export function OfficialPermitsScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [vehicles, setVehicles] = useState<VehiclePermit[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [onlyAttention, setOnlyAttention] = useState(false);

  useEffect(() => {
    let active = true;
    listVehiclePermits()
      .then((loaded) => {
        if (active) {
          setVehicles(loaded);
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
        setError(messageOf(err, 'No se pudieron cargar los vehículos.'));
      });
    return () => {
      active = false;
    };
  }, [onSignedOut]);

  const shown = vehicles === null ? [] : vehicles.filter((vehicle) => !onlyAttention || needsAttention(vehicle));
  const withProblems = vehicles?.filter(hasProblem).length ?? 0;
  const expiring = vehicles?.filter((vehicle) => needsAttention(vehicle) && !hasProblem(vehicle)).length ?? 0;

  return (
    <>
      <h2>Permisos y vehículos</h2>
      <p>
        Vigencia del Permiso Nacional de Circulación (PNC) y de la Inspección Técnica Vehicular (ITV) de los vehículos
        de cada empresa. «Por vencer» quiere decir que vence en los próximos 30 días.
      </p>
      {error && <p className="error">{error}</p>}
      {!vehicles && !error && <p>Cargando…</p>}
      {vehicles && (
        <>
          <p>
            <strong>{vehicles.length}</strong> vehículos: <strong>{vehicles.length - withProblems - expiring}</strong> al
            día, <strong>{expiring}</strong> por vencer y <strong>{withProblems}</strong> con algún documento vencido o
            sin dato.
          </p>
          <label className="check">
            <input type="checkbox" checked={onlyAttention} onChange={(event) => setOnlyAttention(event.target.checked)} />
            Mostrar solo los que requieren atención
          </label>
          {shown.length === 0 && (
            <p>{onlyAttention ? 'Todos los vehículos tienen el PNC y la ITV al día.' : 'No hay vehículos registrados.'}</p>
          )}
          {byCompany(shown).map((group) => (
            <section key={group.companyId}>
              <h3>
                <a href={`#/empresas/${group.companyId}`}>{group.companyName}</a>
              </h3>
              <table>
                <thead>
                  <tr>
                    <th>Matrícula</th>
                    <th>Marca y modelo</th>
                    <th>N° de PNC</th>
                    <th>PNC vigente hasta</th>
                    <th>ITV vigente hasta</th>
                  </tr>
                </thead>
                <tbody>
                  {group.vehicles.map((vehicle) => (
                    <tr key={vehicle.vehicleId}>
                      <td>{vehicle.licensePlate}</td>
                      <td>{[vehicle.brand, vehicle.model].filter(Boolean).join(' ')}</td>
                      <td>{vehicle.pncNumber ?? ''}</td>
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
            </section>
          ))}
        </>
      )}
    </>
  );
}
