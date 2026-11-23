# Carga.uy

Laboratorio de asignatura JAVA EE - 6to semestre Tecnólogo de informática.

## Levantar

En la raíz del repositorio, con Docker:

```
docker compose up
```

No hace falta Node, Maven ni un archivo `.env`. Sin `.env` el compose usa valores de desarrollo: Postgres y el broker con usuario `carga` y contraseña `carga`, el backoffice con `admin` / `admin` y `autoridad` / `autoridad`, y la clave del nodo de balanzas `carga-dev`. Un `.env` reemplaza esos valores.

La primera vez compila las imágenes. El nodo de tracking es nativo: tarda y pide unos 4 GB de RAM. GraphHopper baja el mapa de Uruguay.

| Qué | Dirección |
| --- | --- |
| Frontoffice | http://localhost:5173 |
| Backoffice | http://localhost:5173/backoffice/ |
| Central | http://localhost:8080 |
| Keycloak (en lugar de gub.uy) | http://localhost:8180 (`admin` / `admin`) |
| Mock de la PDI | http://localhost:8083 |
| Nodo de tracking | http://localhost:8081 |
| Nodo de balanzas | http://localhost:8082 |

Ese comando carga el juego de datos de prueba. Para levantarlo sin ese juego: `SEED_TEST_DATA=false`. El detalle está en `datos-prueba/README.md`.

Jaeger y Prometheus no entran en el `up`. Se prenden con `docker compose --profile observability up`.

Para programar el front con recarga al guardar, `npm run dev` en `frontoffice` (puerto 5173) y en `backoffice` (puerto 5174). En ese caso hay que parar el servicio `web` del compose, porque también usa el 5173.
