package com.groseritas.publicaciones_service.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.NoEsPropietarioException;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.repository.IntervencionModeradorRepository;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;

class EliminarPublicacionServiceTest {

    private final PublicacionRepository repositorio = mock(PublicacionRepository.class);
    private final EliminarPublicacionService servicio = new EliminarPublicacionService(
            repositorio, new IntervencionModeradorService(mock(IntervencionModeradorRepository.class)));

    private final UUID autor = UUID.randomUUID();
    private final Publicacion publicacion = Publicacion.crear("Bicicleta", "Poco uso", Categoria.COMPRA_VENTA, autor);

    @Test
    void elAutorBorraSuPublicacion() {
        when(repositorio.findByIdAndEstado(7L, EstadoPublicacion.VISIBLE)).thenReturn(Optional.of(publicacion));

        servicio.eliminar(7L, autor.toString(), false, null);

        verify(repositorio).delete(publicacion);
    }

    @Test
    void otroUsuarioNoPuedeBorrarla() {
        when(repositorio.findByIdAndEstado(7L, EstadoPublicacion.VISIBLE)).thenReturn(Optional.of(publicacion));

        assertThatThrownBy(() -> servicio.eliminar(7L, UUID.randomUUID().toString(), false, null))
                .isInstanceOf(NoEsPropietarioException.class);
        verify(repositorio, never()).delete(any());
    }

    @Test
    void siNoExisteOEstaOcultaResponde404SinBorrar() {
        when(repositorio.findByIdAndEstado(7L, EstadoPublicacion.VISIBLE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.eliminar(7L, autor.toString(), false, null))
                .isInstanceOf(PublicacionNoEncontradaException.class);
        verify(repositorio, never()).delete(any());
    }
}
