package com.groseritas.publicaciones_service.event;

/**
 * Se emite cuando una publicación queda guardada (HU-14). moderacion-service la evalúa con las
 * reglas de marcado; publicar no espera esa evaluación.
 */
public record PublicacionCreadaEvent(
        Long publicacionId,
        String autorId,
        String titulo,
        String cuerpo,
        String fechaCreacion
) {}
