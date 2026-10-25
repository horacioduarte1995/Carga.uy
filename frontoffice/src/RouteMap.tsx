import { useEffect, useRef } from 'react';
import * as L from 'leaflet';
import 'leaflet/dist/leaflet.css';

export interface RoutePoint {
  lat: number;
  lon: number;
  label: string;
}

export function RouteMap({ points }: { points: RoutePoint[] }) {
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
    if (points.length === 0) {
      return;
    }
    const latlngs = points.map((point) => [point.lat, point.lon] as [number, number]);
    L.polyline(latlngs, { color: '#1f4e79', weight: 4, opacity: 0.8 }).addTo(layer);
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
    if (latlngs.length === 1) {
      map.setView(latlngs[0], 15);
    } else {
      map.fitBounds(L.latLngBounds(latlngs), { padding: [30, 30], maxZoom: 16 });
    }
  }, [points]);

  return <div ref={container} className="route-map" />;
}
