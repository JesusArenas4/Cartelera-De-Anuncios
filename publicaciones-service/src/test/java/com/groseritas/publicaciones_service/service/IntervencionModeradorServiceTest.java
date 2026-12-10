package com.groseritas.publicaciones_service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import com.groseritas.publicaciones_service.dominio.intervencion.AccionModerador;
import com.groseritas.publicaciones_service.dominio.intervencion.IntervencionModerador;
import com.groseritas.publicaciones_service.dominio.intervencion.JustificacionDemasiadoLargaException;
import com.groseritas.publicaciones_service.dominio.intervencion.JustificacionVaciaException;
import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.NoEsPropietarioException;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.repository.IntervencionModeradorRepository;

/** HU-22: el dueño pasa sin rastro, el moderador con justificación y registro, el resto 403. */
class IntervencionModeradorServiceTest {

    private final IntervencionModeradorRepository repositorio = mock(IntervencionModeradorRepository.class);
    private final IntervencionModeradorService servicio = new IntervencionModeradorService(repositorio);

    private final UUID autor = UUID.randomUUID();
    private final String moderador = UUID.randomUUID().toString();
    private final Publicacion publicacion = publicacionConId(7L);

    @Test
    void elDuenoPuedeSinJustificacionYNoQuedaRegistro() {
        servicio.exigirPermiso(publicacion, autor.toString(), false, AccionModerador.EDITAR, null);

        verify(repositorio, never()).save(any());
    }

    @Test
    void unModeradorSobreLoPropioNoNecesitaJustificar() {
        servicio.exigirPermiso(publicacion, autor.toString(), true, AccionModerador.ELIMINAR, " ");

        verify(repositorio, never()).save(any());
    }

    @Test
    void otroAutorRecibeAccesoDenegadoAunqueJustifique() {
        assertThatThrownBy(() -> servicio.exigirPermiso(
                publicacion, UUID.randomUUID().toString(), false, AccionModerador.EDITAR, "Porque sí"))
                .isInstanceOf(NoEsPropietarioException.class)
                .isInstanceOf(AccessDeniedException.class);
        verify(repositorio, never()).save(any());
    }

    @Test
    void elModeradorSinJustificacionRecibe400() {
        for (String vacia : new String[] { null, "", "   \n\t" }) {
            assertThatThrownBy(() -> servicio.exigirPermiso(
                    publicacion, moderador, true, AccionModerador.EDITAR, vacia))
                    .isInstanceOf(JustificacionVaciaException.class);
        }
        verify(repositorio, never()).save(any());
    }

    @Test
    void unaJustificacionDemasiadoLargaRecibe400() {
        String larga = "x".repeat(IntervencionModerador.LARGO_MAXIMO_JUSTIFICACION + 1);

        assertThatThrownBy(() -> servicio.exigirPermiso(
                publicacion, moderador, true, AccionModerador.ELIMINAR, larga))
                .isInstanceOf(JustificacionDemasiadoLargaException.class);
        verify(repositorio, never()).save(any());
    }

    @Test
    void elModeradorConJustificacionQuedaRegistradoConFechaModeradorJustificacionYPublicacion() {
        LocalDateTime antes = LocalDateTime.now().minusSeconds(1);

        servicio.exigirPermiso(publicacion, moderador, true, AccionModerador.ELIMINAR, "  Datos personales expuestos  ");

        ArgumentCaptor<IntervencionModerador> captor = ArgumentCaptor.forClass(IntervencionModerador.class);
        verify(repositorio).save(captor.capture());
        IntervencionModerador registro = captor.getValue();
        assertThat(registro.getPublicacionId()).isEqualTo(7L);
        assertThat(registro.getModeradorId()).isEqualTo(moderador);
        assertThat(registro.getAccion()).isEqualTo(AccionModerador.ELIMINAR);
        assertThat(registro.getJustificacion()).isEqualTo("Datos personales expuestos");
        assertThat(registro.getFecha()).isBetween(antes, LocalDateTime.now().plusSeconds(1));
    }

    private Publicacion publicacionConId(long id) {
        Publicacion nueva = Publicacion.crear("Bicicleta", "Poco uso", Categoria.COMPRA_VENTA, autor);
        ReflectionTestUtils.setField(nueva, "id", id);
        return nueva;
    }
}
