import { useEffect, useState } from 'react';
import { getOfficialTrip, messageOf, RequestError } from '../api';
import { hourInUruguay, waybillStatusLabel } from '../labels';
import { plannedLine, RouteMap, trackedPoints, type RoutePoint } from '../RouteMap';
import type { TripDetail } from '../types';
import { dayText, excessLabel, kilos, whenText } from './tripFormat';

function deviationPoints(trip: TripDetail): RoutePoint[] {
  return (trip.desvios ?? []).map((point) => ({
    lat: point.latitud,
    lon: point.longitud,
    label: `Desvío · ${Math.round(point.metros)} m · ${hourInUruguay(point.hora)}`,
  }));
}

export function OfficialTripScreen({
  waybillId,
  onSignedOut,
}: {
  waybillId: number;
  onSignedOut: (message?: string) => void;
}) {
  const [trip, setTrip] = useState<TripDetail | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    setTrip(null);
    setError(null);
    getOfficialTrip(waybillId)
      .then((detail) => {
        if (!active) {
          return;
        }
        setTrip(detail);
        setError(null);
      })
      .catch((err: unknown) => {
        if (!active) {
          return;
        }
        setTrip(null);
        if (err instanceof RequestError && err.status === 401) {
          onSignedOut('La sesión venció. Entrá de nuevo.');
          return;
        }
        setError(messageOf(err, 'No se pudo cargar el viaje.'));
      });
    return () => {
      active = false;
    };
  }, [waybillId, onSignedOut]);

  useEffect(() => {
    if (trip?.id !== waybillId || trip.estado !== 'IN_PROGRESS') {
      return;
    }
    let active = true;
    const timer = window.setInterval(() => {
      getOfficialTrip(waybillId)
        .then((detail) => {
          if (!active || detail.id !== waybillId) {
            return;
          }
          setTrip(detail);
          setError(null);
        })
        .catch(() => {
          // El viaje sigue en pantalla con lo último que llegó.
        });
    }, 5000);
    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, [trip?.id, trip?.estado, waybillId]);

  const points = trackedPoints(trip?.recorrida);
  const planned = plannedLine(trip?.prevista);
  const deviations = trip ? deviationPoints(trip) : [];
  const polling = trip?.estado === 'IN_PROGRESS';

  return (
    <>
      <p>
        <a href="#/viajes">Volver a viajes</a>
      </p>
      <h2>Guía {waybillId}</h2>
      {error && <p className="error">{error}</p>}
      {!trip && !error && <p>Cargando el viaje…</p>}
      {trip && (
        <>
          <p>
            {waybillStatusLabel(trip.estado)} · {dayText(trip.fecha)} · {trip.empresa} · {trip.matricula ?? 'sin matrícula'}
          </p>
          <p>
            {trip.origen} → {trip.destino}
          </p>
          {polling && <p className="note">Viaje en curso: el mapa se actualiza cada 5 segundos.</p>}
          {trip.pesajesDesactualizados && (
            <p className="warn">Los pesajes guardados pueden estar desactualizados: Balanzas no respondió la última consulta.</p>
          )}
          <p className="route-legend">
            <span className="planned">Ruta prevista</span>
            <span className="tracked">Recorrida</span>
            <span className="deviation">Desvío (más de {Math.round(trip.toleranciaMetros)} m)</span>
          </p>
          <RouteMap points={points} planned={planned} deviations={deviations} />
          {points.length === 0 && <p className="note">Esta guía todavía no tiene posiciones.</p>}
          {deviations.length > 0 && (
            <p className="note">
              {deviations.length === 1 ? 'Hay 1 posición' : `Hay ${deviations.length} posiciones`} fuera de la ruta prevista.
            </p>
          )}
          <h3>Pesajes</h3>
          {trip.pesajes.length === 0 && <p className="note">No hay pesajes guardados para esta guía.</p>}
          {trip.pesajes.length > 0 && (
            <table>
              <thead>
                <tr>
                  <th>Balanza</th>
                  <th>Fecha</th>
                  <th>Peso bruto</th>
                  <th>Exceso</th>
                </tr>
              </thead>
              <tbody>
                {trip.pesajes.map((row) => (
                  <tr key={row.id}>
                    <td>{row.balanza}</td>
                    <td>{whenText(row.fecha)}</td>
                    <td>{kilos(row.pesoBrutoKg)}</td>
                    <td className={row.exceso ? 'excess' : undefined}>{excessLabel(row.exceso)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </>
      )}
    </>
  );
}
