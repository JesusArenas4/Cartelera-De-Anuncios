# Prueba de humo desde una máquina limpia

Comprueba el entregable 02: que otra persona clona el repositorio y levanta todo **siguiendo solo
el [README](../README.md)**, sin pasos manuales ni ayuda de quien lo escribió.

La hace un integrante que no preparó el compose ni el README, en su propio equipo. Si algo falla
o el README no lo explica, se anota tal cual en la tabla de abajo y se corrige el README o el
compose, no la máquina.

## Antes de empezar

Para que sea de verdad «desde cero», en el equipo de prueba:

```bash
docker compose -p cartelera-de-anuncios down -v   # solo si ya habías levantado el proyecto antes
```

y clonar en una carpeta nueva, no reutilizar una copia vieja del repositorio.

## Lista de comprobación

| # | Paso (según el README) | Resultado esperado | ¿Cumple? | Notas |
| - | ---------------------- | ------------------ | -------- | ----- |
| 1 | `git clone …` y `cd Cartelera-De-Anuncios` | La carpeta tiene `compose.yaml` y `.env.example` | | |
| 2 | `docker compose up -d --build --wait` | Termina sin error. Anotar cuánto tardó | | |
| 3 | `docker compose ps -a` | Todos `healthy`; `minio-init` en `Exited (0)` | | |
| 4 | Abrir http://localhost:4200 | Redirige al login de Keycloak | | |
| 5 | Entrar como `autor1` / `Autor1-dev` | Llega a la cartelera con publicaciones sembradas | | |
| 6 | Publicar un anuncio con una imagen | Aparece en la cartelera y la imagen se ve en el detalle | | |
| 7 | Publicar un anuncio que diga «estafa» | Se publica igual (el marcado no oculta nada) | | |
| 8 | Comentar y reportar una publicación ajena | El comentario aparece; el reporte se confirma | | |
| 9 | Cerrar sesión y entrar como `moderador1` / `Moderador1-dev` | Llega a Moderación | | |
| 10 | Revisar la cola | Están el caso marcado del paso 7 y el reportado del paso 8, con su evidencia | | |
| 11 | Abrir «Administrar reglas de marcado» | Lista las reglas iniciales (estafa, idiota, spam…) | | |
| 12 | Con el token de `autor1`, `curl … :8081/api/casos` (sección «Probar la API» del README) | `403` | | |
| 13 | `SPRING_PROFILES_ACTIVE=test ./mvnw -B verify` en `moderacion-service` | `BUILD SUCCESS` (requiere JDK 17) | | |
| 14 | `docker compose down -v` | Apaga y borra todo | | |

## Resultado

- **Quién la hizo y cuándo:**
- **Equipo** (sistema operativo, RAM, versión de Docker y de Compose):
- **Tiempo del primer `up`:**
- **Problemas encontrados y cómo se corrigieron** (con el enlace al commit o PR):
