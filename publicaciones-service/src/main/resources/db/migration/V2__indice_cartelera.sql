-- HU-04: la cartelera se recorre por (fecha_creacion, id) descendente con un cursor. Con este
-- índice PostgreSQL resuelve la condición del cursor (fecha_creacion, id) < (?, ?) dentro del
-- índice y entrega las filas ya ordenadas: sin ordenar en memoria y sin OFFSET (RQ-03).
--
-- estado no va en el índice: casi todas las publicaciones son VISIBLE, así que filtrarlas al
-- recorrer cuesta lo mismo, y con estado primero el planificador prefería otro índice más una
-- ordenación (ver docs/explain-cartelera.md).
CREATE INDEX idx_publicaciones_cartelera ON publicaciones (fecha_creacion DESC, id DESC);

-- Queda cubierto por el anterior (es su prefijo).
DROP INDEX idx_publicaciones_fecha_creacion;
