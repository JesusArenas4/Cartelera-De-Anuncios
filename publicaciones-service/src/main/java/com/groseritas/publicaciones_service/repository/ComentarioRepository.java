package com.groseritas.publicaciones_service.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.groseritas.publicaciones_service.dominio.comentario.Comentario;

/**
 * Los comentarios de una publicación se leen del más viejo al más nuevo, por cursor (HU-13).
 * Las dos consultas tocan solo la tabla comentarios y usan idx_comentarios_publicacion
 * (publicacion_id, fecha_creacion, id): una sola consulta por página, sin N+1 (RQ-03).
 */
public interface ComentarioRepository extends JpaRepository<Comentario, Long> {

    @Query("select c from Comentario c where c.publicacionId = :publicacionId order by c.fechaCreacion, c.id")
    List<Comentario> primeros(@Param("publicacionId") long publicacionId, Limit limite);

    @Query("""
            select c from Comentario c
            where c.publicacionId = :publicacionId and (c.fechaCreacion, c.id) > (:fecha, :id)
            order by c.fechaCreacion, c.id""")
    List<Comentario> posteriores(@Param("publicacionId") long publicacionId, @Param("fecha") LocalDateTime fecha,
            @Param("id") long id, Limit limite);
}
