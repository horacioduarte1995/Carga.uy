#!/bin/sh
# Deja el padrón en /data y arranca el servicio. Si el archivo ya está (volumen o mount), no lo pisa.
set -eu
destino="${PDI_PERSONAS:-/data/personas.json}"
mkdir -p "$(dirname "$destino")"
if [ ! -s "$destino" ]; then
  cp /app/seed/personas.json "$destino"
fi
exec java -jar /app/app.jar
