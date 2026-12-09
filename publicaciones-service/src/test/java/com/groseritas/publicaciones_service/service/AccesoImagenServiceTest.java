package com.groseritas.publicaciones_service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.ImagenNoEncontradaException;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;
import com.groseritas.publicaciones_service.service.AlmacenImagenesService.ImagenAlmacenada;

/** HU-10: qué imagen se entrega y cuándo se responde 404 sin decir por qué. */
@ExtendWith(MockitoExtension.class)
class AccesoImagenServiceTest {

    private static final long ID = 7L;
    private static final List<String> CLAVES = List.of("publicaciones/a.jpg", "publicaciones/b.png");

    @Mock
    private PublicacionRepository publicaciones;

    @Mock
    private AlmacenImagenesService almacen;

    private AccesoImagenService servicio;

    @BeforeEach
    void preparar() {
        servicio = new AccesoImagenService(publicaciones, almacen);
    }

    @Test
    void entregaLaImagenDeLaPosicionPedidaEnElOrdenEnQueSeAdjuntaron() {
        conPublicacionVisible(CLAVES);
        ImagenAlmacenada png = new ImagenAlmacenada(new byte[] { 1, 2, 3 }, "image/png");
        when(almacen.leer("publicaciones/b.png")).thenReturn(Optional.of(png));

        assertThat(servicio.imagen(ID, 1)).isSameAs(png);
    }

    @Test
    void unaPublicacionOcultaOInexistenteNoSirveSusImagenesNiTocaElAlmacenamiento() {
        // El repositorio solo busca VISIBLE: una oculta y una que no existe llegan igual, vacías.
        when(publicaciones.findByIdAndEstado(ID, EstadoPublicacion.VISIBLE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.imagen(ID, 0))
                .isInstanceOf(ImagenNoEncontradaException.class)
                .hasMessage("La imagen no existe");
        verify(almacen, never()).leer(anyString());
    }

    @ParameterizedTest
    @ValueSource(ints = { -1, 2, 3 })
    void unaPosicionSinImagenResponde404SinTocarElAlmacenamiento(int indice) {
        conPublicacionVisible(CLAVES);

        assertThatThrownBy(() -> servicio.imagen(ID, indice)).isInstanceOf(ImagenNoEncontradaException.class);
        verify(almacen, never()).leer(anyString());
    }

    @Test
    void unaPublicacionSinImagenesResponde404() {
        conPublicacionVisible(List.of());

        assertThatThrownBy(() -> servicio.imagen(ID, 0)).isInstanceOf(ImagenNoEncontradaException.class);
    }

    @Test
    void siElObjetoYaNoEstaEnElAlmacenamientoResponde404ConElMismoMensaje() {
        conPublicacionVisible(CLAVES);
        when(almacen.leer("publicaciones/a.jpg")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.imagen(ID, 0))
                .isInstanceOf(ImagenNoEncontradaException.class)
                .hasMessage("La imagen no existe");
    }

    private void conPublicacionVisible(List<String> claves) {
        Publicacion publicacion = Publicacion.crear("Bicicleta", "De ruta", Categoria.GENERAL, UUID.randomUUID(), claves);
        when(publicaciones.findByIdAndEstado(ID, EstadoPublicacion.VISIBLE)).thenReturn(Optional.of(publicacion));
    }
}
