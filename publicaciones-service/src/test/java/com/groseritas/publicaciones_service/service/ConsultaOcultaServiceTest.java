package com.groseritas.publicaciones_service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.dto.PublicacionResponse;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;

/** HU-21: el moderador recibe la publicación oculta; si no existe o no está oculta, 404. */
class ConsultaOcultaServiceTest {

    private final PublicacionRepository repositorio = mock(PublicacionRepository.class);
    private final ConsultaOcultaService servicio = new ConsultaOcultaService(repositorio);

    @Test
    void entregaLaPublicacionOculta() {
        Publicacion oculta = Publicacion.crear("Retirada", "Texto retirado", Categoria.GENERAL, UUID.randomUUID());
        oculta.ocultar();
        when(repositorio.findByIdAndEstado(7L, EstadoPublicacion.OCULTA)).thenReturn(Optional.of(oculta));

        PublicacionResponse respuesta = servicio.oculta(7L);

        assertThat(respuesta.titulo()).isEqualTo("Retirada");
        assertThat(respuesta.cuerpo()).isEqualTo("Texto retirado");
        assertThat(respuesta.estado()).isEqualTo("OCULTA");
    }

    @Test
    void siNoExisteONoEstaOcultaResponde404() {
        when(repositorio.findByIdAndEstado(7L, EstadoPublicacion.OCULTA)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.oculta(7L)).isInstanceOf(PublicacionNoEncontradaException.class);
    }

    @Test
    void nuncaBuscaEntreLasVisibles() {
        when(repositorio.findByIdAndEstado(7L, EstadoPublicacion.OCULTA)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.oculta(7L)).isInstanceOf(PublicacionNoEncontradaException.class);
        verify(repositorio, never()).findByIdAndEstado(7L, EstadoPublicacion.VISIBLE);
        verify(repositorio, never()).findById(7L);
    }
}
