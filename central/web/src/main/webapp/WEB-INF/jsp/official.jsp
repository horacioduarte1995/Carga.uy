<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Funcionario</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
    <%-- Leaflet 1.9.4 desde cdnjs, con integrity: si el CDN sirviera otro archivo, el navegador no lo usa --%>
    <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/leaflet.css"
          integrity="sha384-sHL9NAb7lN7rfvG5lfHpm643Xkcjzp4jFvuavGOndn6pjVqS6ny56CAt3nsEVT4H" crossorigin="anonymous">
    <style>
        .route-form { display: flex; flex-wrap: wrap; align-items: flex-end; gap: 8px 12px; }
        .route-form label { margin-bottom: 0; }
        .route-form input { width: 10rem; }
        #route-map { height: 420px; border: 1px solid #ccc; margin: 12px 0; }
        #route-status.error { color: #b42318; }
        .route-stop {
            background: #1f4e79; color: #fff; border: 2px solid #fff; border-radius: 50%;
            box-shadow: 0 0 0 1px #1f4e79; font: bold 12px/18px Arial, Helvetica, sans-serif; text-align: center;
        }
    </style>
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Frontoffice de funcionario — ${user.name}</p>
</header>
<nav>
    <a href="${pageContext.request.contextPath}/official/cases">Bandeja</a>
    <a href="${pageContext.request.contextPath}/logout">Cerrar sesion</a>
</nav>
<main>
    <h2>Ruta del viaje</h2>
    <form id="route-form" class="route-form">
        <label for="waybill-id">Guía N°
            <input type="number" id="waybill-id" min="1" step="1" required>
        </label>
        <button type="submit">Ver ruta</button>
    </form>
    <p id="route-status" role="status" aria-live="polite">Ingresá el número de la Guía para ver por dónde pasó el vehículo.</p>
    <div id="route-map"></div>
    <table id="route-table" hidden>
        <thead><tr><th>N°</th><th>Hora (Uruguay)</th><th>Latitud</th><th>Longitud</th></tr></thead>
        <tbody></tbody>
    </table>
</main>

<script src="https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/leaflet.js"
        integrity="sha384-cxOPjt7s7Iz04uaHJceBmS+qpjv2JkIHNVcuOrM+YHwZOmJGBXI00mdUXEq65HTH" crossorigin="anonymous"></script>
<script>
(function () {
    // Concatenación y no template literals: en un JSP, el servidor evalúa como EL todo lo que empieza con
    // signo de pesos y llave, aunque esté dentro de un script o de un comentario
    var ctx = '${pageContext.request.contextPath}';
    var form = document.getElementById('route-form');
    var input = document.getElementById('waybill-id');
    var status = document.getElementById('route-status');
    var table = document.getElementById('route-table');
    var map = null;
    var layer = null;

    // El mapa base viene de internet. Sin él, la tabla de abajo sigue mostrando la ruta
    if (window.L) {
        map = L.map('route-map').setView([-32.8, -56.0], 6);
        L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
            maxZoom: 19,
            attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
        }).addTo(map);
    } else {
        document.getElementById('route-map').hidden = true;
    }

    function show(message, isError) {
        status.textContent = message;
        status.className = isError ? 'error' : '';
    }

    function hour(iso) {
        return new Date(iso).toLocaleTimeString('es-UY', { timeZone: 'America/Montevideo', hour12: false });
    }

    function draw(id, route) {
        var points = route.features.map(function (f) {
            // GeoJSON trae [longitud, latitud] (RFC 7946); Leaflet espera [latitud, longitud]
            return { at: f.properties.measuredAt, lat: f.geometry.coordinates[1], lon: f.geometry.coordinates[0] };
        });
        var rows = table.tBodies[0];
        rows.innerHTML = '';
        if (layer) { layer.remove(); layer = null; }
        if (points.length === 0) {
            table.hidden = true;
            show('La Guía ' + id + ' todavía no tiene posiciones.', false);
            return;
        }
        points.forEach(function (p, i) {
            var tr = rows.insertRow();
            [String(i + 1), hour(p.at), p.lat.toFixed(5), p.lon.toFixed(5)].forEach(function (text) {
                tr.insertCell().textContent = text;
            });
        });
        table.hidden = false;
        var plural = points.length === 1 ? ' posición' : ' posiciones';
        show('Guía ' + id + ': ' + points.length + plural + ', de ' + hour(points[0].at)
            + ' a ' + hour(points[points.length - 1].at) + '.', false);
        if (!map) { return; }
        var latlngs = points.map(function (p) { return [p.lat, p.lon]; });
        layer = L.layerGroup().addTo(map);
        L.polyline(latlngs, { color: '#1f4e79', weight: 4, opacity: 0.8 }).addTo(layer);
        points.forEach(function (p, i) {
            L.marker([p.lat, p.lon], {
                icon: L.divIcon({ className: 'route-stop', html: String(i + 1), iconSize: [22, 22] }),
                title: 'Posición ' + (i + 1)
            }).bindPopup('Posición ' + (i + 1) + ' · ' + hour(p.at)).addTo(layer);
        });
        if (latlngs.length === 1) {
            map.setView(latlngs[0], 15);
        } else {
            map.fitBounds(L.latLngBounds(latlngs), { padding: [30, 30], maxZoom: 16 });
        }
    }

    function load(id) {
        show('Buscando la ruta de la Guía ' + id + '…', false);
        fetch(ctx + '/api/waybills/' + encodeURIComponent(id) + '/route', {
            credentials: 'same-origin', headers: { 'Accept': 'application/json' }
        }).then(function (resp) {
            if (resp.status === 401) { throw new Error('La sesión venció. Entrá de nuevo como funcionario.'); }
            if (resp.status === 403) { throw new Error('Solo un funcionario puede ver la ruta de un viaje.'); }
            if (resp.status === 404) { throw new Error('No existe la Guía ' + id + '.'); }
            if (!resp.ok) { throw new Error('El central respondió ' + resp.status + '. Probá de nuevo.'); }
            return resp.json();
        }).then(function (route) {
            draw(id, route);
        }).catch(function (err) {
            table.hidden = true;
            if (layer) { layer.remove(); layer = null; }
            show(err.message, true);
        });
    }

    form.addEventListener('submit', function (event) {
        event.preventDefault();
        var id = input.value.trim();
        if (!/^[1-9][0-9]*$/.test(id)) {
            show('El número de Guía es un entero mayor que cero.', true);
            return;
        }
        // Deja el número en la dirección, para recargar o compartir la misma ruta
        history.replaceState(null, '', '?waybillId=' + id);
        load(id);
    });

    var fromUrl = new URLSearchParams(location.search).get('waybillId');
    if (fromUrl && /^[1-9][0-9]*$/.test(fromUrl)) {
        input.value = fromUrl;
        load(fromUrl);
    }
})();
</script>
</body>
</html>
