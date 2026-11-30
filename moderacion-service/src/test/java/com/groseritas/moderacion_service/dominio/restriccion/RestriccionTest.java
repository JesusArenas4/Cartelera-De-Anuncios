package com.groseritas.moderacion_service.dominio.restriccion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class RestriccionTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");

    @Test
    void estaVigenteAntesDeSuFin() {
        Restriccion restriccion = new Restriccion("a-1", "Spam", AHORA.plusSeconds(1));

        assertThat(restriccion.vigenteEn(AHORA)).isTrue();
    }

    @Test
    void justoEnSuFinYaNoEstaVigente() {
        Restriccion restriccion = new Restriccion("a-1", "Spam", AHORA);

        assertThat(restriccion.vigenteEn(AHORA)).isFalse();
    }

    @Test
    void despuesDeSuFinVencioSola() {
        Restriccion restriccion = new Restriccion("a-1", "Spam", AHORA.minusSeconds(1));

        assertThat(restriccion.vigenteEn(AHORA)).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void exigeElAutor(String autorId) {
        assertThatThrownBy(() -> new Restriccion(autorId, "Spam", AHORA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void exigeUnMotivo(String motivo) {
        assertThatThrownBy(() -> new Restriccion("a-1", motivo, AHORA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exigeLaFechaDeFin() {
        assertThatThrownBy(() -> new Restriccion("a-1", "Spam", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void entreVariasVigentesGanaLaQueTerminaMasTarde() {
        Restriccion corta = new Restriccion("a-1", "Spam", AHORA.plusSeconds(60));
        Restriccion larga = new Restriccion("a-1", "Acoso", AHORA.plusSeconds(3600));
        Restriccion vencida = new Restriccion("a-1", "Antigua", AHORA.minusSeconds(1));

        assertThat(Restriccion.vigenteQueTerminaMasTarde(List.of(corta, vencida, larga), AHORA))
                .contains(larga);
    }

    @Test
    void siTodasVencieronNoHayVigente() {
        Restriccion vencida = new Restriccion("a-1", "Antigua", AHORA.minusSeconds(1));
        Restriccion terminaAhora = new Restriccion("a-1", "Justa", AHORA);

        assertThat(Restriccion.vigenteQueTerminaMasTarde(List.of(vencida, terminaAhora), AHORA)).isEmpty();
        assertThat(Restriccion.vigenteQueTerminaMasTarde(List.of(), AHORA)).isEmpty();
    }
}
