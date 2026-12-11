# Mediciones de los requisitos de calidad

| Escenario | Meta | Resultado | Cumple | Detalle |
| --------- | ---- | --------- | ------ | ------- |
| RQ-01 Seguridad | Guion de ataque: esperado vs. obtenido | Pendiente (CACM-55) | — | — |
| RQ-02 Testabilidad | Cobertura de dominio ≥ 70 %, suite < 60 s, defecto inyectado | Pendiente (CACM-56) | — | — |
| RQ-03 Desempeño, página 1 | p95 < 400 ms y ≥ 80 req/s con 20 clientes durante 60 s | p95 8,9 ms · 4.170 req/s · 0 % errores | Sí | [abajo](#rq-03-desempeño) |
| RQ-03 Desempeño, página 100 | p95 < 400 ms y ≥ 80 req/s con 20 clientes durante 60 s | p95 9,3 ms · 3.952 req/s · 0 % errores | Sí | [abajo](#rq-03-desempeño) |

## RQ-02 Testabilidad

Medido el 2026-12-10: la suite de dominio cubre 98,5 % (publicaciones) y 100 % (moderación), tarda
menos de 13 s por servicio y detecta el defecto inyectado nombrando la regla y el texto. Falta una
prueba por decisión de la resolución, que depende de HU-17. Detalle en
[`mediciones/rq-02-testabilidad.md`](mediciones/rq-02-testabilidad.md).

## RQ-03 Desempeño

**Qué se mide:** `GET /api/publicaciones` de publicaciones-service en su contenedor, con 20
clientes virtuales pidiendo sin pausa durante 60 s, sobre 5.000 publicaciones y 20.000 comentarios
sembrados (CACM-22). Dos corridas: la primera página y la página 100, a la que se llega
recorriendo el cursor 99 veces antes de empezar a medir. Cada petición lleva un token real de
`autor1` emitido por Keycloak, así que también pasa por la validación del JWT.

**Guion:** [`perf/cartelera.js`](../perf/cartelera.js) (k6). Los umbrales de la meta están en el
guion: si no se cumplen, k6 termina con error.

### Resultados (2026-12-03)

| Corrida | p95 | Mediana | p99 | Máximo | req/s sostenidas | Peticiones | Errores | Checks (200 y 20 elementos) |
| ------- | --- | ------- | --- | ------ | ---------------- | ---------- | ------- | --------------------------- |
| Página 1 | 8,9 ms | 4,1 ms | 12,3 ms | 43,1 ms | 4.170 | 250.366 | 0 % | 100 % |
| Página 100 | 9,3 ms | 4,3 ms | 12,8 ms | 34,7 ms | 3.952 | 238.049 | 0 % | 100 % |

Las dos páginas cuestan lo mismo: la paginación por cursor no usa OFFSET, así que la página 100
no recorre las 1.980 publicaciones anteriores. El plan de ejecución que lo explica está en
[`explain-cartelera.md`](explain-cartelera.md).

La primera corrida después de levantar el sistema da más alto (página 1 en frío: p95 17,3 ms,
2.792 req/s) porque la JVM todavía está compilando el código caliente. La tabla reporta las
corridas con el servicio ya en caliente; las dos en frío y en caliente cumplen la meta con
amplio margen.

### Máquina

- Intel Core i7-1195G7 (11.ª generación, 4 núcleos / 8 hilos), 14 GB de RAM, Ubuntu con kernel 7.0.
- Docker 29.8, todo levantado con `docker compose up` (los dos servicios, las dos bases
  PostgreSQL 15, RabbitMQ, Keycloak 26 y el frontend).
- k6 v2.4.0 en un contenedor en la misma máquina: el generador de carga compite por CPU con el
  sistema, así que en una máquina aparte los números serían iguales o mejores.

### Cómo repetirlo

1. Levantar todo con la siembra (el compose la activa): `docker compose up -d --build`.
   Si la base de publicaciones ya tenía datos de antes de Flyway, borrar su volumen una vez:
   `docker compose down -v`.
2. Ponerle una contraseña a `autor1`. Las del realm no están documentadas y Keycloak no guarda
   datos entre reinicios, así que se repite cada vez que se recrea el contenedor:

   ```bash
   ADMIN=$(curl -s -d grant_type=password -d client_id=admin-cli -d username=admin -d password=admin \
     http://localhost:8180/realms/master/protocol/openid-connect/token | jq -r .access_token)
   curl -X PUT -H "Authorization: Bearer $ADMIN" -H 'Content-Type: application/json' \
     -d '{"type":"password","value":"una-clave-de-prueba","temporary":false}' \
     http://localhost:8180/admin/realms/cartelera/users/1bc6c513-a64f-473d-9fda-30c1dcb6953b/reset-password
   ```

3. Correr una corrida de calentamiento y después las dos que se reportan:

   ```bash
   for PAGINA in 1 1 100; do
     docker run --rm --network host --user "$(id -u):$(id -g)" -v "$PWD/perf:/perf" \
       -e PAGINA=$PAGINA -e CLAVE_AUTOR=una-clave-de-prueba grafana/k6 run /perf/cartelera.js
   done
   ```

   Cada corrida imprime una línea con p95, req/s y errores, y deja el resumen completo de k6 en
   `perf/resultados/pagina-N.json` (no se versiona).
