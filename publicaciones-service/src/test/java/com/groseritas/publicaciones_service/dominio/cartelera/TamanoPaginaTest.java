package com.groseritas.publicaciones_service.dominio.cartelera;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TamanoPaginaTest {

    @Test
    void sinValorEsDeVeinte() {
        assertThat(TamanoPagina.de(null).valor()).isEqualTo(20);
    }

    @ParameterizedTest
    @ValueSource(ints = { 1, 20, 50 })
    void aceptaDeUnoACincuenta(int valor) {
        assertThat(TamanoPagina.de(valor).valor()).isEqualTo(valor);
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, -1, 51, 10_000 })
    void rechazaLoDemas(int valor) {
        assertThatThrownBy(() -> TamanoPagina.de(valor)).isInstanceOf(FiltroInvalidoException.class);
    }
}
