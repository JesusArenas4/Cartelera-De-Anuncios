package com.groseritas.publicaciones_service.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;

class OcultarPublicacionTest {

    private final PublicacionRepository publicaciones = mock(PublicacionRepository.class);
    private final OcultarPublicacion ocultar = new OcultarPublicacion(publicaciones);
    private final Publicacion publicacion =
            Publicacion.crear("Bicicleta", "Casi nueva", Categoria.COMPRA_VENTA, UUID.randomUUID());

    @Test
    @DisplayName("Oculta una publicación visible sin borrarla")
    void ocultaSinBorrar() {
        when(publicaciones.findById(7L)).thenReturn(Optional.of(publicacion));

        assertThat(ocultar.ocultar(7L)).isEqualTo(OcultarPublicacion.Resultado.OCULTADA);

        assertThat(publicacion.getEstado()).isEqualTo(EstadoPublicacion.OCULTA);
        verify(publicaciones, never()).delete(publicacion);
        verify(publicaciones, never()).deleteById(7L);
    }

    @Test
    @DisplayName("Ocultarla otra vez avisa que ya lo estaba y la deja igual")
    void ocultarDosVecesNoCambiaNada() {
        when(publicaciones.findById(7L)).thenReturn(Optional.of(publicacion));
        ocultar.ocultar(7L);

        assertThat(ocultar.ocultar(7L)).isEqualTo(OcultarPublicacion.Resultado.YA_ESTABA_OCULTA);
        assertThat(publicacion.getEstado()).isEqualTo(EstadoPublicacion.OCULTA);
    }

    @Test
    @DisplayName("Una publicación inexistente lanza PublicacionNoEncontradaException")
    void publicacionInexistente() {
        when(publicaciones.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ocultar.ocultar(99L))
                .isInstanceOf(PublicacionNoEncontradaException.class)
                .hasMessageContaining("99");
    }
}
