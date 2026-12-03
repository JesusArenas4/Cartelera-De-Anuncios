package com.groseritas.publicaciones_service.dto;

import java.util.List;

/**
 * Una página de resultados por cursor. {@code siguienteCursor} es null en la última página: el
 * cliente lo devuelve tal cual en el parámetro {@code cursor} para pedir la siguiente.
 */
public record PaginaResponse<T>(List<T> elementos, String siguienteCursor) {
}
