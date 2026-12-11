package com.groseritas.publicaciones_service.dominio.publicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Borrado lógico de una publicación (HU-18, RF-09). */
class PublicacionOcultaTest {

    private final UUID autor = UUID.randomUUID();
    private final Publicacion publicacion =
            Publicacion.crear("Bicicleta", "Casi nueva", Categoria.COMPRA_VENTA, autor, List.of("foto.jpg"));

    @Test
    @DisplayName("Ocultar una publicación visible la deja OCULTA")
    void ocultarUnaVisible() {
        assertThat(publicacion.ocultar()).isTrue();

        assertThat(publicacion.getEstado()).isEqualTo(EstadoPublicacion.OCULTA);
    }

    @Test
    @DisplayName("Ocultar dos veces la misma publicación no cambia el resultado")
    void ocultarEsIdempotente() {
        publicacion.ocultar();

        assertThat(publicacion.ocultar()).isFalse();
        assertThat(publicacion.getEstado()).isEqualTo(EstadoPublicacion.OCULTA);
    }

    @Test
    @DisplayName("Una publicación oculta conserva su contenido, su autor y sus imágenes")
    void ocultarNoBorraNada() {
        publicacion.ocultar();

        assertThat(publicacion.getTitulo()).isEqualTo("Bicicleta");
        assertThat(publicacion.getCuerpo()).isEqualTo("Casi nueva");
        assertThat(publicacion.getAutorId()).isEqualTo(autor);
        assertThat(publicacion.getClavesImagenes()).containsExactly("foto.jpg");
    }

    @Test
    @DisplayName("Una publicación oculta no se puede editar: para su autor ya no existe")
    void unaOcultaNoSeEdita() {
        publicacion.ocultar();

        assertThatThrownBy(() -> publicacion.editar("Otro título", "Otro cuerpo", Categoria.GENERAL))
                .isInstanceOf(PublicacionNoEncontradaException.class);
        assertThat(publicacion.getTitulo()).isEqualTo("Bicicleta");
    }
}
