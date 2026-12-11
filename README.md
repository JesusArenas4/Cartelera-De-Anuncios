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
                   │
                   ▼ (REST / JWT)
       [ publicaciones-service :8080 ] ───────► [ PostgreSQL (publicaciones_db :5434) ]
          │                       │
 (HTTP Síncrono)           (Evento Asíncrono)
  GET /restricciones       PublicacionReportada
          │                       │
          ▼                       ▼
 [ moderacion-service :8081 ] ◄── [ RabbitMQ :5672 ]
          │
          ▼
 [ PostgreSQL (moderacion_db :5433) ]

Servicios transversales: Keycloak (Identidad y JWT) · Almacenamiento de Objetos S3 (Imágenes)
```

### Componentes y Stack Tecnológico

| Componente | Tecnología | Responsabilidad |
| :--- | :--- | :--- |
| **Cliente Web** | Angular (Componentes *standalone* y *Signals*) | Interfaz sin `NgModule` ni `NgRx` con dos vistas separadas por rol: cartelera pública con formulario de anuncio/reporte y escritorio del moderador. |
| **`publicaciones-service`** | Java · Spring Boot (`8080`) | Gestión de publicaciones, comentarios de un solo nivel, referencias a imágenes y consulta síncrona de restricciones de autor. |
| **`moderacion-service`** | Java · Spring Boot (`8081`) | Motor puro de marcado por reglas (POJO sin dependencias de Spring), gestión de reportes, cola de revisión, decisiones y registro de auditoría. |
| **Persistencia** | PostgreSQL 15 (`5434` y `5433`) | Dos instancias independientes (`publicaciones_db` y `moderacion_db`) para garantizar el aislamiento de datos por dominio. |
| **Mensajería** | RabbitMQ 3 (`5672` / `15672`) | Corredor de mensajes que transporta el evento `PublicacionReportada` de forma asíncrona entre servicios. |
| **Identidad** | Keycloak (Realm JSON) | Emisión de tokens JWT y gestión de los roles `autor` y `moderador`, reconstruible automáticamente desde archivo JSON. |
| **Almacenamiento** | Compatible con S3 | Almacenamiento externo de hasta 3 imágenes por publicación; la base de datos conserva únicamente la clave del objeto. |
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

* **Docker** y **Docker Compose** instalados y en ejecución.
* *(Opcional para desarrollo local)* **JDK 17+** y **Maven Wrapper** (`./mvnw` o `mvnw.cmd`).

### Levantamiento con un Solo Comando

1. Clona el repositorio y ubícate en la carpeta raíz del proyecto:
   ```bash
   git clone <URL_DEL_REPOSITORIO>
   cd Cartelera-De-Anuncios
   ```
2. Construye las imágenes y levanta toda la infraestructura:
   ```bash
   docker compose up -d --build
   ```
3. Verifica que todos los contenedores estén activos y saludables:
   ```bash
   docker compose ps
   ```

### Puertos y Servicios Expuestos

| Servicio / Contenedor | Puerto Host | Puerto Contenedor | Credenciales / Notas |
| :--- | :--- | :--- | :--- |
| `publicaciones-service` | `8080` | `8080` | API REST de cartelera y publicaciones |
| `moderacion-service` | `8081` | `8081` | API REST de moderación y restricciones |
| `publicaciones-db` | `5434` | `5432` | BD `publicaciones_db` (`postgres` / `postgres`) |
| `moderacion-db` | `5433` | `5432` | BD `moderacion_db` (`postgres` / `postgres`) |
| `rabbitmq-broker` | `5672` / `15672` | `5672` / `15672` | Panel web en `http://localhost:15672` (`guest` / `guest`) |
| `keycloak` | `8180` | `8080` | Consola en `http://localhost:8180` (`admin` / `admin`). Realm `cartelera`, cliente `cartelera-app`, usuarios `autor1` / `Autor1-dev` (rol `autor`) y `moderador1` / `Moderador1-dev` (rol `moderador`). Credenciales solo de desarrollo |

### Iniciar sesión en la aplicación (HU-08)

Abre `http://localhost:4200`: la aplicación te manda a la página de login de Keycloak y, al volver, te lleva a la vista de tu rol.

| Usuario | Contraseña | Llega a |
| :--- | :--- | :--- |
| `autor1` | `Autor1-dev` | Cartelera, con los formularios para publicar y comentar |
| `moderador1` | `Moderador1-dev` | Escritorio de moderación (también puede ver la cartelera, sin publicar ni comentar) |

El cliente usa Authorization Code con PKCE (`cartelera-app`, público). Las contraseñas solo sirven para desarrollo: el realm se vuelve a importar en cada `docker compose up`.

Para pedir un token desde la terminal (pruebas con `curl` o k6):

```bash
curl -s -d grant_type=password -d client_id=cartelera-app -d username=autor1 -d password=Autor1-dev \
  http://localhost:8180/realms/cartelera/protocol/openid-connect/token
```

### Verificación Rápida de Comunicación entre Servicios

Con los contenedores levantados, puedes validar tanto la consulta HTTP síncrona como el flujo de eventos asíncronos en RabbitMQ:

```bash
# 1. Prueba HTTP síncrona (publicaciones-service -> moderacion-service)
curl -X GET http://localhost:8080/api/test-comunicacion/autor/autor-bloqueado

# 2. Prueba asíncrona (publicaciones-service -> RabbitMQ -> moderacion-service)
curl -X POST http://localhost:8080/api/test-comunicacion/reportar \
  -H "Content-Type: application/json" \
  -d '{"publicacionId": 25, "textoPublicacion": "Prueba Docker", "autorPublicacionId": "user-1", "reportanteId": "user-2", "motivo": "Spam"}'

# 3. Confirmar recepción del evento en los logs de moderación
docker logs --tail 10 moderacion-service
```

---

## Pruebas, Datos de Desempeño y CI/CD

* **Pruebas Unitarias e Integración:** Ejecutar `./mvnw verify` (con `SPRING_PROFILES_ACTIVE=test`) dentro de `publicaciones-service` y `moderacion-service` para validar las reglas de negocio aisladas, los controladores REST y la matriz de autorización (`403` ante roles no autorizados).
* **Solo el dominio:** `./mvnw verify -Pdominio` corre las pruebas de dominio sin Spring, base de datos, red ni contenedores, y falla si cubren menos del 70 % (ver [`docs/mediciones/rq-02-testabilidad.md`](docs/mediciones/rq-02-testabilidad.md)).
* **Sembrado Masivo de Datos:** El proyecto contempla un guion de carga inicial con **5 000 publicaciones** y **20 000 comentarios** vinculados para validar el rendimiento de paginación y filtrado bajo volumen real.
* **Integración Continua:** Cada *push* o *Pull Request* dispara el flujo de **GitHub Actions**, bloqueando la integración de ramas que no superen la compilación o las pruebas automatizadas.

---

## Entregables del Proyecto

1. **Repositorio unificado:** Código fuente del cliente Angular, ambos microservicios Spring Boot y este `README.md`.
2. **Orquestación (`compose.yaml`):** Despliegue completo de servicios, bases de datos, corredor de mensajes, almacenamiento S3 y Keycloak con un solo comando.
3. **Configuración de Keycloak:** Archivo JSON del *realm* exportado con clientes, roles (`autor`, `moderador`) y usuarios de prueba.
4. **Suite de pruebas e informe de cobertura:** Pruebas unitarias de dominio, integración de controladores y matriz de seguridad automatizada.
5. **Pipeline CI:** Definición del flujo de trabajo en `.github/workflows` con ejecuciones en verde.
6. **Bitácora de decisiones arquitectónicas:** Registro documentado de decisiones técnicas, alternativas descartadas y su justificación frente a los atributos de calidad.