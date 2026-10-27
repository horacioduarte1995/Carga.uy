import { useEffect, useState, type FormEvent } from 'react';
import { getRoute, messageOf, RequestError } from '../api';
import { hourInUruguay } from '../labels';
import { RouteMap, type RoutePoint } from '../RouteMap';
import type { RouteCollection } from '../types';

const WAYBILL_ID = /^[1-9]\d*$/;

function pointsOf(route: RouteCollection): RoutePoint[] {
  return route.features.flatMap((feature) => {
    const coordinates = feature.geometry?.coordinates;
    if (!coordinates) {
      return [];
    }
    // GeoJSON trae [longitud, latitud]; el mapa espera [latitud, longitud].
    const [lon, lat] = coordinates;
    if (!Number.isFinite(lat) || !Number.isFinite(lon)) {
      return [];
    }
    const at = feature.properties?.measuredAt ?? '';
    return [{ lat, lon, label: at ? hourInUruguay(at) : '' }];
  });
}

export function OfficialRouteScreen({
  waybillId,
  onSignedOut,
}: {
  waybillId: string | null;
  onSignedOut: (message?: string) => void;
}) {
  const [input, setInput] = useState(waybillId ?? '');
  const [points, setPoints] = useState<RoutePoint[]>([]);
  const [rows, setRows] = useState<{ at: string; lat: number; lon: number }[]>([]);
  const [status, setStatus] = useState('Ingresá el número de la Guía para ver por dónde pasó el vehículo.');
  const [failed, setFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    setInput(waybillId ?? '');
    if (!waybillId) {
      setPoints([]);
      setRows([]);
      setFailed(false);
      setStatus('Ingresá el número de la Guía para ver por dónde pasó el vehículo.');
      return;
    }
    setPoints([]);
    setRows([]);

    let active = true;
    setFailed(false);
    setStatus(`Buscando la ruta de la Guía ${waybillId}…`);
    getRoute(waybillId)
      .then((route) => {
        if (!active) {
          return;
        }
        const next = pointsOf(route);
        setPoints(next);
        setRows(
          next.map((point) => ({
            at: point.label,
            lat: point.lat,
            lon: point.lon,
          })),
        );
        if (next.length === 0) {
          setStatus(`La Guía ${waybillId} todavía no tiene posiciones.`);
          return;
        }
        const plural = next.length === 1 ? ' posición' : ' posiciones';
        setStatus(
          `Guía ${waybillId}: ${next.length}${plural}, de ${next[0].label} a ${next[next.length - 1].label}.`,
        );
      })
      .catch((err: unknown) => {
        if (!active) {
          return;
        }
        setPoints([]);
        setRows([]);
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
      <RouteMap points={points} />
      {rows.length > 0 && (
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
            {rows.map((row, index) => (
              <tr key={`${row.at}-${index}`}>
                <td>{index + 1}</td>
                <td>{row.at}</td>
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
