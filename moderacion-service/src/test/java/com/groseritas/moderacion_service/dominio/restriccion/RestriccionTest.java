package com.groseritas.moderacion_service.dominio.restriccion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class RestriccionTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");

    @Test
    @DisplayName("Una restricción está vigente un segundo antes de su fin")
    void estaVigenteAntesDeSuFin() {
        Restriccion restriccion = new Restriccion("a-1", "Spam", AHORA.plusSeconds(1));

        assertThat(restriccion.vigenteEn(AHORA)).isTrue();
    }

    @Test
    @DisplayName("Una restricción ya no está vigente en el instante exacto de su fin")
    void justoEnSuFinYaNoEstaVigente() {
        Restriccion restriccion = new Restriccion("a-1", "Spam", AHORA);

        assertThat(restriccion.vigenteEn(AHORA)).isFalse();
    }

    @Test
    @DisplayName("Una restricción vence sola después de su fin")
    void despuesDeSuFinVencioSola() {
        Restriccion restriccion = new Restriccion("a-1", "Spam", AHORA.minusSeconds(1));

        assertThat(restriccion.vigenteEn(AHORA)).isFalse();
    }

    @ParameterizedTest(name = "una restricción sin autor no se puede crear: [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void exigeElAutor(String autorId) {
        assertThatThrownBy(() -> new Restriccion(autorId, "Spam", AHORA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "una restricción sin motivo no se puede crear: [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void exigeUnMotivo(String motivo) {
        assertThatThrownBy(() -> new Restriccion("a-1", motivo, AHORA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Una restricción exige fecha de fin")
    void exigeLaFechaDeFin() {
        assertThatThrownBy(() -> new Restriccion("a-1", "Spam", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Entre varias restricciones vigentes gana la que termina más tarde")
    void entreVariasVigentesGanaLaQueTerminaMasTarde() {
        Restriccion corta = new Restriccion("a-1", "Spam", AHORA.plusSeconds(60));
        Restriccion larga = new Restriccion("a-1", "Acoso", AHORA.plusSeconds(3600));
        Restriccion vencida = new Restriccion("a-1", "Antigua", AHORA.minusSeconds(1));

        assertThat(Restriccion.vigenteQueTerminaMasTarde(List.of(corta, vencida, larga), AHORA))
                .contains(larga);
    }

    @Test
    @DisplayName("Si todas las restricciones vencieron, ninguna está vigente")
    void siTodasVencieronNoHayVigente() {
        Restriccion vencida = new Restriccion("a-1", "Antigua", AHORA.minusSeconds(1));
        Restriccion terminaAhora = new Restriccion("a-1", "Justa", AHORA);

        assertThat(Restriccion.vigenteQueTerminaMasTarde(List.of(vencida, terminaAhora), AHORA)).isEmpty();
        assertThat(Restriccion.vigenteQueTerminaMasTarde(List.of(), AHORA)).isEmpty();
    }
}
