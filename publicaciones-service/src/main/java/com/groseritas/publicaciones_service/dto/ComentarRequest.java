package com.groseritas.publicaciones_service.dto;

/**
 * Cuerpo de POST /api/publicaciones/{id}/comentarios. Solo el texto: el autor sale del token y la
 * publicación de la URL. Vacío o largo lo rechaza el dominio con su excepción propia.
 */
public record ComentarRequest(String texto) {
}
