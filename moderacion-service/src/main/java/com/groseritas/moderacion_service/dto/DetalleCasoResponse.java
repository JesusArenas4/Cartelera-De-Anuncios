package com.groseritas.moderacion_service.dto;

import java.time.Instant;
import java.util.List;

import com.groseritas.moderacion_service.dominio.caso.Caso;
import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.Reporte;
import com.groseritas.moderacion_service.dto.CasoPendienteResponse.EvidenciaResponse;

/**
 * Respuesta de GET /api/casos/{id} (HU-16): las tres evidencias juntas para decidir con fundamento.
 *
 * A diferencia de la cola, cada reporte trae {@code reportanteId}: solo el moderador llega a este
 * endpoint (la cadena de seguridad lo cierra al autor), así que quién reportó no sale de la
 * moderación (RQ-01).
 */
public record DetalleCasoResponse(
        Long id,
        Long publicacionId,
        String autorId,
        String texto,
        EstadoCaso estado,
        Instant creadoEn,
        int cantidadReportes,
        List<ReporteDetalleResponse> reportes,
        List<EvidenciaResponse> evidencias) {

    public static DetalleCasoResponse desde(Caso caso) {
        return new DetalleCasoResponse(caso.id(), caso.publicacionId(), caso.autorId(), caso.texto(),
                caso.estado(), caso.creadoEn(), caso.cantidadReportes(),
                caso.reportes().stream().map(ReporteDetalleResponse::desde).toList(),
                caso.evidencias().stream().map(EvidenciaResponse::desde).toList());
    }

    public record ReporteDetalleResponse(String reportanteId, String motivo, Instant reportadoEn) {
        static ReporteDetalleResponse desde(Reporte reporte) {
            return new ReporteDetalleResponse(reporte.reportanteId(), reporte.motivo(), reporte.reportadoEn());
        }
    }
}
