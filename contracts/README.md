# Contratos entre componentes

Un contrato dice qué manda y qué devuelve cada pieza del sistema. Mientras se
respete, cada integrante trabaja sin mirar el código de los demás.

| Archivo | Qué define | Lo implementa | Lo usa |
|---|---|---|---|
| [position-event.schema.json](position-event.schema.json) | Mensaje de posición en la cola `eventPositionQueue` (CUC-06) | nodo-tracking (lo publica) | central (MDB) |
| [tracking-node.openapi.yaml](tracking-node.openapi.yaml) | Cómo el celular manda posiciones GPS al nodo | nodo-tracking | app móvil |
| [mobile-api.openapi.yaml](mobile-api.openapi.yaml) | Viajes asignados y eventos del chofer sin conexión (CUC-01) | central | app móvil |
| [weighing-node.openapi.yaml](weighing-node.openapi.yaml) | Consulta de pesajes de un vehículo en una fecha (CUC-02) | nodo-balanzas | central |

## Convenciones

- Nombres de campos en inglés; descripciones en español.
- Fecha y hora en RFC 3339 con zona (`2026-10-01T14:30:05Z`); fechas solas en `YYYY-MM-DD`.
- Coordenadas en grados decimales, WGS 84 (EPSG:4326).
- Los `id` de eventos son UUID generados en el origen. Reenviar es seguro (AD-03).
- Errores como `{"error": "explicación"}`.
- Las trazas viajan en el header estándar `traceparent` (OpenTelemetry, AC023).

## Cómo se cambian

- **Cambio compatible** (agregar un campo opcional): sube la versión menor en `info.version`, por ejemplo de 1.0.0 a 1.1.0.
- **Cambio incompatible** (sacar o renombrar un campo, o volverlo obligatorio): nueva versión mayor, con ruta `/api/v2` conviviendo con la anterior hasta que todos migren.
- Todo cambio entra por pull request y lo aprueban quien implementa y quien consume.

## Cómo validarlos

```bash
npx @redocly/cli lint contracts/*.openapi.yaml
```

Hay tres avisos que son esperables:
- `info-license`: no hay licencia.
- `no-server-example.com`: los servidores apuntan a `localhost` porque son de desarrollo.
- `operation-4xx-response`: el `/health` del nodo de tracking no tiene respuestas de error.
