package com.groseritas.publicaciones_service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.groseritas.publicaciones_service.dominio.comentario.Comentario;
import com.groseritas.publicaciones_service.dominio.comentario.ComentarioVacioException;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.repository.ComentarioRepository;

class ComentarioServiceTest {

    private ComentarioRepository repositorio;
    private ConsultaPublicacionService publicaciones;
    private ComentarioService servicio;

    @BeforeEach
    void preparar() {
        repositorio = mock(ComentarioRepository.class);
        publicaciones = mock(ConsultaPublicacionService.class);
        servicio = new ComentarioService(repositorio, publicaciones);
    }

    @Test
    void guardaElComentarioConElAutorDelToken() {
        UUID autor = UUID.randomUUID();
        when(repositorio.save(any(Comentario.class))).thenAnswer(inv -> inv.getArgument(0));

        var creado = servicio.comentar(7, "¿Sigue disponible?", autor);

        verify(publicaciones).exigirVisible(7);
        assertThat(creado.autorId()).isEqualTo(autor);
        assertThat(creado.publicacionId()).isEqualTo(7);
        assertThat(creado.texto()).isEqualTo("¿Sigue disponible?");
    }

    @Test
    void enUnaPublicacionOcultaOInexistenteNoGuarda() {
        doThrow(new PublicacionNoEncontradaException()).when(publicaciones).exigirVisible(7);

        assertThatThrownBy(() -> servicio.comentar(7, "Hola", UUID.randomUUID()))
                .isInstanceOf(PublicacionNoEncontradaException.class);
        verify(repositorio, never()).save(any());
    }

    @Test
    void unComentarioVacioNiSiquieraConsultaLaPublicacion() {
        assertThatThrownBy(() -> servicio.comentar(7, "  ", UUID.randomUUID()))
                .isInstanceOf(ComentarioVacioException.class);
        verifyNoInteractions(publicaciones, repositorio);
    }
}
