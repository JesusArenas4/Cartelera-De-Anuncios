package com.groseritas.publicaciones_service.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;

/** Una publicación en la lista de la cartelera: sin el cuerpo, que se ve en el detalle (HU-11). */
public record PublicacionResumenResponse(
        Long id,
        String titulo,
        String categoria,
        UUID autorId,
        LocalDateTime fechaCreacion) {

    public static PublicacionResumenResponse desde(Publicacion p) {
        return new PublicacionResumenResponse(
                p.getId(), p.getTitulo(), p.getCategoria().name(), p.getAutorId(), p.getFechaCreacion());
    }
}
