package com.groseritas.moderacion_service.event;

import java.time.Instant;

/**
 * Evento PublicacionReportada tal como llega de publicaciones-service, contrato versión 1 (HU-07).
 *
 * {@code reportanteId} se guarda en el caso solo para auditar y para no contar dos veces al mismo
 * reportante; no sale en ninguna respuesta (RQ-01) ni se escribe en los registros.
 */
public record PublicacionReportadaEvent(
        String eventId,
        int version,
        Long publicacionId,
        String textoPublicacion,
        String autorPublicacionId,
        String motivo,
        String reportanteId,
        Instant ocurridoEn
) {

    /** Única versión del contrato que este consumidor entiende. */
    public static final int VERSION_SOPORTADA = 1;
}
