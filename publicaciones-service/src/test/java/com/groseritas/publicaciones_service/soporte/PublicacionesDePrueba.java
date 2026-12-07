package com.groseritas.publicaciones_service.soporte;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

/**
 * Inserta publicaciones con la fecha y el estado que pida la prueba. La entidad no deja elegirlos
 * (la fecha es la de creación y nace VISIBLE), y para probar la paginación hacen falta fechas
 * repetidas y publicaciones ocultas.
 */
public final class PublicacionesDePrueba {

    private final JdbcTemplate jdbc;

    public PublicacionesDePrueba(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void borrarTodo() {
        jdbc.update("delete from publicaciones");
    }

    /** @return el id generado */
    public long insertar(String titulo, String categoria, UUID autorId, String estado, LocalDateTime fecha) {
        KeyHolder id = new GeneratedKeyHolder();
        jdbc.update(conexion -> {
            var sentencia = conexion.prepareStatement(
                    "insert into publicaciones (titulo, cuerpo, categoria, autor_id, estado, fecha_creacion) "
                            + "values (?, ?, ?, ?, ?, ?)",
                    new String[] { "id" });
            sentencia.setString(1, titulo);
            sentencia.setString(2, "Cuerpo de " + titulo);
            sentencia.setString(3, categoria);
            sentencia.setObject(4, autorId);
            sentencia.setString(5, estado);
            sentencia.setTimestamp(6, Timestamp.valueOf(fecha));
            return sentencia;
        }, id);
        return id.getKey().longValue();
    }

    public long visible(String titulo, LocalDateTime fecha) {
        return insertar(titulo, "GENERAL", UUID.randomUUID(), "VISIBLE", fecha);
    }

    public long oculta(String titulo, LocalDateTime fecha) {
        return insertar(titulo, "GENERAL", UUID.randomUUID(), "OCULTA", fecha);
    }
}
