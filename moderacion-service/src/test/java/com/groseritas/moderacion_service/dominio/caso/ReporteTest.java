package com.groseritas.moderacion_service.dominio.caso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReporteTest {

    private static final Instant AHORA = Instant.parse("2026-12-07T15:00:00Z");

    @Test
    @DisplayName("Un reporte válido conserva quién reportó, el motivo y la fecha")
    void unReporteValidoConservaSusDatos() {
        Reporte reporte = new Reporte("autor-2", "Es spam", AHORA);

        assertThat(reporte.reportanteId()).isEqualTo("autor-2");
        assertThat(reporte.motivo()).isEqualTo("Es spam");
        assertThat(reporte.reportadoEn()).isEqualTo(AHORA);
    }

    @Test
    @DisplayName("Sin reportante no hay reporte")
    void sinReportanteNoHayReporte() {
        assertThatThrownBy(() -> new Reporte(null, "Es spam", AHORA)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Reporte("  ", "Es spam", AHORA)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Sin motivo no hay reporte")
    void sinMotivoNoHayReporte() {
        assertThatThrownBy(() -> new Reporte("autor-2", null, AHORA)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Reporte("autor-2", " ", AHORA)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("El motivo de un reporte admite 500 caracteres y rechaza 501")
    void elMotivoTieneUnLimiteDe500Caracteres() {
        assertThat(new Reporte("autor-2", "a".repeat(500), AHORA).motivo()).hasSize(500);
        assertThatThrownBy(() -> new Reporte("autor-2", "a".repeat(501), AHORA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Sin fecha no hay reporte")
    void sinInstanteNoHayReporte() {
        assertThatThrownBy(() -> new Reporte("autor-2", "Es spam", null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Un reporte reconoce a quien lo hizo y no a otra persona")
    void sabeSiLoHizoLaMismaPersona() {
        Reporte reporte = new Reporte("autor-2", "Es spam", AHORA);

        assertThat(reporte.esDe("autor-2")).isTrue();
        assertThat(reporte.esDe("autor-3")).isFalse();
    }
}
