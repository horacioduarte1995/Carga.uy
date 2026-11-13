FROM nginx:1.27-alpine
COPY dist /usr/share/nginx/html
COPY backoffice-dist /usr/share/nginx/html/backoffice
COPY default.conf /etc/nginx/conf.d/default.conf
