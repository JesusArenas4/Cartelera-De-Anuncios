package com.groseritas.publicaciones_service.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import com.groseritas.publicaciones_service.dominio.comentario.Comentario;

public record ComentarioResponse(
        Long id,
        Long publicacionId,
        UUID autorId,
        String texto,
        LocalDateTime fechaCreacion) {

    public static ComentarioResponse desde(Comentario c) {
        return new ComentarioResponse(c.getId(), c.getPublicacionId(), c.getAutorId(), c.getTexto(),
                c.getFechaCreacion());
    }
}
