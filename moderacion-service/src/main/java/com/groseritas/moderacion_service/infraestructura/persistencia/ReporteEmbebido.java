package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.time.Instant;

import com.groseritas.moderacion_service.dominio.caso.Reporte;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Fila de {@code caso_reporte}. De solo inserción: un reporte no se edita. */
@Embeddable
public class ReporteEmbebido {

    @Column(name = "reportante_id", nullable = false, updatable = false, length = 64)
    private String reportanteId;

    @Column(nullable = false, updatable = false, length = 500)
    private String motivo;

    @Column(name = "reportado_en", nullable = false, updatable = false)
    private Instant reportadoEn;

    protected ReporteEmbebido() {
    }

    static ReporteEmbebido desde(Reporte reporte) {
        ReporteEmbebido fila = new ReporteEmbebido();
        fila.reportanteId = reporte.reportanteId();
        fila.motivo = reporte.motivo();
        fila.reportadoEn = reporte.reportadoEn();
        return fila;
    }

    Reporte aDominio() {
        return new Reporte(reportanteId, motivo, reportadoEn);
    }

    boolean esDe(String otroReportanteId) {
        return reportanteId.equals(otroReportanteId);
    }
}
