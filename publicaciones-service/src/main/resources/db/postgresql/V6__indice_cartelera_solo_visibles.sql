-- HU-18: la cartelera nunca muestra las publicaciones OCULTA. Con un índice parcial quedan fuera del
-- índice: no se leen ni se descartan al recorrer, por muchas que se acumulen (RQ-03).
--
-- V5 es de HU-22. Está en db/postgresql porque H2, que usan las pruebas, no admite índices parciales.
CREATE INDEX idx_publicaciones_visibles ON publicaciones (fecha_creacion DESC, id DESC)
    WHERE estado = 'VISIBLE';

-- Solo lo usaba la cartelera, que ahora usa el parcial.
DROP INDEX idx_publicaciones_cartelera;
