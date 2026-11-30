package com.groseritas.publicaciones_service.client;

import java.time.Instant;

/** Respuesta de GET /api/restricciones/autores/{autorId}/vigente en moderacion-service. */
public record RestriccionVigente(boolean restringido, String motivo, Instant fin) {
}
