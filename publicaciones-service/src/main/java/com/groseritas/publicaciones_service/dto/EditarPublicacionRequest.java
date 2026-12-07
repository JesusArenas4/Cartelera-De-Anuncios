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
        String categoria
) {}