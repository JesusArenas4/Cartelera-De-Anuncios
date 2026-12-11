package com.groseritas.moderacion_service.dto;

import java.time.Instant;

import com.groseritas.moderacion_service.dominio.resolucion.Decision;
import com.groseritas.moderacion_service.dominio.resolucion.Resolucion;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de POST /api/casos/{id}/resolucion (HU-17, HU-18, HU-19).
 * No trae el moderador: sale del token. {@code fechaFin} solo es obligatoria cuando
 * {@code decision == RESTRINGIR_AUTOR} y se valida en el dominio.
 */
public record ResolverCasoRequest(
        @NotNull(message = "La decisión es obligatoria") Decision decision,
        @Size(max = Resolucion.LONGITUD_MAXIMA_JUSTIFICACION,
                message = "La justificación admite hasta " + Resolucion.LONGITUD_MAXIMA_JUSTIFICACION
                        + " caracteres") String justificacion,
        Instant fechaFin) {

    public ResolverCasoRequest(Decision decision, String justificacion) {
        this(decision, justificacion, null);
    }
}