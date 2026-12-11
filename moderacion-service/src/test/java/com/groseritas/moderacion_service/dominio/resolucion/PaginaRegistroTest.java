package com.groseritas.moderacion_service.dominio.resolucion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PaginaRegistroTest {

    @Test
    void sinParametrosEsLaPrimeraPaginaDeVeinte() {
        assertThat(PaginaRegistro.de(null, null)).isEqualTo(new PaginaRegistro(0, 20));
    }

    @Test
    void aceptaLosLimites() {
        assertThat(PaginaRegistro.de(3, 1)).isEqualTo(new PaginaRegistro(3, 1));
        assertThat(PaginaRegistro.de(0, PaginaRegistro.TAMANO_MAXIMO).tamano()).isEqualTo(50);
    }

    @ParameterizedTest(name = "página {0}, tamaño {1}")
    @CsvSource({ "-1,20", "0,0", "0,-5", "0,51" })
    void rechazaPaginaNegativaOTamanoFueraDeRango(int numero, int tamano) {
        assertThatThrownBy(() -> PaginaRegistro.de(numero, tamano))
                .isInstanceOf(ParametroPaginaInvalidoException.class);
    }
}
