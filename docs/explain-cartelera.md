# Plan de ejecución de la cartelera y los comentarios (HU-04, HU-13, RQ-03)

Planes reales (`EXPLAIN (ANALYZE, BUFFERS)`) de las consultas que hace publicaciones-service, sobre
los datos de la siembra (CACM-22): 5.000 publicaciones (100 ocultas) y 20.000 comentarios.

**Máquina:** PostgreSQL 15.20 (imagen `postgres:15-alpine`, la misma del compose) en Docker, en un
equipo con 8 núcleos y 14 GB de RAM. Fecha: 2026-12-03.

## Conclusión

- La **página 1** y la **página 100** de la cartelera recorren el índice
  `idx_publicaciones_cartelera (fecha_creacion DESC, id DESC)` y leen solo las 21 filas que piden
  (20 + 1 para saber si hay otra página). Ninguna ordena en memoria y las dos tardan lo mismo:
  sin OFFSET, la página profunda no cuesta más que la primera.
- En la página 100 la condición del cursor `(fecha_creacion, id) < (…)` aparece como
  `Index Cond`: PostgreSQL salta directo a esa posición del índice.
- Los **comentarios** de una publicación se buscan por `idx_comentarios_publicacion` y son una
  sola consulta por página, sin importar cuántos tenga (la prueba
  `ComentariosPaginadosIntegracionTest` lo comprueba contando consultas).

### Por qué el índice no lleva `estado`

La primera versión del índice era `(estado, fecha_creacion DESC, id DESC)`. Como el 98 % de las
publicaciones son VISIBLE, el planificador lo ignoraba y prefería el índice simple por fecha más
un *Incremental Sort*. Con `(fecha_creacion DESC, id DESC)` el plan queda en un solo recorrido del
índice y las ocultas se descartan al pasar (`Rows Removed by Filter`), que es casi gratis.

### Índice parcial desde HU-18

Desde que los moderadores ocultan publicaciones, las ocultas pueden acumularse entre las más recientes,
justo donde empieza la cartelera, y dejan de ser casi gratis. La migración V6 cambia el índice por
`idx_publicaciones_visibles (fecha_creacion DESC, id DESC) WHERE estado = 'VISIBLE'`: tiene las mismas
columnas, pero las ocultas no están en él. La consulta lleva `estado = 'VISIBLE'` escrito y no como
parámetro, porque si no el planificador no puede saber que el índice le sirve.

Página 1 con las 1.000 publicaciones más recientes ocultas (2026-12-10, PostgreSQL 15.20):

| Índice | Filas descartadas | Bloques leídos | Tiempo |
|---|---|---|---|
| `idx_publicaciones_cartelera` (anterior) | 1.001 | 488 | 0,223 ms |
| `idx_publicaciones_visibles` (parcial) | 0 | 12 | 0,038 ms |

Los planes de más abajo son los de HU-04, medidos con el índice anterior.

## Cómo repetirlo

1. Levantar la base con la siembra: `docker compose up -d publicaciones-db publicaciones-service`
   (el compose activa el perfil `siembra`).
2. Actualizar las estadísticas: `docker exec publicaciones-db psql -U postgres -d publicaciones_db -c "ANALYZE"`.
3. Para la página 100, sacar el cursor de la fila 1.980 (las 99 páginas anteriores × 20):
   `SELECT fecha_creacion, id FROM publicaciones WHERE estado = 'VISIBLE' ORDER BY fecha_creacion DESC, id DESC OFFSET 1979 LIMIT 1;`
   (el OFFSET es solo para encontrar el punto de partida de esta medición; el servicio no lo usa).
4. Correr cada consulta con `EXPLAIN (ANALYZE, BUFFERS)`.

Las fechas cambian según el día en que se siembre (la siembra cuenta hacia atrás desde la hora
de arranque); los planes y los tiempos no.

## Página 1 de la cartelera

```sql
SELECT id, titulo, categoria, autor_id, fecha_creacion FROM publicaciones WHERE estado = 'VISIBLE' ORDER BY fecha_creacion DESC, id DESC LIMIT 21;
```

```
Limit  (cost=0.28..2.81 rows=21 width=89) (actual time=0.015..0.020 rows=21 loops=1)
  Buffers: shared hit=3
  ->  Index Scan using idx_publicaciones_cartelera on publicaciones  (cost=0.28..589.46 rows=4900 width=89) (actual time=0.013..0.018 rows=21 loops=1)
        Filter: ((estado)::text = 'VISIBLE'::text)
        Rows Removed by Filter: 1
        Buffers: shared hit=3
Planning:
  Buffers: shared hit=162
Planning Time: 0.520 ms
Execution Time: 0.037 ms
```

## Página 100 de la cartelera

Cursor de la última publicación de la página 99: fecha `2026-10-12 15:56:46`, id `2021`.

```sql
SELECT id, titulo, categoria, autor_id, fecha_creacion FROM publicaciones WHERE estado = 'VISIBLE' AND (fecha_creacion, id) < ('2026-10-12 15:56:46', 2021) ORDER BY fecha_creacion DESC, id DESC LIMIT 21;
```

```
Limit  (cost=0.28..3.80 rows=21 width=89) (actual time=0.022..0.028 rows=21 loops=1)
  Buffers: shared hit=4
  ->  Index Scan using idx_publicaciones_cartelera on publicaciones  (cost=0.28..489.65 rows=2919 width=89) (actual time=0.021..0.026 rows=21 loops=1)
        Index Cond: (ROW(fecha_creacion, id) < ROW('2026-10-12 15:56:46'::timestamp without time zone, 2021))
        Filter: ((estado)::text = 'VISIBLE'::text)
        Buffers: shared hit=4
Planning:
  Buffers: shared hit=161
Planning Time: 0.491 ms
Execution Time: 0.069 ms
```

## Primera página de comentarios de una publicación

```sql
SELECT id, publicacion_id, autor_id, texto, fecha_creacion FROM comentarios WHERE publicacion_id = 1 ORDER BY fecha_creacion, id LIMIT 21;
```

```
Limit  (cost=18.87..18.88 rows=4 width=67) (actual time=0.084..0.086 rows=4 loops=1)
  Buffers: shared hit=15
  ->  Sort  (cost=18.87..18.88 rows=4 width=67) (actual time=0.083..0.084 rows=4 loops=1)
        Sort Key: fecha_creacion, id
        Sort Method: quicksort  Memory: 25kB
        Buffers: shared hit=15
        ->  Bitmap Heap Scan on comentarios  (cost=4.32..18.83 rows=4 width=67) (actual time=0.035..0.049 rows=4 loops=1)
              Recheck Cond: (publicacion_id = 1)
              Heap Blocks: exact=4
              Buffers: shared hit=9
              ->  Bitmap Index Scan on idx_comentarios_publicacion  (cost=0.00..4.32 rows=4 width=0) (actual time=0.025..0.026 rows=4 loops=1)
                    Index Cond: (publicacion_id = 1)
                    Buffers: shared hit=5
Planning:
  Buffers: shared hit=114
Planning Time: 0.512 ms
Execution Time: 0.163 ms
```
