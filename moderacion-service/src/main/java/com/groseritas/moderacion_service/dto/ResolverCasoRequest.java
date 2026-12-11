package com.groseritas.moderacion_service.dto;

import com.groseritas.moderacion_service.dominio.resolucion.Decision;
import com.groseritas.moderacion_service.dominio.resolucion.Resolucion;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de POST /api/casos/{id}/resolucion (HU-17). No trae el moderador: sale del token.
 *
 * La justificación vacía no se valida aquí sino en el dominio, que responde con
 * {@code JustificacionVaciaException}: así la regla vive en un solo sitio.
 */
public record ResolverCasoRequest(
        @NotNull(message = "La decisión es obligatoria") Decision decision,
        @Size(max = Resolucion.LONGITUD_MAXIMA_JUSTIFICACION,
                message = "La justificación admite hasta " + Resolucion.LONGITUD_MAXIMA_JUSTIFICACION
                        + " caracteres") String justificacion) {
}
