package com.groseritas.publicaciones_service.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Evento PublicacionReportada, contrato versión 1 (HU-07, RF-05).
 *
 * <ul>
 *   <li>{@code eventId}: identifica este reporte; moderacion-service lo usa para no procesarlo dos veces.</li>
 *   <li>{@code version}: versión del contrato. Un consumidor que no la conoce rechaza el evento.</li>
 *   <li>{@code textoPublicacion}: copia de título y cuerpo ({@code titulo + "\n" + cuerpo}), el mismo
 *       formato que evalúa el marcado automático; moderación no consulta de vuelta a este servicio.</li>
 *   <li>{@code reportanteId}: solo viaja entre servicios. Nunca se devuelve en una respuesta pública
 *       ni se escribe en los registros (RQ-01).</li>
 * </ul>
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

    public static final int VERSION_ACTUAL = 1;

    /** Evento nuevo: genera el {@code eventId} y toma el instante recibido como {@code ocurridoEn}. */
    public static PublicacionReportadaEvent nuevo(Long publicacionId, String textoPublicacion,
            String autorPublicacionId, String motivo, String reportanteId, Instant ocurridoEn) {
        return new PublicacionReportadaEvent(UUID.randomUUID().toString(), VERSION_ACTUAL, publicacionId,
                textoPublicacion, autorPublicacionId, motivo, reportanteId, ocurridoEn);
    }
}
