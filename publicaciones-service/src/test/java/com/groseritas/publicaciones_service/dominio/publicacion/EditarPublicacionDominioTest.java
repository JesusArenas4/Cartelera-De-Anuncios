package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EditarPublicacionDominioTest {

    @Test
    @DisplayName("editar actualiza título, cuerpo y categoría normalizando espacios")
    void editaCamposCorrectamente() {
        UUID autor = UUID.randomUUID();
        Publicacion pub = Publicacion.crear("Original", "Texto", Categoria.GENERAL, autor);

        pub.editar("  Corregido  ", "  Texto nuevo  ", Categoria.SERVICIOS);

        assertThat(pub.getTitulo()).isEqualTo("Corregido");
        assertThat(pub.getCuerpo()).isEqualTo("Texto nuevo");
        assertThat(pub.getCategoria()).isEqualTo(Categoria.SERVICIOS);
        assertThat(pub.perteneceA(autor)).isTrue();
        assertThat(pub.perteneceA(UUID.randomUUID())).isFalse();
        assertThat(pub.perteneceA(null)).isFalse();
    }

    @Test
    @DisplayName("editar rechaza título o cuerpo en blanco y categoría nula")
    void rechazaDatosInvalidosEnEdicion() {
        Publicacion pub = Publicacion.crear("Original", "Texto", Categoria.GENERAL, UUID.randomUUID());

        assertThatThrownBy(() -> pub.editar(" ", "Cuerpo", Categoria.GENERAL))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> pub.editar("Título", "", Categoria.GENERAL))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> pub.editar("Título", "Cuerpo", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Excepciones de dominio exponen los tipos NO_ENCONTRADO y PROHIBIDO")
    void excepcionesExponenTiposCorrectos() {
        var noEncontrada = new PublicacionNoEncontradaException(12L);
        var noPropietario = new NoEsPropietarioException(12L);

        assertThat(noEncontrada.tipo()).isEqualTo(ErrorDominio.Tipo.NO_ENCONTRADO);
        assertThat(noEncontrada.getMessage()).contains("12");
        assertThat(noPropietario.tipo()).isEqualTo(ErrorDominio.Tipo.PROHIBIDO);
        assertThat(noPropietario.getMessage()).contains("12");
    }
}