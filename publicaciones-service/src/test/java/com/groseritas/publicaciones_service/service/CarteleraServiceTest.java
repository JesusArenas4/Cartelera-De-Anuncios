package com.groseritas.publicaciones_service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.groseritas.publicaciones_service.dominio.cartelera.Cursor;
import com.groseritas.publicaciones_service.dominio.cartelera.CursorInvalidoException;
import com.groseritas.publicaciones_service.dominio.cartelera.FiltroInvalidoException;
import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.CategoriaInexistenteException;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dto.PaginaResponse;
import com.groseritas.publicaciones_service.dto.PublicacionResumenResponse;
import com.groseritas.publicaciones_service.repository.CarteleraRepository;

class CarteleraServiceTest {

    private CarteleraRepository repositorio;
    private CarteleraService servicio;

    @BeforeEach
    void preparar() {
        repositorio = mock(CarteleraRepository.class);
        servicio = new CarteleraService(repositorio);
    }

    @Test
    void pideUnaDeMasParaSaberSiHayOtraPagina() {
        when(repositorio.pagina(any(), any(), any(), anyInt())).thenReturn(List.of());

        servicio.listar(null, null, null, 20);

        verify(repositorio).pagina(Optional.empty(), Optional.empty(), Optional.empty(), 21);
    }

    @Test
    void siLlegaLaDeMasEntregaElTamanoPedidoYUnCursorALaUltima() {
        List<Publicacion> veintiUna = publicaciones(21);
        when(repositorio.pagina(any(), any(), any(), eq(21))).thenReturn(veintiUna);

        PaginaResponse<PublicacionResumenResponse> pagina = servicio.listar(null, null, null, 20);

        assertThat(pagina.elementos()).hasSize(20);
        Publicacion ultima = veintiUna.get(19);
        assertThat(Cursor.decodificar(pagina.siguienteCursor()))
                .isEqualTo(new Cursor(ultima.getFechaCreacion(), ultima.getId()));
    }

    @Test
    void enLaUltimaPaginaNoHayCursor() {
        List<Publicacion> cinco = publicaciones(5);
        when(repositorio.pagina(any(), any(), any(), anyInt())).thenReturn(cinco);

        PaginaResponse<PublicacionResumenResponse> pagina = servicio.listar(null, null, null, 20);

        assertThat(pagina.elementos()).hasSize(5);
        assertThat(pagina.siguienteCursor()).isNull();
    }

    @Test
    void sinTamanoUsaVeinte() {
        when(repositorio.pagina(any(), any(), any(), anyInt())).thenReturn(List.of());

        servicio.listar(null, null, null, null);

        verify(repositorio).pagina(any(), any(), any(), eq(21));
    }

    @Test
    void pasaElCursorDecodificadoYLosFiltros() {
        Cursor cursor = new Cursor(LocalDateTime.of(2026, 12, 1, 8, 0), 99);
        UUID autor = UUID.randomUUID();
        when(repositorio.pagina(any(), any(), any(), anyInt())).thenReturn(List.of());

        servicio.listar(" eventos ", autor.toString(), cursor.codificar(), 10);

        verify(repositorio).pagina(Optional.of(Categoria.EVENTOS), Optional.of(autor), Optional.of(cursor), 11);
    }

    @Test
    void unCursorInvalidoNoLlegaAlRepositorio() {
        assertThatThrownBy(() -> servicio.listar(null, null, "basura", null))
                .isInstanceOf(CursorInvalidoException.class);
        verifyNoInteractions(repositorio);
    }

    @Test
    void unaCategoriaQueNoExisteNoLlegaAlRepositorio() {
        assertThatThrownBy(() -> servicio.listar("DEPORTES", null, null, null))
                .isInstanceOf(CategoriaInexistenteException.class);
        verifyNoInteractions(repositorio);
    }

    @Test
    void unTamanoFueraDeRangoNoLlegaAlRepositorio() {
        assertThatThrownBy(() -> servicio.listar(null, null, null, 500))
                .isInstanceOf(FiltroInvalidoException.class);
        verifyNoInteractions(repositorio);
    }

    /** Publicaciones con id y fecha decrecientes, como las devolvería el repositorio. */
    private static List<Publicacion> publicaciones(int cuantas) {
        LocalDateTime base = LocalDateTime.of(2026, 12, 3, 12, 0);
        return IntStream.range(0, cuantas)
                .mapToObj(i -> {
                    Publicacion p = mock(Publicacion.class);
                    when(p.getId()).thenReturn((long) (cuantas - i));
                    when(p.getTitulo()).thenReturn("Anuncio " + i);
                    when(p.getCategoria()).thenReturn(Categoria.GENERAL);
                    when(p.getAutorId()).thenReturn(UUID.randomUUID());
                    when(p.getFechaCreacion()).thenReturn(base.minusMinutes(i));
                    return p;
                })
                .toList();
    }
}
