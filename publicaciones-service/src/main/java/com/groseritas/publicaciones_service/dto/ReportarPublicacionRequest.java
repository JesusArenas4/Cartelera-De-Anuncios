package com.groseritas.publicaciones_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cuerpo de POST /api/publicaciones/{id}/reportes. El reportante sale del token, nunca del cuerpo. */
public record ReportarPublicacionRequest(
        @NotBlank(message = "El motivo es obligatorio")
        @Size(max = 500, message = "El motivo no puede pasar de 500 caracteres")
        String motivo
) {}
