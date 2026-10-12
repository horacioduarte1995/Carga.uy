# Broker de mensajería standalone (T12, decidido el 4/10). La misma versión de Artemis que el
# cliente que traen WildFly 41 y el nodo tracking.
FROM apache/artemis:2.54.0-alpine

# Los datos van en un directorio aparte de la instancia (configuración y usuario), y es el único
# que se monta como volumen: ahí quedan los mensajes en espera (R10). Tiene que existir en la imagen
# con dueño artemis, porque un volumen nuevo copia ese dueño y así el broker puede escribir.
USER root
RUN mkdir -p /var/lib/artemis-data /var/lib/artemis-broker \
    && chown artemis:artemis /var/lib/artemis-data /var/lib/artemis-broker
USER artemis

# La imagen crea la instancia en su directorio de trabajo, que declara como volumen. Compose
# conserva ese volumen al recrear el contenedor, y entonces un cambio de clave en el .env o de
# opciones acá no se aplicaría (medido el 4/10). En otro directorio, cada contenedor nuevo crea la
# instancia de nuevo.
WORKDIR /var/lib/artemis-broker

# Opciones de "artemis create" (ver "artemis help create"):
# --queues crea la cola al crear la instancia; anycast es el tipo por defecto, el de una cola JMS.
# --no-autocreate: un nombre mal escrito falla en vez de crear una cola que nadie consume.
# --http-host y --relax-jolokia son los valores por defecto de la imagen, para la consola web.
# --java-memory pone el heap máximo en 256M, porque el broker va a correr en nubes con poca
# memoria. En reposo no cambia nada (226 contra 216 MiB); con 60.000 mensajes en espera baja de
# 582 a 401 MiB (medido el 12/10). Con menos heap pagina a disco antes (usa la mitad del heap),
# sin perder nada.
# --java-memory solo cambia -Xmx: sin -Xms64M la JVM no arranca, porque el inicial sigue en 512M.
ENV EXTRA_ARGS="--http-host 0.0.0.0 --relax-jolokia --queues eventPositionQueue --no-autocreate --data /var/lib/artemis-data --java-memory 256M --java-options=-Xms64M"
