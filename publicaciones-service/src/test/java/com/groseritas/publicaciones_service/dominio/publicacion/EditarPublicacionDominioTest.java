package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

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
    @DisplayName("No encontrada es NO_ENCONTRADO; no ser el dueño es un rechazo de la cadena de seguridad (403)")
    void excepcionesExponenTiposCorrectos() {
        var noEncontrada = new PublicacionNoEncontradaException(12L);
        var noPropietario = new NoEsPropietarioException(12L);

        assertThat(noEncontrada.tipo()).isEqualTo(ErrorDominio.Tipo.NO_ENCONTRADO);
        assertThat(noEncontrada.getMessage()).contains("12");
        // Lo atiende RespuestasSeguridad: 403 genérico y queda en el registro de rechazos (CACM-51).
        assertThat(noPropietario).isInstanceOf(AccessDeniedException.class);
        assertThat(noPropietario.getMessage()).contains("12");
    }
}