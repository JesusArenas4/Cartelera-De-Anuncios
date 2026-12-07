package com.groseritas.publicaciones_service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;

import com.groseritas.publicaciones_service.dominio.cartelera.Cursor;
import com.groseritas.publicaciones_service.dominio.cartelera.CursorInvalidoException;
import com.groseritas.publicaciones_service.dominio.comentario.Comentario;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.repository.ComentarioRepository;

class ConsultaComentariosServiceTest {

    private ComentarioRepository repositorio;
    private ConsultaPublicacionService publicaciones;
    private ConsultaComentariosService servicio;

    @BeforeEach
    void preparar() {
        repositorio = mock(ComentarioRepository.class);
        publicaciones = mock(ConsultaPublicacionService.class);
        servicio = new ConsultaComentariosService(repositorio, publicaciones);
    }

    @Test
    void sinCursorPideLosPrimerosConUnoDeMas() {
        when(repositorio.primeros(7L, Limit.of(21))).thenReturn(List.of());

        var pagina = servicio.listar(7, null, null);

        verify(publicaciones).exigirVisible(7);
        assertThat(pagina.elementos()).isEmpty();
        assertThat(pagina.siguienteCursor()).isNull();
    }

    @Test
    void conCursorPideLosPosterioresAlUltimoEntregado() {
        LocalDateTime fecha = LocalDateTime.of(2026, 12, 1, 9, 0);
        when(repositorio.posteriores(eq(7L), eq(fecha), eq(30L), any())).thenReturn(List.of());

        servicio.listar(7, new Cursor(fecha, 30).codificar(), 10);

        verify(repositorio).posteriores(7L, fecha, 30L, Limit.of(11));
    }

    @Test
    void siHayMasDevuelveElTamanoPedidoYUnCursorAlUltimo() {
        List<Comentario> once = comentarios(11);
        when(repositorio.primeros(anyLong(), any())).thenReturn(once);

        var pagina = servicio.listar(7, null, 10);

        assertThat(pagina.elementos()).hasSize(10);
        Comentario ultimo = once.get(9);
        assertThat(Cursor.decodificar(pagina.siguienteCursor()))
                .isEqualTo(new Cursor(ultimo.getFechaCreacion(), ultimo.getId()));
    }

    @Test
    void enUnaPublicacionOcultaOInexistenteNoConsultaComentarios() {
        doThrow(new PublicacionNoEncontradaException()).when(publicaciones).exigirVisible(7);

        assertThatThrownBy(() -> servicio.listar(7, null, null)).isInstanceOf(PublicacionNoEncontradaException.class);
        verifyNoInteractions(repositorio);
    }

    @Test
    void unCursorInvalidoNoLlegaANingunLado() {
        assertThatThrownBy(() -> servicio.listar(7, "basura", null)).isInstanceOf(CursorInvalidoException.class);
        verifyNoInteractions(repositorio, publicaciones);
    }

    private static List<Comentario> comentarios(int cuantos) {
        LocalDateTime base = LocalDateTime.of(2026, 12, 1, 9, 0);
        return IntStream.range(0, cuantos).mapToObj(i -> {
            Comentario c = mock(Comentario.class);
            when(c.getId()).thenReturn((long) i + 1);
            when(c.getPublicacionId()).thenReturn(7L);
            when(c.getAutorId()).thenReturn(UUID.randomUUID());
            when(c.getTexto()).thenReturn("Comentario " + i);
            when(c.getFechaCreacion()).thenReturn(base.plusMinutes(i));
            return c;
        }).toList();
    }
}
