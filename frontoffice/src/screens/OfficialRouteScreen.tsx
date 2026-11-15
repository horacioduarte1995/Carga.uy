import { useEffect, useState, type FormEvent } from 'react';
import { getOfficialTrip, messageOf, RequestError } from '../api';
import { hourInUruguay } from '../labels';
import { plannedLine, RouteMap, trackedPoints } from '../RouteMap';
import type { TripDetail } from '../types';

const WAYBILL_ID = /^[1-9]\d*$/;

export function OfficialRouteScreen({
  waybillId,
  onSignedOut,
}: {
  waybillId: string | null;
  onSignedOut: (message?: string) => void;
}) {
  const [input, setInput] = useState(waybillId ?? '');
  const [trip, setTrip] = useState<TripDetail | null>(null);
  const [status, setStatus] = useState('Ingresá el número de la Guía para ver por dónde pasó el vehículo.');
  const [failed, setFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    setInput(waybillId ?? '');
    if (!waybillId) {
      setTrip(null);
      setFailed(false);
      setStatus('Ingresá el número de la Guía para ver por dónde pasó el vehículo.');
      return;
    }
    let active = true;
    setTrip(null);
    setFailed(false);
    setStatus(`Buscando la ruta de la Guía ${waybillId}…`);
    getOfficialTrip(Number(waybillId))
      .then((detail) => {
        if (!active) {
          return;
        }
        setTrip(detail);
        const points = trackedPoints(detail.recorrida);
        if (points.length === 0) {
          setStatus(`La Guía ${waybillId} todavía no tiene posiciones.`);
          return;
        }
        const from = hourInUruguay(points[0].label);
        const to = hourInUruguay(points[points.length - 1].label);
        const plural = points.length === 1 ? ' posición' : ' posiciones';
        setStatus(`Guía ${waybillId}: ${points.length}${plural}, de ${from} a ${to}.`);
      })
      .catch((err: unknown) => {
        if (!active) {
          return;
        }
        setTrip(null);
        setFailed(true);
        if (err instanceof RequestError && err.status === 401) {
          onSignedOut(messageOf(err, 'La sesión venció. Entrá de nuevo como funcionario.'));
          return;
        }
        setStatus(messageOf(err, 'No se pudo cargar la ruta.'));
      });
    return () => {
      active = false;
    };
  }, [waybillId, attempt, onSignedOut]);

  useEffect(() => {
    if (!waybillId || trip?.estado !== 'IN_PROGRESS' || String(trip.id) !== waybillId) {
      return;
    }
    let active = true;
    const timer = window.setInterval(() => {
      getOfficialTrip(Number(waybillId))
        .then((detail) => {
          if (!active || String(detail.id) !== waybillId) {
            return;
          }
          setTrip(detail);
        })
        .catch(() => {
          // Se mantiene la ruta que ya se mostró.
        });
    }, 5000);
    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, [trip?.estado, trip?.id, waybillId]);

  function submit(event: FormEvent) {
    event.preventDefault();
    const id = input.trim();
    if (!WAYBILL_ID.test(id)) {
      setFailed(true);
      setStatus('El número de Guía es un entero mayor que cero.');
      return;
    }
    const next = `#/ruta?waybillId=${id}`;
    if (window.location.hash === next) {
      setAttempt((current) => current + 1);
      return;
    }
    window.location.hash = next;
  }

  const points = trackedPoints(trip?.recorrida).map((point) => ({
    ...point,
    label: point.label ? hourInUruguay(point.label) : '',
  }));
  const planned = plannedLine(trip?.prevista);
  const deviations = (trip?.desvios ?? []).map((point) => ({
    lat: point.latitud,
    lon: point.longitud,
    label: `Desvío · ${Math.round(point.metros)} m`,
  }));

  return (
    <>
      <h2>Ruta del viaje</h2>
      <form className="route-form" onSubmit={submit}>
        <label htmlFor="waybill-id">
          Guía N°
          <input
            id="waybill-id"
            type="number"
            min={1}
            step={1}
            required
            value={input}
            onChange={(event) => setInput(event.target.value)}
          />
        </label>
        <button type="submit">Ver ruta</button>
      </form>
      <p id="route-status" role="status" className={failed ? 'error' : undefined}>
        {status}
      </p>
      {trip?.pesajesDesactualizados && (
        <p className="warn">Los pesajes guardados pueden estar desactualizados: Balanzas no respondió la última consulta.</p>
      )}
      {trip && (
        <p className="route-legend">
          <span className="planned">Ruta prevista</span>
          <span className="tracked">Recorrida</span>
          <span className="deviation">Desvío</span>
        </p>
      )}
      <RouteMap points={points} planned={planned} deviations={deviations} />
      {trip && (
        <p>
          <a href={`#/viajes/${trip.id}`}>Ver el viaje y los pesajes</a>
        </p>
      )}
      {points.length > 0 && (
        <table>
          <thead>
            <tr>
              <th>N°</th>
              <th>Hora (Uruguay)</th>
              <th>Latitud</th>
              <th>Longitud</th>
            </tr>
          </thead>
          <tbody>
            {points.map((row, index) => (
              <tr key={`${row.label}-${index}`}>
                <td>{index + 1}</td>
                <td>{row.label}</td>
                <td>{row.lat.toFixed(5)}</td>
                <td>{row.lon.toFixed(5)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </>
  );
}
