package com.groseritas.moderacion_service.dominio.caso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.groseritas.moderacion_service.dominio.marcado.Coincidencia;

class EvidenciaTest {

    @Test
    void copiaTodoDeLaCoincidencia() {
        Evidencia evidencia = Evidencia.de(new Coincidencia("R-001", "estafa", "fraude", 4, 10));

        assertThat(evidencia).isEqualTo(new Evidencia("R-001", "estafa", "fraude", 4, 10));
    }

    @Test
    void exigeLaRegla() {
        assertThatThrownBy(() -> new Evidencia(" ", "estafa", "fraude", 0, 6))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exigeElTermino() {
        assertThatThrownBy(() -> new Evidencia("R-001", null, "fraude", 0, 6))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rechazaPosicionesNegativasOVacias() {
        assertThatThrownBy(() -> new Evidencia("R-001", "estafa", "fraude", -1, 5))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Evidencia("R-001", "estafa", "fraude", 5, 5))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
