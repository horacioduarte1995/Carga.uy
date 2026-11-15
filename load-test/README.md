# Prueba de carga del nodo de tracking (T10, R8)

Comprueba lo que pide R8: que un pico de 90 posiciones por segundo sobre un promedio de 30 (el
volumen del SAD, AC002) se procese sin perder eventos, y cuánto aguanta la cola un pico
sostenido.

## Cómo es

- **JMeter 5.6.3 con el grupo Open Model.** Fija cuántos lotes llegan por segundo, no cuántos
  usuarios hay. Así llegan los celulares de verdad: siguen llegando aunque el sistema esté lento,
  y la cola se forma.
- **Cada llegada manda un lote a `POST /positions`** con ids nuevos, la hora de ahora, puntos
  dentro de Uruguay y una matrícula de `LT-0001` a `LT-0200`. Las matrículas son propias de la
  prueba: así las posiciones se cuentan y se borran sin tocar datos reales.
- **Lo que tiene que pasar:** el nodo responde 202 y acepta todas las posiciones del lote.
- **No reintenta los 503.** Por contrato, ese lote queda en el celular, que lo reintenta (R1.4).
  Lo que se comprueba es que toda posición aceptada con 202 llegue a la base.

## Antes de correrla

- **Java 17 para JMeter.** Con Java 24, el Groovy que trae JMeter 5.6.3 (3.0.20) no compila el
  script que arma el lote ("Unsupported class file major version 68"). Con el grupo Open Model
  ese error no aparece en el log: simplemente no sale ningún pedido (medido el 21/10).
- **El stack con el perfil de observabilidad**, para ver la cola en Prometheus
  (http://localhost:9090, consulta `positions_queue_size`):

  ```
  COMPOSE_PROFILES=observability docker compose up -d --build
  ```

## Los escenarios

El plan, `tracking-node.jmx`, es uno solo. Cada escenario es un archivo en `scenarios/` que cambia
cuántos lotes llegan por segundo, durante cuánto tiempo y de cuántas posiciones. Cada archivo
explica arriba qué comprueba y cómo leer el resultado.

| Archivo | Qué comprueba |
|---|---|
| `sad.properties` | Que el pico de 90 sobre 30 no pierda posiciones (R8.1) |
| `limite.properties` | Desde cuántas posiciones por segundo empieza a crecer la cola (R8.2) |
| `caida-broker.properties` | Que lo aceptado no se pierda aunque se caiga el broker. Hay que bajarlo y subirlo a mano durante la corrida |
| `lotes120.properties` | Lotes de 120, como los de un celular que recupera la señal (R1.5) |

## Cómo se corre

Una vez por terminal, desde la raíz del repo:

```
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
JMETER=~/tools/apache-jmeter-5.6.3/bin/jmeter
```

Cada escenario son tres pasos: limpiar, correr y contar. Por ejemplo, el del SAD:

```
python3 load-test/count.py --clean
$JMETER -n -t load-test/tracking-node.jmx -q load-test/scenarios/sad.properties -Jsample_variables=ids \
  -l load-test/out/sad.jtl -j load-test/out/sad.log -e -o load-test/out/sad-report
python3 load-test/count.py load-test/out/sad.jtl
```

Para otro escenario se cambia el archivo de `-q` y el nombre de los tres archivos de salida, así
no se pisan con los de la corrida anterior.

| Pieza | Para qué |
|---|---|
| `count.py --clean` | Borra las posiciones de prueba de la corrida anterior. Borra sin preguntar: no correrlo mientras haya una corrida en curso |
| `-n` | Corre sin interfaz gráfica, que es como se corre una prueba de carga. La interfaz es para ver o editar el plan |
| `-q` | Carga el archivo del escenario |
| `-Jsample_variables=ids` | Guarda en el `.jtl` los ids de cada lote, para compararlos uno por uno con la base |
| `-l`, `-j` | Dónde quedan el registro de cada pedido y el log de JMeter |
| `-e -o` | Arma el reporte HTML: tiempos de respuesta, lotes por segundo y errores. La carpeta de `-o` no tiene que existir |
| `count.py` con el `.jtl` | Compara las aceptadas con las guardadas, y termina con error si falta alguna |

Sin `-q` corre el escenario del SAD, que es el que el plan trae por defecto.

## Cómo saber qué escenario fue

- **En el `.jtl` y en el reporte**, el pedido se llama `POST /positions (<escenario>)`.
- **En el log**, la línea `Loading additional properties from: .../scenarios/<escenario>.properties`
  dice qué archivo se cargó, y la línea `with schedule ...` muestra el perfil de carga que usó.

## Consultas del funcionario

`official-trips.jmx` pega al listado de viajes y al de pesajes, que es el candidato al p95 de 500 ms.
Cada hilo entra una vez con `POST /dev/login?perfil=funcionario` y después repite los dos GET.
El central tiene que estar en el aire, con el login de desarrollo habilitado.

```
$JMETER -n -t load-test/official-trips.jmx -q load-test/scenarios/viajes.properties \
  -l load-test/out/viajes.jtl -j load-test/out/viajes.log -e -o load-test/out/viajes-report
```

En el reporte HTML, el percentil 95 de `GET /api/official/trips` y de `GET /api/official/weighings`
tiene que quedar por debajo de 500 ms.
