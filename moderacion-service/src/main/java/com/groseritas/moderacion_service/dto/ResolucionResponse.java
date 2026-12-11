package com.groseritas.moderacion_service.dto;

import java.time.Instant;

import com.groseritas.moderacion_service.dominio.resolucion.Decision;
import com.groseritas.moderacion_service.dominio.resolucion.Resolucion;

/** La decisión tal como quedó en el registro: caso, decisión, moderador, justificación y fecha. */
public record ResolucionResponse(long casoId, Decision decision, String moderadorId, String justificacion,
        Instant fecha) {

    public static ResolucionResponse desde(Resolucion resolucion) {
        return new ResolucionResponse(resolucion.casoId(), resolucion.decision(), resolucion.moderadorId(),
                resolucion.justificacion(), resolucion.fecha());
    }
}
