package com.groseritas.moderacion_service.dominio.caso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class CasoTest {

    static final Instant AHORA = Instant.parse("2026-12-07T15:00:00Z");
    static final Evidencia EVIDENCIA = new Evidencia("R-1", "estafa", "fraude", 0, 6);
    static final Reporte REPORTE = new Reporte("reportante-1", "Es spam", AHORA);

    private static Caso caso(Long id, Instant creadoEn, EstadoCaso estado, List<Evidencia> evidencias,
            List<Reporte> reportes) {
        return new Caso(id, 10L, "autor-1", "Título\nCuerpo", estado, creadoEn, evidencias, reportes);
    }

    @Test
    void unCasoSenaladoPorUnaReglaNoTieneReportes() {
        Caso caso = caso(1L, AHORA, EstadoCaso.PENDIENTE, List.of(EVIDENCIA), List.of());

        assertThat(caso.senaladoPorRegla()).isTrue();
        assertThat(caso.reportadoPorAutores()).isFalse();
        assertThat(caso.cantidadReportes()).isZero();
    }

    @Test
    void unCasoReportadoCuentaSusReportes() {
        Reporte otro = new Reporte("reportante-2", "Ofensivo", AHORA.plusSeconds(1));
        Caso caso = caso(1L, AHORA, EstadoCaso.PENDIENTE, null, List.of(REPORTE, otro));

        assertThat(caso.reportadoPorAutores()).isTrue();
        assertThat(caso.senaladoPorRegla()).isFalse();
        assertThat(caso.cantidadReportes()).isEqualTo(2);
        assertThat(caso.evidencias()).isEmpty();
    }

    @Test
    void puedeTenerEvidenciasYReportesALaVez() {
        Caso caso = caso(1L, AHORA, EstadoCaso.PENDIENTE, List.of(EVIDENCIA), List.of(REPORTE));

        assertThat(caso.senaladoPorRegla()).isTrue();
        assertThat(caso.reportadoPorAutores()).isTrue();
    }

    @Test
    void sinEvidenciasNiReportesNoEsUnCaso() {
        assertThatThrownBy(() -> caso(1L, AHORA, EstadoCaso.PENDIENTE, List.of(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void soloElPendienteEstaEnLaCola() {
        assertThat(caso(1L, AHORA, EstadoCaso.PENDIENTE, List.of(EVIDENCIA), null).estaPendiente()).isTrue();
        assertThat(caso(1L, AHORA, EstadoCaso.RESUELTO, List.of(EVIDENCIA), null).estaPendiente()).isFalse();
    }

    @Test
    void elMasAntiguoEsElQueSeAbrioAntes() {
        Caso viejo = caso(5L, AHORA.minusSeconds(60), EstadoCaso.PENDIENTE, List.of(EVIDENCIA), null);
        Caso nuevo = caso(1L, AHORA, EstadoCaso.PENDIENTE, List.of(EVIDENCIA), null);

        assertThat(viejo.esMasAntiguoQue(nuevo)).isTrue();
        assertThat(nuevo.esMasAntiguoQue(viejo)).isFalse();
    }

    @Test
    void enElMismoInstanteDesempataElId() {
        Caso primero = caso(1L, AHORA, EstadoCaso.PENDIENTE, List.of(EVIDENCIA), null);
        Caso segundo = caso(2L, AHORA, EstadoCaso.PENDIENTE, List.of(EVIDENCIA), null);

        assertThat(primero.esMasAntiguoQue(segundo)).isTrue();
        assertThat(segundo.esMasAntiguoQue(primero)).isFalse();
        assertThat(primero.esMasAntiguoQue(primero)).isFalse();
    }

    @Test
    void lasListasNoSePuedenModificarDesdeAfuera() {
        List<Reporte> reportes = new ArrayList<>(List.of(REPORTE));
        Caso caso = caso(1L, AHORA, EstadoCaso.PENDIENTE, null, reportes);

        reportes.add(new Reporte("reportante-2", "Otro", AHORA));

        assertThat(caso.cantidadReportes()).isEqualTo(1);
        assertThatThrownBy(() -> caso.reportes().add(REPORTE)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void exigeLosDatosBasicos() {
        assertThatThrownBy(() -> caso(null, AHORA, EstadoCaso.PENDIENTE, List.of(EVIDENCIA), null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> caso(1L, null, EstadoCaso.PENDIENTE, List.of(EVIDENCIA), null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> caso(1L, AHORA, null, List.of(EVIDENCIA), null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Caso(1L, 10L, " ", "t", EstadoCaso.PENDIENTE, AHORA, List.of(EVIDENCIA), null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
