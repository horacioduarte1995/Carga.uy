import { Text, View } from 'react-native';
import { WebView } from 'react-native-webview';

export function routePoints(geojson) {
  if (!geojson) {
    return [];
  }
  try {
    const geometry = JSON.parse(geojson);
    if (geometry.type !== 'LineString' || !Array.isArray(geometry.coordinates)) {
      return [];
    }
    return geometry.coordinates.flatMap(([lon, lat]) =>
      Number.isFinite(lat) && Number.isFinite(lon) ? [[lat, lon]] : []);
  } catch {
    return [];
  }
}

export function RouteMap({ plannedRoute }) {
  const points = routePoints(plannedRoute);
  if (points.length < 2) {
    return (
      <View style={empty}>
        <Text style={emptyText}>La ruta todavía no está calculada.</Text>
      </View>
    );
  }
  return (
    <WebView
      originWhitelist={['*']}
      source={{ html: mapHtml(points) }}
      style={{ flex: 1 }}
    />
  );
}

function mapHtml(points) {
  const line = JSON.stringify(points);
  return `<!DOCTYPE html>
<html>
<head>
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
  <style>html, body, #map { height: 100%; margin: 0; }</style>
</head>
<body>
  <div id="map"></div>
  <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
  <script>
    const line = ${line};
    const map = L.map('map');
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 19 }).addTo(map);
    const route = L.polyline(line, { color: '#163E63', weight: 5 }).addTo(map);
    map.fitBounds(route.getBounds(), { padding: [24, 24] });
  </script>
</body>
</html>`;
}

const empty = { flex: 1, alignItems: 'center', justifyContent: 'center', padding: 16, backgroundColor: '#E6ECE4' };
const emptyText = { color: '#4F5B67', fontSize: 14, textAlign: 'center' };
