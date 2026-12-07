package com.groseritas.moderacion_service.dominio.caso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;

class ReporteTest {

    private static final Instant AHORA = Instant.parse("2026-12-07T15:00:00Z");

    @Test
    void unReporteValidoConservaSusDatos() {
        Reporte reporte = new Reporte("autor-2", "Es spam", AHORA);

        assertThat(reporte.reportanteId()).isEqualTo("autor-2");
        assertThat(reporte.motivo()).isEqualTo("Es spam");
        assertThat(reporte.reportadoEn()).isEqualTo(AHORA);
    }

    @Test
    void sinReportanteNoHayReporte() {
        assertThatThrownBy(() -> new Reporte(null, "Es spam", AHORA)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Reporte("  ", "Es spam", AHORA)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sinMotivoNoHayReporte() {
        assertThatThrownBy(() -> new Reporte("autor-2", null, AHORA)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Reporte("autor-2", " ", AHORA)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void elMotivoTieneUnLimiteDe500Caracteres() {
        assertThat(new Reporte("autor-2", "a".repeat(500), AHORA).motivo()).hasSize(500);
        assertThatThrownBy(() -> new Reporte("autor-2", "a".repeat(501), AHORA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sinInstanteNoHayReporte() {
        assertThatThrownBy(() -> new Reporte("autor-2", "Es spam", null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void sabeSiLoHizoLaMismaPersona() {
        Reporte reporte = new Reporte("autor-2", "Es spam", AHORA);

        assertThat(reporte.esDe("autor-2")).isTrue();
        assertThat(reporte.esDe("autor-3")).isFalse();
    }
}
