package com.groseritas.moderacion_service.dominio.resolucion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.groseritas.moderacion_service.dominio.caso.CasoYaResueltoException;
import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;

/** Las reglas de la resolución valen para cada decisión posible (HU-17, HU-18): un caso por cada una. */
class DecisionTest {

    private static final Instant AHORA = Instant.parse("2026-12-10T15:00:00Z");

    @ParameterizedTest(name = "un caso pendiente se puede resolver con {0}")
    @EnumSource(Decision.class)
    void unCasoPendienteAdmiteCadaDecision(Decision decision) {
        Resolucion resolucion = Resolucion.sobre(7L, EstadoCaso.PENDIENTE, decision, "mod-1", "Motivo", AHORA);

        assertThat(resolucion).isEqualTo(new Resolucion(7L, decision, "mod-1", "Motivo", AHORA));
    }

    @ParameterizedTest(name = "{0} sin justificación se rechaza")
    @EnumSource(Decision.class)
    void cadaDecisionExigeJustificacion(Decision decision) {
        assertThatThrownBy(() -> Resolucion.sobre(7L, EstadoCaso.PENDIENTE, decision, "mod-1", " ", AHORA))
                .isInstanceOf(JustificacionVaciaException.class);
    }

    @ParameterizedTest(name = "un caso ya resuelto no admite {0}")
    @EnumSource(Decision.class)
    void unCasoResueltoNoAdmiteNingunaDecision(Decision decision) {
        assertThatThrownBy(() -> Resolucion.sobre(7L, EstadoCaso.RESUELTO, decision, "mod-1", "Motivo", AHORA))
                .isInstanceOf(CasoYaResueltoException.class);
    }
}
