import { useEffect, useState, type FormEvent } from 'react';
import { assignWaybill, getWaybill, listAuthorizedVehicles, listDrivers, messageOf, RequestError } from '../api';
import type { AssignableDriver, AssignableVehicle, Waybill } from '../types';
import { tonnesText } from '../units';

export function AssignWaybillScreen({
  waybillId,
  onSignedOut,
}: {
  waybillId: number;
  onSignedOut: (message?: string) => void;
}) {
  const [waybill, setWaybill] = useState<Waybill | null>(null);
  const [vehicles, setVehicles] = useState<AssignableVehicle[]>([]);
  const [drivers, setDrivers] = useState<AssignableDriver[]>([]);
  const [vehicleId, setVehicleId] = useState('');
  const [driverId, setDriverId] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(null);
    Promise.all([getWaybill(waybillId), listAuthorizedVehicles(waybillId), listDrivers()])
      .then(([detail, vehicleList, driverList]) => {
        if (!active) {
          return;
        }
        setWaybill(detail);
        setVehicles(vehicleList);
        setDrivers(driverList);
      })
      .catch((err: unknown) => {
        if (!active) {
          return;
        }
        if (err instanceof RequestError && err.status === 401) {
          onSignedOut(messageOf(err, 'La sesión venció. Entrá de nuevo.'));
          return;
        }
        setError(messageOf(err, 'No se pudo abrir la guía.'));
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [waybillId, onSignedOut]);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setSaving(true);
    setError(null);
    try {
      await assignWaybill(waybillId, Number(vehicleId), Number(driverId));
      window.location.hash = `#/guias?assigned=${waybillId}`;
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut(messageOf(err, 'La sesión venció. Entrá de nuevo.'));
        return;
      }
      setError(messageOf(err, 'No se pudo asignar la guía.'));
    } finally {
      setSaving(false);
    }
  }

  if (loading) {
    return <p>Cargando…</p>;
  }

  if (!waybill) {
    return (
      <>
        <p>
          <a href="#/guias">Volver al listado</a>
        </p>
        <h2>Asignar guía</h2>
        {error && <p className="error">{error}</p>}
      </>
    );
  }

  return (
    <>
      <p>
        <a href="#/guias">Volver al listado</a>
      </p>
      <h2>Asignar guía (flujo A1)</h2>
      <p>
        Viaje: <strong>{waybill.tripDate}</strong> — {waybill.origin}
        {waybill.originAddress ? ` (${waybill.originAddress})` : ''} → {waybill.destination}
        {waybill.destinationAddress ? ` (${waybill.destinationAddress})` : ''}
        <br />
        Carga: {waybill.cargoType?.name ?? ''} ({tonnesText(waybill.volume)} t) — Rubro: {waybill.industry?.name ?? ''}
      </p>
      {waybill.routeNotice && <p className="error">{waybill.routeNotice}</p>}
      {error && <p className="error">{error}</p>}
      <form onSubmit={(event) => void submit(event)}>
        <label>
          Vehículo habilitado (PNC e ITV vigentes)
          <select value={vehicleId} onChange={(event) => setVehicleId(event.target.value)} required>
            <option value="">-- seleccionar --</option>
            {vehicles.map((vehicle) => (
              <option key={vehicle.id} value={vehicle.id}>
                {vehicle.licensePlate} — {vehicle.configuration ?? ''}
              </option>
            ))}
          </select>
        </label>
        <label>
          Chofer
          <select value={driverId} onChange={(event) => setDriverId(event.target.value)} required>
            <option value="">-- seleccionar --</option>
            {drivers.map((driver) => (
              <option key={driver.id} value={driver.id}>
                {driver.name} (CI {driver.nationalId})
              </option>
            ))}
          </select>
        </label>
        <div className="actions">
          <button type="submit" disabled={saving}>
            Confirmar asignación
          </button>
        </div>
      </form>
      {vehicles.length === 0 && <p className="error">No hay vehículos habilitados para la fecha del viaje.</p>}
    </>
  );
}
