# Solo para `docker compose up` en local. Elastic arma el front con deploy/deploy.ps1
# y deploy/front/Dockerfile; ese camino no usa este archivo.
FROM node:22-alpine AS build
WORKDIR /src

COPY frontoffice/package.json frontoffice/package-lock.json ./frontoffice/
COPY backoffice/package.json ./backoffice/

# El backoffice importa pantallas del frontoffice: esas pantallas resuelven react
# desde frontoffice/node_modules, así que las dos apps se instalan antes de compilar.
# El lock del backoffice no está en el repositorio.
RUN cd frontoffice && npm ci \
 && cd ../backoffice && npm install

COPY frontoffice ./frontoffice
COPY backoffice ./backoffice

RUN cd frontoffice && npm run build \
 && cd ../backoffice && npm run build

FROM nginx:1.27-alpine
COPY docker/front/default.conf /etc/nginx/conf.d/default.conf
COPY --from=build /src/frontoffice/dist /usr/share/nginx/html
COPY --from=build /src/backoffice/dist /usr/share/nginx/html/backoffice
