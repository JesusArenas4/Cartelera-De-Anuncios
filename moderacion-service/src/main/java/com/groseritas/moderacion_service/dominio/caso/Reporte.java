package com.groseritas.moderacion_service.dominio.caso;

import java.time.Instant;
import java.util.Objects;

/**
 * Un reporte de un autor sobre la publicación de un caso (HU-07, RF-05).
 *
 * {@code reportanteId} existe para auditar, para que un mismo autor no cuente dos veces en un
 * caso y para que el moderador lo vea en el detalle del caso (HU-16). Fuera de ese detalle, que
 * solo alcanza el moderador, ninguna respuesta HTTP lo expone (RQ-01): ni la cola (HU-15) ni la
 * confirmación del reporte (HU-07).
 *
 * Java puro, sin Spring ni JPA (RQ-02).
 */
public record Reporte(String reportanteId, String motivo, Instant reportadoEn) {

    public static final int MOTIVO_MAXIMO = 500;

    public Reporte {
        if (reportanteId == null || reportanteId.isBlank()) {
            throw new IllegalArgumentException("El reporte necesita a quien reporta");
        }
        if (motivo == null || motivo.isBlank()) {
            throw new IllegalArgumentException("El reporte necesita un motivo");
        }
        if (motivo.length() > MOTIVO_MAXIMO) {
            throw new IllegalArgumentException("El motivo no puede pasar de " + MOTIVO_MAXIMO + " caracteres");
        }
        Objects.requireNonNull(reportadoEn, "El reporte necesita el instante en que ocurrió");
    }

    /** ¿Lo hizo esta misma persona? Un autor cuenta una sola vez por caso. */
    public boolean esDe(String otroReportanteId) {
        return reportanteId.equals(otroReportanteId);
    }
}
