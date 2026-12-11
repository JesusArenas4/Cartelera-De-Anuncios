package com.groseritas.moderacion_service.dominio.caso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PaginaColaTest {

    @Test
    @DisplayName("Sin parámetros, la cola muestra la primera página de 20 casos")
    void sinParametrosEsLaPrimeraPaginaDeVeinte() {
        assertThat(PaginaCola.de(null, null)).isEqualTo(new PaginaCola(0, PaginaCola.TAMANO_POR_DEFECTO));
    }

    @Test
    @DisplayName("La cola acepta páginas de 1 y de 50 casos")
    void aceptaLosLimites() {
        assertThat(PaginaCola.de(3, 1).tamano()).isEqualTo(1);
        assertThat(PaginaCola.de(0, PaginaCola.TAMANO_MAXIMO).tamano()).isEqualTo(PaginaCola.TAMANO_MAXIMO);
    }

    @Test
    @DisplayName("Una página negativa de la cola es un filtro inválido")
    void paginaNegativaEsUnFiltroInvalido() {
        assertThatThrownBy(() -> PaginaCola.de(-1, null)).isInstanceOf(FiltroCasoInvalidoException.class);
    }

    @Test
    @DisplayName("Una página de 0 o de 51 casos es un filtro inválido")
    void tamanoFueraDeRangoEsUnFiltroInvalido() {
        assertThatThrownBy(() -> PaginaCola.de(0, 0)).isInstanceOf(FiltroCasoInvalidoException.class);
        assertThatThrownBy(() -> PaginaCola.de(0, PaginaCola.TAMANO_MAXIMO + 1))
                .isInstanceOf(FiltroCasoInvalidoException.class)
                .hasMessageContaining("entre 1 y 50");
    }
}
