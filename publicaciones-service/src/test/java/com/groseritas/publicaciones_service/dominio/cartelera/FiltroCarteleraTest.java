package com.groseritas.publicaciones_service.dominio.cartelera;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

class FiltroCarteleraTest {

    private static final String AUTOR = "3f2b8c1e-7a4d-4e1b-9c55-0d8f6a2b1c3e";

    @Test
    @DisplayName("Sin parámetros no filtra nada")
    void sinFiltros() {
        FiltroCartelera filtro = FiltroCartelera.de(null, null);
        assertThat(filtro.categoria()).isEmpty();
        assertThat(filtro.autorId()).isEmpty();
    }

    @Test
    @DisplayName("Solo categoría, sin espacios alrededor")
    void soloCategoria() {
        FiltroCartelera filtro = FiltroCartelera.de("  Ventas ", null);
        assertThat(filtro.categoria()).contains("Ventas");
        assertThat(filtro.autorId()).isEmpty();
    }

    @Test
    @DisplayName("Solo autor")
    void soloAutor() {
        FiltroCartelera filtro = FiltroCartelera.de(null, AUTOR);
        assertThat(filtro.categoria()).isEmpty();
        assertThat(filtro.autorId()).contains(UUID.fromString(AUTOR));
    }

    @Test
    @DisplayName("Categoría y autor se combinan")
    void combinado() {
        FiltroCartelera filtro = FiltroCartelera.de("Ventas", AUTOR.toUpperCase());
        assertThat(filtro.categoria()).contains("Ventas");
        assertThat(filtro.autorId()).contains(UUID.fromString(AUTOR));
    }

    @Test
    @DisplayName("Una categoría en el límite de largo es válida; una más larga no")
    void largoDeCategoria() {
        String limite = "a".repeat(FiltroCartelera.LARGO_MAXIMO_CATEGORIA);
        assertThat(FiltroCartelera.de(limite, null).categoria()).contains(limite);
        assertThatThrownBy(() -> FiltroCartelera.de(limite + "a", null))
                .isInstanceOf(FiltroInvalidoException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @DisplayName("Una categoría vacía es inválida")
    void categoriaVacia(String categoria) {
        assertThatThrownBy(() -> FiltroCartelera.de(categoria, null))
                .isInstanceOfSatisfying(FiltroInvalidoException.class,
                        e -> assertThat(e.tipo()).isEqualTo(ErrorDominio.Tipo.DATO_INVALIDO));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "pepe", "1-1-1-1-1", "' OR 1=1 --"})
    @DisplayName("Un autor que no es un UUID completo es inválido")
    void autorInvalido(String autor) {
        assertThatThrownBy(() -> FiltroCartelera.de(null, autor))
                .isInstanceOf(FiltroInvalidoException.class);
    }
}
