# Keycloak con el realm "carga" dentro de la imagen, para desplegar en Elastic.
# En local sigue usandose el Keycloak del docker-compose con el JSON montado como volumen.
FROM quay.io/keycloak/keycloak:26.3.5
COPY carga-realm.json /opt/keycloak/data/import/carga-realm.json
# Las variables KC_* (KC_HTTP_ENABLED, KC_HOSTNAME, KC_PROXY_HEADERS, etc.) se definen en el nodo
CMD ["start-dev", "--import-realm"]
