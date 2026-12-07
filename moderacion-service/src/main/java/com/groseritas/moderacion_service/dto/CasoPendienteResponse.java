package com.groseritas.moderacion_service.dto;

import java.time.Instant;
import java.util.List;

import com.groseritas.moderacion_service.dominio.caso.Caso;
import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.dominio.caso.Reporte;

/**
 * Un caso tal como lo ve el moderador en la cola (HU-15).
 *
 * Los reportes llevan el motivo y la fecha, nunca quién reportó (RQ-01): el moderador ve cuántos
 * son y por qué, no quiénes.
 */
public record CasoPendienteResponse(
        Long id,
        Long publicacionId,
        String autorId,
        String texto,
        Instant creadoEn,
        int cantidadReportes,
        List<ReporteResponse> reportes,
        List<EvidenciaResponse> evidencias) {

    public static CasoPendienteResponse desde(Caso caso) {
        return new CasoPendienteResponse(caso.id(), caso.publicacionId(), caso.autorId(), caso.texto(),
                caso.creadoEn(), caso.cantidadReportes(),
                caso.reportes().stream().map(ReporteResponse::desde).toList(),
                caso.evidencias().stream().map(EvidenciaResponse::desde).toList());
    }

    public record ReporteResponse(String motivo, Instant reportadoEn) {
        static ReporteResponse desde(Reporte reporte) {
            return new ReporteResponse(reporte.motivo(), reporte.reportadoEn());
        }
    }

    public record EvidenciaResponse(String reglaId, String termino, String categoriaSenal, int inicio, int fin) {
        static EvidenciaResponse desde(Evidencia evidencia) {
            return new EvidenciaResponse(evidencia.reglaId(), evidencia.termino(), evidencia.categoriaSenal(),
                    evidencia.inicio(), evidencia.fin());
        }
    }
}
