package com.groseritas.moderacion_service.dominio.resolucion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.groseritas.moderacion_service.dominio.caso.CasoYaResueltoException;
import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;

class ResolucionTest {

    static final Instant AHORA = Instant.parse("2026-12-06T15:00:00Z");

    @Test
    void unCasoPendienteSeResuelveSinAccionConLaJustificacionLimpia() {
        Resolucion resolucion = Resolucion.sobre(7L, EstadoCaso.PENDIENTE, Decision.SIN_ACCION, "mod-1",
                "  El término se usa en sentido literal.  ", AHORA);

        assertThat(resolucion).isEqualTo(new Resolucion(7L, Decision.SIN_ACCION, "mod-1",
                "El término se usa en sentido literal.", AHORA));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "   ", "\n\t" })
    void sinJustificacionLanzaJustificacionVacia(String justificacion) {
        assertThatThrownBy(() -> Resolucion.sobre(7L, EstadoCaso.PENDIENTE, Decision.SIN_ACCION, "mod-1",
                justificacion, AHORA)).isInstanceOf(JustificacionVaciaException.class);
    }

    @Test
    void unCasoYaResueltoNoAdmiteOtraDecision() {
        assertThatThrownBy(() -> Resolucion.sobre(7L, EstadoCaso.RESUELTO, Decision.SIN_ACCION, "mod-2",
                "Otra opinión", AHORA)).isInstanceOf(CasoYaResueltoException.class);
    }

    @Test
    void exigeElModeradorYLaDecision() {
        assertThatThrownBy(() -> new Resolucion(7L, Decision.SIN_ACCION, " ", "Motivo", AHORA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Resolucion(7L, null, "mod-1", "Motivo", AHORA))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rechazaUnaJustificacionDemasiadoLarga() {
        String larga = "a".repeat(Resolucion.LONGITUD_MAXIMA_JUSTIFICACION + 1);

        assertThatThrownBy(() -> new Resolucion(7L, Decision.SIN_ACCION, "mod-1", larga, AHORA))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
