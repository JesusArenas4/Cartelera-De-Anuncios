package com.groseritas.moderacion_service.dominio.caso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PaginaColaTest {

    @Test
    void sinParametrosEsLaPrimeraPaginaDeVeinte() {
        assertThat(PaginaCola.de(null, null)).isEqualTo(new PaginaCola(0, PaginaCola.TAMANO_POR_DEFECTO));
    }

    @Test
    void aceptaLosLimites() {
        assertThat(PaginaCola.de(3, 1).tamano()).isEqualTo(1);
        assertThat(PaginaCola.de(0, PaginaCola.TAMANO_MAXIMO).tamano()).isEqualTo(PaginaCola.TAMANO_MAXIMO);
    }

    @Test
    void paginaNegativaEsUnFiltroInvalido() {
        assertThatThrownBy(() -> PaginaCola.de(-1, null)).isInstanceOf(FiltroCasoInvalidoException.class);
    }

    @Test
    void tamanoFueraDeRangoEsUnFiltroInvalido() {
        assertThatThrownBy(() -> PaginaCola.de(0, 0)).isInstanceOf(FiltroCasoInvalidoException.class);
        assertThatThrownBy(() -> PaginaCola.de(0, PaginaCola.TAMANO_MAXIMO + 1))
                .isInstanceOf(FiltroCasoInvalidoException.class)
                .hasMessageContaining("entre 1 y 50");
    }
}
