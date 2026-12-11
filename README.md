# Groseritas Cero · Cartelera de Anuncios con Moderación

Sistema distribuido de cartelera comunitaria con flujo de moderación asistida por reglas, desarrollado para la asignatura **Desarrollo de Software III (Séptimo Semestre)**.

| Atributo | Detalle |
| :--- | :--- |
| **Proyecto** | Cartelera de anuncios con moderación (`Cartelera-De-Anuncios`) |
| **Equipo** | Juan José Guzmán Camacho · Natalia Martínez Castañeda · Juan Pablo Rodríguez Gutiérrez · Juan José Wallens Serna · Jesús Edíber Arenas Guzmán |
| **Atributo de calidad asignado** | Seguridad (`RQ-01`) |
| **Arquitectura** | Microservicios en Spring Boot, cliente web en Angular, mensajería asíncrona y autenticación delegada |

---

## Descripción General

La plataforma permite a una comunidad publicar anuncios con imágenes y comentar publicaciones en un solo nivel, integrando una cola de moderación para revisar contenido sospechoso o reportado. El diseño del sistema garantiza dos principios fundamentales:

* **Frontera estricta entre roles:** La separación de permisos entre quien publica (`autor`) y quien modera (`moderador`) se valida directamente en los servicios backend frente a peticiones HTTP manuales, protegiendo la confidencialidad de quien realiza un reporte.
* **Moderación con decisión humana:** El motor de reglas marca automáticamente textos sospechosos y los reportes alimentan la cola de revisión, pero el ocultamiento automático está descartado; la decisión final siempre la toma un moderador humano para evitar falsos positivos por falta de contexto.

---

## Arquitectura del Sistema

El sistema se divide en dos microservicios independientes con bases de datos aisladas (ningún servicio consulta las tablas del otro), un cliente web desacoplado y servicios de infraestructura orquestados mediante contenedores.

```text
[ Cliente Angular (Standalone + Signals) ]
                   │  servido por nginx en :4200, que reenvía /api/* a los servicios
                   ▼ (REST / JWT)
       [ publicaciones-service :8080 ] ───────► [ PostgreSQL (publicaciones_db :5434) ]
          │                       │
 (HTTP Síncrono)           (Eventos Asíncronos)
  GET /restricciones       PublicacionCreada · PublicacionReportada
          │                       │
          ▼                       ▼
 [ moderacion-service :8081 ] ◄── [ RabbitMQ :5672 ]
          │
          ▼
 [ PostgreSQL (moderacion_db :5433) ]

Servicios transversales: Keycloak :8180 (Identidad y JWT) · MinIO :9000 (Almacenamiento S3 de imágenes)
```

### Componentes y Stack Tecnológico

| Componente | Tecnología | Responsabilidad |
| :--- | :--- | :--- |
| **Cliente Web** | Angular (Componentes *standalone* y *Signals*) | Interfaz sin `NgModule` ni `NgRx` con dos vistas separadas por rol: cartelera pública con formulario de anuncio/reporte y escritorio del moderador. |
| **`publicaciones-service`** | Java · Spring Boot (`8080`) | Gestión de publicaciones, comentarios de un solo nivel, referencias a imágenes y consulta síncrona de restricciones de autor. |
| **`moderacion-service`** | Java · Spring Boot (`8081`) | Motor puro de marcado por reglas (POJO sin dependencias de Spring), gestión de reportes, cola de revisión, decisiones y registro de auditoría. |
| **Persistencia** | PostgreSQL 15 (`5434` y `5433`) | Dos instancias independientes (`publicaciones_db` y `moderacion_db`) para garantizar el aislamiento de datos por dominio. |
| **Mensajería** | RabbitMQ 3 (`5672` / `15672`) | Corredor de mensajes que transporta los eventos `PublicacionCreada` (marcado automático) y `PublicacionReportada` de forma asíncrona entre servicios. |
| **Identidad** | Keycloak (Realm JSON) | Emisión de tokens JWT y gestión de los roles `autor` y `moderador`, reconstruible automáticamente desde archivo JSON. |
| **Almacenamiento** | MinIO, compatible con S3 (`9000` / `9001`) | Almacenamiento externo de hasta 3 imágenes por publicación; la base de datos conserva únicamente la clave del objeto. |
| **CI/CD** | GitHub Actions | Compilación y ejecución automática del conjunto de pruebas en cada envío al repositorio. |

---

## Requisitos Funcionales y de Calidad

### Requisitos Funcionales Principales

* **RF-01 · Publicar un anuncio:** Creación de anuncios con título, cuerpo, categoría y hasta tres imágenes almacenadas en S3 (persistiendo solo sus claves en base de datos).
* **RF-02 · Comprobar restricción del autor:** Antes de aceptar una publicación, `publicaciones-service` consulta vía HTTP a `moderacion-service` si el autor posee una sanción vigente, rechazando la operación con motivo y fecha de fin en caso afirmativo.
* **RF-03 · Comentar una publicación:** Comentarios asociados a una publicación con autor y fecha en un único nivel (sin respuestas anidadas).
* **RF-04 · Consultar cartelera paginada:** Listado ordenado descendentemente por fecha (20 elementos por página) con filtros combinables por categoría y autor.
* **RF-05 · Reportar una publicación:** Permite reportar anuncios ajenos emitiendo el evento `PublicacionReportada`; el caso ingresa a la cola de moderación en menos de 5 segundos y permanece inaccesible para el autor que reportó.

### Escenarios de Calidad Medibles

* **RQ-01 · Seguridad (Atributo asignado):** Todas las peticiones se validan en el backend mediante tokens JWT emitidos por Keycloak. Se verifica resistencia frente a tokens con rol incorrecto (esperando HTTP `403`), intentos de suplantación, firmas alteradas, no divulgación de la identidad del reportante y registro auditado de los rechazos.
* **RQ-02 · Testabilidad:** La lógica de marcado y resolución de casos reside en la capa de dominio libre de dependencias de infraestructura, alcanzando una cobertura de instrucciones $\ge 70\%$, ejecución completa en $< 60\text{ s}$ y pruebas que detectan inversiones en las reglas de negocio.

---

## Ejecución desde Cero (Entorno Local)

### Requisitos Previos

* **Git** y **Docker** con **Docker Compose v2** (`docker compose version` debe responder). No hace falta instalar Java, Maven ni Node: todo se compila dentro de los contenedores.
* Unos **4 GB de RAM** libres para Docker (compilar las imágenes es lo que más pide; ya en marcha, todo el sistema usa menos de 2 GB) y conexión a internet la primera vez.
* Estos puertos libres en el equipo: `4200`, `8080`, `8081`, `8180`, `5433`, `5434`, `5672`, `15672`, `9000` y `9001`.

### Levantamiento con un Solo Comando

```bash
git clone https://github.com/JesusArenas4/Cartelera-De-Anuncios.git
cd Cartelera-De-Anuncios
docker compose up -d --build --wait
```

`--wait` devuelve el control cuando todos los contenedores están sanos (cada uno tiene su *healthcheck* y arranca solo cuando sus dependencias lo están). La primera vez tarda varios minutos en descargar las imágenes, compilar los servicios y cargar los datos de prueba (unos 6 en nuestro equipo, más con una conexión lenta); las siguientes, alrededor de un minuto. Después abre **http://localhost:4200**.

No hace falta ningún paso manual: el *realm* de Keycloak se importa del JSON, el *bucket* de MinIO lo crea `minio-init` y las bases arrancan vacías con su esquema. `docker compose ps` muestra todo en `healthy`, salvo `minio-init`, que termina (`Exited (0)`) después de crear el *bucket*.

**Configuración opcional.** Sin archivo `.env` se usan los valores de desarrollo. Para cambiar contraseñas, el puerto del cliente o arrancar sin los datos de prueba, copia [`.env.example`](.env.example) a `.env` y edítalo; cada variable está explicada ahí.

### Servicios y URLs

| Servicio / Contenedor | URL o puerto en el equipo | Credenciales / Notas |
| :--- | :--- | :--- |
| Cliente Angular (`frontend`) | http://localhost:4200 | Inicia sesión con los usuarios de abajo |
| `publicaciones-service` | http://localhost:8080 | API REST de cartelera, publicaciones, comentarios e imágenes |
| `moderacion-service` | http://localhost:8081 | API REST de moderación, reglas y restricciones |
| `keycloak` | http://localhost:8180 | Consola `admin` / `admin`. Realm `cartelera`, cliente `cartelera-app` |
| `rabbitmq-broker` | http://localhost:15672 (AMQP en `5672`) | `guest` / `guest` |
| `minio-storage` | http://localhost:9001 (API S3 en `9000`) | `minioadmin` / `minioadmin`, *bucket* `publicaciones-imagenes` |
| `publicaciones-db` | `localhost:5434` | BD `publicaciones_db` (`postgres` / `postgres`) |
| `moderacion-db` | `localhost:5433` | BD `moderacion_db` (`postgres` / `postgres`) |

Todas las credenciales son solo de desarrollo.

### Usuarios de Prueba por Rol

Abre http://localhost:4200: la aplicación te manda al login de Keycloak y, al volver, te lleva a la vista de tu rol.

| Usuario | Contraseña | Rol | Llega a |
| :--- | :--- | :--- | :--- |
| `autor1` | `Autor1-dev` | `autor` | Cartelera, con los formularios para publicar, comentar y reportar |
| `moderador1` | `Moderador1-dev` | `moderador` | Escritorio de moderación: cola de casos, detalle con evidencia y reglas de marcado (también ve la cartelera, sin publicar ni comentar) |

El cliente usa Authorization Code con PKCE (`cartelera-app`, público). Keycloak no guarda datos entre reinicios: el realm se vuelve a importar en cada `docker compose up`.

### Probar la API desde la Terminal

Los servicios exigen un JWT en cada petición. Para pedir uno (con `jq` instalado):

```bash
TOKEN=$(curl -s -d grant_type=password -d client_id=cartelera-app -d username=autor1 -d password=Autor1-dev \
  http://localhost:8180/realms/cartelera/protocol/openid-connect/token | jq -r .access_token)

curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/api/publicaciones"   # 200: la cartelera
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8081/api/casos"           # 403: un autor no ve la cola
```

Con el token de `moderador1` (`-d username=moderador1 -d password=Moderador1-dev`) también se pueden usar los endpoints de diagnóstico de la comunicación entre servicios:

```bash
# HTTP síncrono: publicaciones-service -> moderacion-service
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/test-comunicacion/autor/autor-bloqueado

# Asíncrono: publicaciones-service -> RabbitMQ -> moderacion-service
curl -X POST -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"publicacionId": 25, "textoPublicacion": "Prueba Docker", "autorPublicacionId": "user-1", "reportanteId": "user-2", "motivo": "Spam"}' \
  http://localhost:8080/api/test-comunicacion/reportar
docker logs --tail 10 moderacion-service
```

### Apagar y Empezar de Cero

```bash
docker compose down        # apaga y conserva los datos (bases y MinIO)
docker compose down -v     # apaga y borra los datos: el próximo up arranca desde cero
```

### Problemas Comunes

| Síntoma | Causa y solución |
| :--- | :--- |
| `port is already allocated` | Otro programa usa ese puerto. Ciérralo, o cambia `FRONTEND_PORT` en `.env` si es el `4200`. |
| `publicaciones-service` no queda sano y su log dice `Validate failed: Migrations have failed validation` | El volumen de la base trae migraciones de otra rama. Bórralo una vez con `docker compose down -v`. |
| El login vuelve con «Invalid parameter: redirect_uri» | El cliente no está en `http://localhost:4200`. Usa ese puerto o agrega la URL a `redirectUris` de `cartelera-app` en `keycloak/import/cartelera-realm.json`. |
| `docker compose up --wait` termina con error | `docker compose ps -a` muestra cuál no quedó sano y `docker compose logs <servicio>` por qué. |

---

## Pruebas

### Backend (cada microservicio)

Con el perfil `test` las pruebas usan H2 en memoria: no necesitan Docker ni las bases del compose, igual que en el CI.

```bash
cd moderacion-service            # o publicaciones-service
SPRING_PROFILES_ACTIVE=test ./mvnw -B verify      # Windows (cmd): set "SPRING_PROFILES_ACTIVE=test" && mvnw.cmd -B verify
```

`verify` corre tres suites en orden: la de **dominio** (JUnit puro, sin Spring), la del resto del servicio (casos de uso, controladores y la matriz de autorización `401`/`403` por rol) y la de **integración** (`*IntegracionTest`, Spring con H2). **Falla si la suite de dominio sola cubre menos del 70 %** de las instrucciones de `dominio`. Los informes de JaCoCo quedan en `target/site/jacoco-dominio/` (solo la suite de dominio) y `target/site/jacoco/` (todas). Requiere JDK 17.

Para correr solo la suite de dominio, sin base de datos, red ni contenedores:

```bash
./mvnw clean verify -Pdominio     # PowerShell: .\mvnw.cmd clean verify "-Pdominio"
```

### Frontend

```bash
cd frontend
npm ci
npm test -- --watch=false        # pruebas (Vitest)
npm run build                    # compilación de producción
```

Requiere Node 22 (el mismo del CI).

---

## Mediciones de Calidad

Los tres escenarios, con su resultado, la máquina y el procedimiento para repetirlos, están en **[`docs/mediciones.md`](docs/mediciones.md)**.

| Escenario | Guion | Detalle |
| :--- | :--- | :--- |
| RQ-01 Seguridad | [`seguridad/ataque-rq01.sh`](seguridad/ataque-rq01.sh) (Bash + `curl`, con el sistema levantado) | 21 peticiones de ataque con su resultado esperado y obtenido, y el registro de rechazos |
| RQ-02 Testabilidad | `./mvnw clean verify -Pdominio` en cada servicio | [`docs/mediciones/rq-02-testabilidad.md`](docs/mediciones/rq-02-testabilidad.md): cobertura, tiempo y defecto inyectado |
| RQ-03 Desempeño | [`perf/cartelera.js`](perf/cartelera.js) (k6) | 20 clientes durante 60 s sobre las **5.000 publicaciones** y **20.000 comentarios** que el compose siembra la primera vez (perfil `siembra`) |

---

## Integración Continua

[![CI](https://github.com/JesusArenas4/Cartelera-De-Anuncios/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/JesusArenas4/Cartelera-De-Anuncios/actions/workflows/ci.yml?query=branch%3Amain)

Cada *push* y *Pull Request* ejecuta [`.github/workflows/ci.yml`](.github/workflows/ci.yml): compila y prueba los dos servicios (con el umbral de cobertura de `dominio`) y el cliente Angular. El resultado aparece en cada PR, y un PR con el CI en rojo no se integra.

Ejecución en verde de referencia: _pendiente_ <!-- CACM-61: enlazar la última ejecución verde de main al cerrar los entregables -->

---

## Entregables del Proyecto

| # | Entregable | Dónde está |
| :--- | :--- | :--- |
| 1 | Repositorio con el cliente Angular, los dos microservicios y este README | [`frontend/`](frontend), [`publicaciones-service/`](publicaciones-service), [`moderacion-service/`](moderacion-service) |
| 2 | Despliegue completo con un solo comando | [`compose.yaml`](compose.yaml) y [`.env.example`](.env.example); comprobado con la [prueba de humo](docs/prueba-humo.md) |
| 3 | Configuración de Keycloak: realm con cliente, roles y usuarios de prueba | [`keycloak/import/cartelera-realm.json`](keycloak/import/cartelera-realm.json) |
| 4 | Suite de pruebas e informe de cobertura | `src/test` de cada servicio y del cliente; JaCoCo en cada ejecución del CI |
| 5 | Pipeline de CI con ejecuciones en verde | [`.github/workflows/ci.yml`](.github/workflows/ci.yml) |
| 6 | Bitácora de decisiones arquitectónicas | [`docs/bitacora.md`](docs/bitacora.md) |
| 7 | Mediciones de los escenarios de calidad | [`docs/mediciones.md`](docs/mediciones.md) |
