package com.groseritas.publicaciones_service.dto;

import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record PublicacionResponse(
        Long id,
        String titulo,
        String cuerpo,
        String categoria,
        UUID autorId,
        String estado,
        LocalDateTime fechaCreacion,
        List<String> imagenes
) {
    public static PublicacionResponse desde(Publicacion p) {
        return new PublicacionResponse(
                p.getId(),
                p.getTitulo(),
                p.getCuerpo(),
                p.getCategoria().name(),
                p.getAutorId(),
                p.getEstado().name(),
                p.getFechaCreacion(),
                p.getClavesImagenes()
        );
    }
}