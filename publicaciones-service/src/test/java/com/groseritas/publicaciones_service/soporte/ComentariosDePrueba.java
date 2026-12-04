package com.groseritas.publicaciones_service.soporte;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

/** Inserta comentarios con la fecha que pida la prueba (la entidad usa la hora actual). */
public final class ComentariosDePrueba {

    private final JdbcTemplate jdbc;

    public ComentariosDePrueba(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** @return el id generado */
    public long insertar(long publicacionId, String texto, LocalDateTime fecha) {
        KeyHolder id = new GeneratedKeyHolder();
        jdbc.update(conexion -> {
            var sentencia = conexion.prepareStatement(
                    "insert into comentarios (publicacion_id, autor_id, texto, fecha_creacion) values (?, ?, ?, ?)",
                    new String[] { "id" });
            sentencia.setLong(1, publicacionId);
            sentencia.setObject(2, UUID.randomUUID());
            sentencia.setString(3, texto);
            sentencia.setTimestamp(4, Timestamp.valueOf(fecha));
            return sentencia;
        }, id);
        return id.getKey().longValue();
    }
}
