import { useEffect, useState } from 'react';
import { listDriverTrips, messageOf, RequestError, type DriverTrip } from '../api';
import { waybillStatusLabel } from '../labels';
import { tonnesText } from '../units';

export function DriverScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [trips, setTrips] = useState<DriverTrip[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    listDriverTrips()
      .then((items) => {
        if (active) {
          setTrips(items);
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
        setError(messageOf(err, 'No se pudieron cargar los viajes.'));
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

  if (loading) {
    return <p>Cargando…</p>;
  }
  if (error) {
    return <p className="error">{error}</p>;
  }
  if (trips.length === 0) {
    return <p>Aún no tiene viajes asignados.</p>;
  }

  return (
    <>
      <h2>{trips.length === 1 ? 'Viaje asignado' : 'Viajes asignados'}</h2>
      {trips.map((trip) => (
        <section className="case-sheet" key={trip.id}>
          <p>Guía: {trip.id}</p>
          <p>Fecha: {trip.tripDate}</p>
          <p>Origen: {trip.origin}</p>
          <p>Destino: {trip.destination}</p>
          <p>Rubro: {trip.industry}</p>
          <p>Tipo de carga: {trip.cargoType}</p>
          <p>Volumen: {tonnesText(trip.volume)} t</p>
          <p>Matrícula: {trip.licensePlate ?? '—'}</p>
          <p>
            Estado:{' '}
            <span className={`state state-${trip.status.toLowerCase().replaceAll('_', '-')}`}>
              {waybillStatusLabel(trip.status)}
            </span>
          </p>
        </section>
      ))}
    </>
  );
}
