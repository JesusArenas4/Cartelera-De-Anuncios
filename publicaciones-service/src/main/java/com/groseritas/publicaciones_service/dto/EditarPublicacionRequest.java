package com.groseritas.publicaciones_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EditarPublicacionRequest(
        @NotBlank(message = "El título es obligatorio")
        @Size(max = 150, message = "El título no puede superar los 150 caracteres")
        String titulo,

        @NotBlank(message = "El cuerpo es obligatorio")
        String cuerpo,

        @NotBlank(message = "La categoría es obligatoria")
        String categoria,

        /** Solo cuenta cuando un moderador edita lo ajeno (HU-22); el dueño puede omitirla. */
        String justificacion
) {

    public EditarPublicacionRequest(String titulo, String cuerpo, String categoria) {
        this(titulo, cuerpo, categoria, null);
    }
}