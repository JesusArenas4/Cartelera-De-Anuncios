# Etapa 1: compila el cliente Angular.
FROM node:22-alpine AS construccion
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

# Etapa 2: solo los archivos estáticos servidos por nginx; Node no llega a la imagen final.
FROM nginx:stable-alpine
# La imagen oficial pasa las plantillas por envsubst al arrancar (solo variables definidas).
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=construccion /app/dist/frontend/browser /usr/share/nginx/html

# Destinos de /api/*. Los nombres de servicio los fija el compose (CACM-1).
ENV PUBLICACIONES_URL=http://publicaciones-service:8080 \
    MODERACION_URL=http://moderacion-service:8081

EXPOSE 80
