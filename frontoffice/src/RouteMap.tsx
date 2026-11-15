import { useEffect, useRef } from 'react';
import * as L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import type { RouteCollection } from './types';

export interface RoutePoint {
  lat: number;
  lon: number;
  label: string;
}

export function trackedPoints(raw: string | null | undefined): RoutePoint[] {
  if (!raw) {
    return [];
  }
  let route: RouteCollection;
  try {
    route = JSON.parse(raw) as RouteCollection;
  } catch {
    return [];
  }
  if (!Array.isArray(route.features)) {
    return [];
  }
  return route.features.flatMap((feature) => {
    const coordinates = feature.geometry?.coordinates;
    if (!coordinates || feature.geometry?.type === 'LineString') {
      return [];
    }
    const [lon, lat] = coordinates;
    if (!Number.isFinite(lat) || !Number.isFinite(lon)) {
      return [];
    }
    const at = feature.properties?.measuredAt ?? '';
    return [{ lat, lon, label: at }];
  });
}

/** GeoJSON LineString: coordenadas [longitud, latitud]. El mapa usa [latitud, longitud]. */
export function plannedLine(raw: string | null | undefined): [number, number][] {
  if (!raw) {
    return [];
  }
  try {
    const geometry = JSON.parse(raw) as { type?: string; coordinates?: [number, number][] };
    if (geometry.type !== 'LineString' || !Array.isArray(geometry.coordinates)) {
      return [];
    }
    return geometry.coordinates.flatMap(([lon, lat]) =>
      Number.isFinite(lat) && Number.isFinite(lon) ? [[lat, lon] as [number, number]] : [],
    );
  } catch {
    return [];
  }
}

export function RouteMap({
  points,
  planned = [],
  deviations = [],
}: {
  points: RoutePoint[];
  planned?: [number, number][];
  deviations?: RoutePoint[];
}) {
  const container = useRef<HTMLDivElement>(null);
  const mapRef = useRef<L.Map | null>(null);
  const layerRef = useRef<L.LayerGroup | null>(null);

  useEffect(() => {
    const element = container.current;
    if (!element || mapRef.current) {
      return;
    }
    const map = L.map(element).setView([-32.8, -56.0], 6);
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
    }).addTo(map);
    layerRef.current = L.layerGroup().addTo(map);
    mapRef.current = map;
    return () => {
      map.remove();
      mapRef.current = null;
      layerRef.current = null;
    };
  }, []);

  useEffect(() => {
    const map = mapRef.current;
    const layer = layerRef.current;
    if (!map || !layer) {
      return;
    }
    layer.clearLayers();
    if (planned.length > 1) {
      L.polyline(planned, { color: '#c47b2b', weight: 4, opacity: 0.85, dashArray: '8 8' }).addTo(layer);
    }
    const latlngs = points.map((point) => [point.lat, point.lon] as [number, number]);
    if (latlngs.length > 1) {
      L.polyline(latlngs, { color: '#1f4e79', weight: 4, opacity: 0.9 }).addTo(layer);
    }
    points.forEach((point, index) => {
      L.marker([point.lat, point.lon], {
        icon: L.divIcon({
          className: 'route-stop',
          html: String(index + 1),
          iconSize: [22, 22],
          iconAnchor: [11, 11],
        }),
        title: `Posición ${index + 1}`,
      })
        .bindPopup(`Posición ${index + 1} · ${point.label}`)
        .addTo(layer);
    });
    deviations.forEach((point) => {
      L.circleMarker([point.lat, point.lon], {
        radius: 7,
        color: '#9b2c2c',
        fillColor: '#9b2c2c',
        fillOpacity: 0.9,
      })
        .bindPopup(point.label)
        .addTo(layer);
    });
    const bounds = [...planned, ...latlngs, ...deviations.map((point) => [point.lat, point.lon] as [number, number])];
    if (bounds.length === 1) {
      map.setView(bounds[0], 15);
    } else if (bounds.length > 1) {
      map.fitBounds(L.latLngBounds(bounds), { padding: [30, 30], maxZoom: 16 });
    }
  }, [points, planned, deviations]);

  return <div ref={container} className="route-map" />;
}
