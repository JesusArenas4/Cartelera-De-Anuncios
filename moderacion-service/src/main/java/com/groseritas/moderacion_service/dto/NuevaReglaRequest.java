package com.groseritas.moderacion_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de POST /api/reglas (HU-23). Los largos son los de las columnas de {@code regla_marcado}.
 *
 * @param termino        palabra o frase a buscar; se guarda normalizada
 * @param categoriaSenal categoría de la señal, por ejemplo fraude, insulto o spam
 */
public record NuevaReglaRequest(
        @NotBlank(message = "El término es obligatorio")
        @Size(max = 100, message = "El término admite hasta 100 caracteres")
        String termino,
        @NotBlank(message = "La categoría es obligatoria")
        @Size(max = 30, message = "La categoría admite hasta 30 caracteres")
        String categoriaSenal) {
}
