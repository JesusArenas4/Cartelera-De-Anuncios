package com.groseritas.publicaciones_service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;

class ConsultaPublicacionServiceTest {

    private PublicacionRepository repositorio;
    private ConsultaPublicacionService servicio;

    @BeforeEach
    void preparar() {
        repositorio = mock(PublicacionRepository.class);
        servicio = new ConsultaPublicacionService(repositorio);
    }

    @Test
    void entregaElDetalleCompletoDeUnaVisible() {
        UUID autor = UUID.randomUUID();
        Publicacion visible = Publicacion.crear("Vendo bicicleta", "Rodado 26, poco uso", Categoria.COMPRA_VENTA, autor);
        when(repositorio.findByIdAndEstado(7L, EstadoPublicacion.VISIBLE)).thenReturn(Optional.of(visible));

        var detalle = servicio.detalle(7);

        assertThat(detalle.titulo()).isEqualTo("Vendo bicicleta");
        assertThat(detalle.cuerpo()).isEqualTo("Rodado 26, poco uso");
        assertThat(detalle.autorId()).isEqualTo(autor);
    }

    @Test
    void unaQueNoEsVisibleONoExisteEsNoEncontrada() {
        when(repositorio.findByIdAndEstado(7L, EstadoPublicacion.VISIBLE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.detalle(7)).isInstanceOf(PublicacionNoEncontradaException.class)
                .hasMessage("La publicación no existe");
    }

    @Test
    void exigirVisibleSoloPasaConUnaVisible() {
        when(repositorio.existsByIdAndEstado(7L, EstadoPublicacion.VISIBLE)).thenReturn(true);

        assertThatCode(() -> servicio.exigirVisible(7)).doesNotThrowAnyException();
        assertThatThrownBy(() -> servicio.exigirVisible(8)).isInstanceOf(PublicacionNoEncontradaException.class);
    }
}
