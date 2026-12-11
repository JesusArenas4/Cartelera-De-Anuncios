package com.groseritas.moderacion_service.dominio.caso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class CasoTest {

    static final Instant AHORA = Instant.parse("2026-12-07T15:00:00Z");
    static final Evidencia EVIDENCIA = new Evidencia("R-1", "estafa", "fraude", 0, 6);
    static final Reporte REPORTE = new Reporte("reportante-1", "Es spam", AHORA);

    private static Caso caso(Long id, Instant creadoEn, EstadoCaso estado, List<Evidencia> evidencias,
            List<Reporte> reportes) {
        return new Caso(id, 10L, "autor-1", "Título\nCuerpo", estado, creadoEn, evidencias, reportes);
    }

    @Test
    @DisplayName("Un caso con evidencia está señalado por una regla y no reportado por autores")
    void unCasoSenaladoPorUnaReglaNoTieneReportes() {
        Caso caso = caso(1L, AHORA, EstadoCaso.PENDIENTE, List.of(EVIDENCIA), List.of());

        assertThat(caso.senaladoPorRegla()).isTrue();
        assertThat(caso.reportadoPorAutores()).isFalse();
        assertThat(caso.cantidadReportes()).isZero();
    }

    @Test
    @DisplayName("Un caso con dos reportes cuenta dos y no está señalado por ninguna regla")
    void unCasoReportadoCuentaSusReportes() {
        Reporte otro = new Reporte("reportante-2", "Ofensivo", AHORA.plusSeconds(1));
        Caso caso = caso(1L, AHORA, EstadoCaso.PENDIENTE, null, List.of(REPORTE, otro));

        assertThat(caso.reportadoPorAutores()).isTrue();
        assertThat(caso.senaladoPorRegla()).isFalse();
        assertThat(caso.cantidadReportes()).isEqualTo(2);
        assertThat(caso.evidencias()).isEmpty();
    }

    @Test
    @DisplayName("Un caso puede estar señalado por una regla y reportado por autores a la vez")
    void puedeTenerEvidenciasYReportesALaVez() {
        Caso caso = caso(1L, AHORA, EstadoCaso.PENDIENTE, List.of(EVIDENCIA), List.of(REPORTE));

        assertThat(caso.senaladoPorRegla()).isTrue();
        assertThat(caso.reportadoPorAutores()).isTrue();
    }

    @Test
    @DisplayName("Sin evidencias ni reportes no hay caso")
    void sinEvidenciasNiReportesNoEsUnCaso() {
        assertThatThrownBy(() -> caso(1L, AHORA, EstadoCaso.PENDIENTE, List.of(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** Recorre todos los estados: uno nuevo en EstadoCaso obliga a decidir si sigue en la cola. */
    @ParameterizedTest(name = "un caso {0}: solo el PENDIENTE sigue en la cola de moderación")
    @EnumSource(EstadoCaso.class)
    void soloElPendienteEstaEnLaCola(EstadoCaso estado) {
        boolean enLaCola = caso(1L, AHORA, estado, List.of(EVIDENCIA), null).estaPendiente();

        assertThat(enLaCola)
                .as("Un caso %s debe estar en la cola solo si está pendiente", estado)
                .isEqualTo(estado == EstadoCaso.PENDIENTE);
    }

    @Test
    @DisplayName("De dos casos, el más antiguo es el que se abrió antes")
    void elMasAntiguoEsElQueSeAbrioAntes() {
        Caso viejo = caso(5L, AHORA.minusSeconds(60), EstadoCaso.PENDIENTE, List.of(EVIDENCIA), null);
        Caso nuevo = caso(1L, AHORA, EstadoCaso.PENDIENTE, List.of(EVIDENCIA), null);

        assertThat(viejo.esMasAntiguoQue(nuevo)).isTrue();
        assertThat(nuevo.esMasAntiguoQue(viejo)).isFalse();
    }

    @Test
    @DisplayName("Dos casos abiertos en el mismo instante se ordenan por id")
    void enElMismoInstanteDesempataElId() {
        Caso primero = caso(1L, AHORA, EstadoCaso.PENDIENTE, List.of(EVIDENCIA), null);
        Caso segundo = caso(2L, AHORA, EstadoCaso.PENDIENTE, List.of(EVIDENCIA), null);

        assertThat(primero.esMasAntiguoQue(segundo)).isTrue();
        assertThat(segundo.esMasAntiguoQue(primero)).isFalse();
        assertThat(primero.esMasAntiguoQue(primero)).isFalse();
    }

    @Test
    @DisplayName("Los reportes de un caso no se pueden modificar desde afuera")
    void lasListasNoSePuedenModificarDesdeAfuera() {
        List<Reporte> reportes = new ArrayList<>(List.of(REPORTE));
        Caso caso = caso(1L, AHORA, EstadoCaso.PENDIENTE, null, reportes);

        reportes.add(new Reporte("reportante-2", "Otro", AHORA));

        assertThat(caso.cantidadReportes()).isEqualTo(1);
        assertThatThrownBy(() -> caso.reportes().add(REPORTE)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("Un caso exige id, fecha, estado y autor")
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
