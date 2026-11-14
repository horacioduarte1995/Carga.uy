import { FormEvent, useState } from 'react';
import { lookupPublicPermits, messageOf } from '../api';
import type { PublicPermit } from '../types';
import { PermitCell } from './OfficialPermitsScreen';

function displayName(permit: PublicPermit): string {
  return permit.publicName?.trim() || permit.name;
}

// Validación pública: una empresa cliente consulta una transportista sin autenticarse
export function PublicPermitScreen() {
  const [query, setQuery] = useState('');
  const [result, setResult] = useState<PublicPermit | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  async function search(event: FormEvent) {
    event.preventDefault();
    setLoading(true);
    setError(null);
    setResult(null);
    try {
      setResult(await lookupPublicPermits(query.trim()));
    } catch (err: unknown) {
      setError(messageOf(err, 'No se pudo consultar la empresa.'));
    } finally {
      setLoading(false);
    }
  }

  return (
    <section>
      <h2>Validar permisos</h2>
      <p>
        Consultá si una empresa transportista y sus vehículos tienen el Permiso Nacional de Circulación (PNC) y la
        Inspección Técnica Vehicular (ITV) vigentes. No hace falta iniciar sesión. «Por vencer» sigue vigente: vence en
        los próximos 30 días.
      </p>
      <form onSubmit={(event) => void search(event)}>
        <label>
          RUT o Nro. de empresa
          <input
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="214567890012 o RF15-001"
            required
          />
        </label>
        <button type="submit" disabled={loading || query.trim() === ''}>
          {loading ? 'Consultando…' : 'Consultar'}
        </button>
      </form>
      {error && <p className="error">{error}</p>}
      {result && (
        <>
          <h3>{displayName(result)}</h3>
          <p>
            {result.publicName && result.publicName !== result.name && (
              <>
                Razón social {result.name}
                <br />
              </>
            )}
            RUT {result.rut}
            {result.registrationNumber && (
              <>
                <br />
                Nro. de empresa {result.registrationNumber}
              </>
            )}
          </p>
          {result.vehicles.length === 0 ? (
            <p className="error">Esta empresa no tiene vehículos registrados, así que no se puede dar por habilitada.</p>
          ) : result.permitsCurrent ? (
            <p className="ok">El permiso y la ITV están vigentes en todos los vehículos.</p>
          ) : (
            <p className="error">Hay vehículos sin el permiso o la ITV vigentes.</p>
          )}
          {result.vehicles.length > 0 && (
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
                {result.vehicles.map((vehicle) => (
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
          )}
        </>
      )}
    </section>
  );
}
