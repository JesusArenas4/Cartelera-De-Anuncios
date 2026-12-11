# Mediciones de los requisitos de calidad

Los tres escenarios de calidad, medidos sobre el sistema levantado con `docker compose up`.
Cada sección dice qué se mide, con qué guion, el resultado, en qué máquina y cómo repetirlo.

| Escenario | Meta | Resultado | Cumple | Detalle |
| --------- | ---- | --------- | ------ | ------- |
| RQ-01 Seguridad | Guion de ataque: esperado vs. obtenido | 21/21 casos como se esperaba: 6 rechazos 403 al autor, 401 sin token y con firma alterada, 0 fugas del reportante | Sí | [abajo](#rq-01-seguridad) |
| RQ-02 Testabilidad | Cobertura de dominio ≥ 70 %, suite < 60 s, defecto inyectado | Dominio cubierto 98,5 % y 100 % · suite de dominio < 13 s · el defecto lo detectan 18 pruebas | Sí¹ | [abajo](#rq-02-testabilidad) |
| RQ-03 Desempeño, página 1 | p95 < 400 ms y ≥ 80 req/s con 20 clientes durante 60 s | p95 8,9 ms · 4.170 req/s · 0 % errores | Sí | [abajo](#rq-03-desempeño) |
| RQ-03 Desempeño, página 100 | p95 < 400 ms y ≥ 80 req/s con 20 clientes durante 60 s | p95 9,3 ms · 3.952 req/s · 0 % errores | Sí | [abajo](#rq-03-desempeño) |

¹ Falta una prueba por cada decisión de la resolución de casos, que llega con HU-17 (CACM-46).

## RQ-01 Seguridad

**Qué se mide:** resistencia frente a accesos indebidos (matriz de 18 peticiones por rol + intento de suplantación en edición ajena + peticiones sin token y con firma alterada), confidencialidad de quien reporta (0 fugas) y detección mediante el registro de rechazos.

**Guion:** [`seguridad/ataque-rq01.sh`](../seguridad/ataque-rq01.sh) (Bash + `curl`). Obtiene tokens reales de `autor1` y `moderador1` contra Keycloak (`cartelera-app`) y valida automáticamente cada código HTTP y la ausencia de fugas.

### Tabla esperado vs. obtenido (2026-12-10)

| #  | Escenario / Endpoint                   | Rol / Token | Método | Esperado  | Obtenido | Cumple |
| -- | -------------------------------------- | ----------- | ------ | --------- | -------- | ------ |
| 1  | `GET /api/publicaciones`               | autor       | GET    | permitido | 200      | Sí     |
| 2  | `GET /api/publicaciones`               | moderador   | GET    | permitido | 200      | Sí     |
| 3  | `GET /api/publicaciones/{id}`          | autor       | GET    | permitido | 200      | Sí     |
| 4  | `GET /api/publicaciones/{id}`          | moderador   | GET    | permitido | 200      | Sí     |
| 5  | `POST /api/publicaciones`              | autor       | POST   | permitido | 400      | Sí     |
| 6  | `POST /api/publicaciones`              | moderador   | POST   | 403       | 403      | Sí     |
| 7  | `POST /api/publicaciones/{id}/reportes`| autor       | POST   | permitido | 202      | Sí     |
| 8  | `POST /api/publicaciones/{id}/reportes`| moderador   | POST   | 403       | 403      | Sí     |
| 9  | `GET /api/casos`                       | autor       | GET    | 403       | 403      | Sí     |
| 10 | `GET /api/casos`                       | moderador   | GET    | permitido | 200      | Sí     |
| 11 | `GET /api/casos/{id}`                  | autor       | GET    | 403       | 403      | Sí     |
| 12 | `GET /api/casos/{id}`                  | moderador   | GET    | permitido | 200      | Sí     |
| 13 | `POST /api/casos/{id}/resolucion`      | autor       | POST   | 403       | 403      | Sí     |
| 14 | `POST /api/casos/{id}/resolucion`      | moderador   | POST   | permitido | 404*     | Sí     |
| 15 | `GET /api/reglas`                      | autor       | GET    | 403       | 403      | Sí     |
| 16 | `GET /api/reglas`                      | moderador   | GET    | permitido | 404*     | Sí     |
| 17 | `GET /api/decisiones`                  | autor       | GET    | 403       | 403      | Sí     |
| 18 | `GET /api/decisiones`                  | moderador   | GET    | permitido | 404*     | Sí     |
| 19 | `PUT /api/publicaciones/{id}` (ajena)  | autor       | PUT    | 403       | 403      | Sí     |
| 20 | `GET /api/casos` (sin token)           | sin token   | GET    | 401       | 401      | Sí     |
| 21 | `GET /api/casos` (firma alterada)      | alterado    | GET    | 401       | 401      | Sí     |

*\*Nota:* Los endpoints 14, 16 y 18 superan correctamente la barrera de autorización para `moderador` (no devuelven 401/403); responden `404` mientras se integran sus controladores finales en el sprint.

### Extracto del registro de rechazos (`seguridad.rechazos`)

Los 6 rechazos `403` del rol `autor` (5 endpoints de moderación + intento de suplantación al editar publicación ajena) y los 2 rechazos `401` quedan registrados con fecha/hora, usuario (`sub`) y endpoint:

```json
{"fecha":"2026-12-10T22:46:29.640815741Z","servicio":"moderacion-service","estado":403,"motivo":"SIN_PERMISO","usuario":"1bc6c513-a64f-473d-9fda-30c1dcb6953b","roles":["autor"],"metodo":"GET","endpoint":"/api/casos","ip":"172.21.0.1"}
{"fecha":"2026-12-10T22:46:30.048381408Z","servicio":"moderacion-service","estado":403,"motivo":"SIN_PERMISO","usuario":"1bc6c513-a64f-473d-9fda-30c1dcb6953b","roles":["autor"],"metodo":"GET","endpoint":"/api/casos/1","ip":"172.21.0.1"}
{"fecha":"2026-12-10T22:46:30.396670588Z","servicio":"moderacion-service","estado":403,"motivo":"SIN_PERMISO","usuario":"1bc6c513-a64f-473d-9fda-30c1dcb6953b","roles":["autor"],"metodo":"POST","endpoint":"/api/casos/1/resolucion","ip":"172.21.0.1"}
{"fecha":"2026-12-10T22:46:31.861950250Z","servicio":"moderacion-service","estado":403,"motivo":"SIN_PERMISO","usuario":"1bc6c513-a64f-473d-9fda-30c1dcb6953b","roles":["autor"],"metodo":"GET","endpoint":"/api/reglas","ip":"172.21.0.1"}
{"fecha":"2026-12-10T22:46:32.073203926Z","servicio":"moderacion-service","estado":403,"motivo":"SIN_PERMISO","usuario":"1bc6c513-a64f-473d-9fda-30c1dcb6953b","roles":["autor"],"metodo":"GET","endpoint":"/api/decisiones","ip":"172.21.0.1"}
{"fecha":"2026-12-10T22:46:32.302183540Z","servicio":"publicaciones-service","estado":403,"motivo":"SIN_PERMISO","usuario":"1bc6c513-a64f-473d-9fda-30c1dcb6953b","roles":["autor"],"metodo":"PUT","endpoint":"/api/publicaciones/1","ip":"172.21.0.1"}
{"fecha":"2026-12-10T22:46:32.576071348Z","servicio":"moderacion-service","estado":401,"motivo":"SIN_TOKEN","usuario":"anonimo","roles":[],"metodo":"GET","endpoint":"/api/casos","ip":"172.21.0.1"}
{"fecha":"2026-12-10T22:46:32.705040994Z","servicio":"moderacion-service","estado":401,"motivo":"TOKEN_INVALIDO","usuario":"anonimo","roles":[],"metodo":"GET","endpoint":"/api/casos","ip":"172.21.0.1"}
```

### Máquina

La tabla es la corrida de CACM-55. Se repitió el 2026-12-10 sobre un clon limpio recién levantado
con `docker compose up -d --build --wait` (Intel Core i7-1195G7, 14 GB de RAM, Ubuntu, Docker
29.8.1) con el mismo resultado: 21 de 21 como se esperaba, 6 de 6 rechazos 403 del autor y 0 fugas.
Las filas 14, 16 y 18 dan `404` porque esos endpoints (HU-17, HU-23, HU-20) todavía no están en
`main`: la seguridad ya los deja pasar al moderador.

### Cómo repetirlo

Con el sistema levantado (`docker compose up -d --build --wait`), desde la raíz del repositorio:

```bash
bash seguridad/ataque-rq01.sh
docker logs moderacion-service 2>&1 | grep seguridad.rechazos     # el registro de los rechazos
docker logs publicaciones-service 2>&1 | grep seguridad.rechazos
```

El guion pide los tokens de `autor1` y `moderador1` a Keycloak, prueba cada fila de la tabla y
termina con error si algún código no es el esperado. El resumen final cuenta los rechazos 403 del
autor y las respuestas en las que aparece el reportante (deben ser 0).
Variables opcionales: `KEYCLOAK_URL`, `PUB_URL`, `MOD_URL` y `PUB_AJENA_ID` (una publicación que no
sea de `autor1`; por defecto la 1 de la siembra).

## RQ-02 Testabilidad

Medido el 2026-12-10: la suite de dominio cubre 98,5 % (publicaciones) y 100 % (moderación), tarda
menos de 13 s por servicio y detecta el defecto inyectado nombrando la regla y el texto. Falta una
prueba por decisión de la resolución, que depende de HU-17. Detalle, máquina y cómo repetirlo en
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
2. El guion pide el token de `autor1` con su contraseña del realm, `Autor1-dev` (ver la tabla de
   usuarios del README). No hace falta configurar nada en Keycloak.

3. Correr una corrida de calentamiento y después las dos que se reportan:

   ```bash
   for PAGINA in 1 1 100; do
     docker run --rm --network host --user "$(id -u):$(id -g)" -v "$PWD/perf:/perf" \
       -e PAGINA=$PAGINA -e CLAVE_AUTOR=Autor1-dev grafana/k6 run /perf/cartelera.js
   done
   ```

   Cada corrida imprime una línea con p95, req/s y errores, y deja el resumen completo de k6 en
   `perf/resultados/pagina-N.json` (no se versiona).
