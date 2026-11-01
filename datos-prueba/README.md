# Datos de prueba (RF-15)

`docker compose up` carga los catálogos y, salvo que `SEED_TEST_DATA` sea `false`, el juego de prueba. En PowerShell: `$env:SEED_TEST_DATA="false"; docker compose up`. El valor por defecto en `docker-compose.yml` es `true`. Los rubros, los tipos de carga y las localidades se cargan igual, porque no tienen ABM.

El juego es determinista (`Random(42)`, fechas en `America/Montevideo`) y no se repite: si ya existe la empresa RUT `210000000001`, el seed no hace nada. `exportar-datos.ps1` vuelca los datos del contenedor `postgres` a `datos-prueba.sql`. `generar-pesajes.py` regenera los dos `weighings.json` (el del nodo y la copia de esta carpeta).

## Qué hay

14 empresas, unas 60 matrículas, unos 40 choferes, 400 guías de los últimos seis meses, 90 casos de fiscalización además de los 6 de `seed-inspection-dev.sql`, descargos en los casos en descargo, y posiciones solo para 3 guías `IN_PROGRESS` de hoy. Los pesajes (entre 150 y 250, con `daysAgo`) viven en el nodo de balanzas, no en Postgres.

## Rubros y k=5

La empresa no tiene rubro: se cuenta por las guías. 6+5+4+2 no entra en 14 empresas con un solo rubro, así que tres agropecuarias también declaran otro:

| Rubro | Empresas distintas | k=5 |
|---|---|---|
| Agropecuario | 6 | se muestra |
| Forestal | 5 | se muestra, en el umbral |
| Industrial | 4 (3 industriales + Litoral) | se suprime |
| Comercial | 2 (Este y Norte) | se suprime |

Minería y Combustibles quedan sin empresas. Dentro de Agropecuario, Granos lo usan las 6 y Ganado en pie solo Centro y Oeste (2): el filtro combinado tiene que suprimir ese tipo.

## Rutas y fiscalización

En una base creada cuando `WaybillStatus` tenía solo dos valores, el check `waybill_status_check` no incluye `IN_PROGRESS` ni `FINISHED`, y Hibernate no lo actualiza. El seed lo reemplaza por los cuatro valores del enum. Sin eso el central no despliega.

`routeNotice` no frena el reintento. `RouteRetryBean` vuelve a geocodificar si falta una coordenada y vuelve a pedir GraphHopper si hay vehículo, coordenadas y `plannedRoute` nulo. Por eso cada guía lleva las coordenadas de la localidad, y las que tienen vehículo llevan un segmento recto entre las dos. Las posiciones de las tres guías de hoy están sobre ese segmento. No se publica nada al broker: guardar una posición no dispara el motor.

El exceso usa la clave del motor, `EXCESS_WEIGHT|{id del pesaje}` (`DetectionKey.perFact`), no la clave por vehículo y día. Esos 24 pesajes son de los días 15, 45 y 90, en matrículas sin viaje `ASSIGNED` o `IN_PROGRESS` hoy. Los ocho viajes de hoy tienen PNC e ITV vigentes y un pesaje de 30000 kg, debajo de tara 14000 + capacidad 26000. `STP 4521` y `STP 9999` conservan el exceso de hoy del demo y no tienen viaje activo hoy, así que el poller no abre un caso por ellos.
