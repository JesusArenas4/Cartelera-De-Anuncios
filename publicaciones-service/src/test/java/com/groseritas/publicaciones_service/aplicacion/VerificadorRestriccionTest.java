package com.groseritas.publicaciones_service.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.groseritas.publicaciones_service.client.ModeracionClient;
import com.groseritas.publicaciones_service.client.RestriccionVigente;
import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;
import com.groseritas.publicaciones_service.dominio.restriccion.AutorRestringidoException;
import com.groseritas.publicaciones_service.dominio.restriccion.ModeracionNoDisponibleException;
import com.groseritas.publicaciones_service.seguridad.UsuarioActual;

class VerificadorRestriccionTest {

    private static final Instant FIN = Instant.parse("2026-12-08T00:00:00Z");

    private final ModeracionClient moderacion = mock(ModeracionClient.class);
    private final UsuarioActual usuarioActual = mock(UsuarioActual.class);
    private final VerificadorRestriccion verificador = new VerificadorRestriccion(moderacion, usuarioActual);

    @BeforeEach
    void autorDelToken() {
        when(usuarioActual.id()).thenReturn("autor-del-token");
    }

    @Test
    void elAutorRestringidoEsRechazadoConMotivoYFecha() {
        when(moderacion.restriccionVigente("autor-del-token"))
                .thenReturn(new RestriccionVigente(true, "Spam reiterado", FIN));

        assertThatThrownBy(verificador::exigirQuePuedaPublicar)
                .isInstanceOfSatisfying(AutorRestringidoException.class, error -> {
                    assertThat(error.motivo()).isEqualTo("Spam reiterado");
                    assertThat(error.fin()).isEqualTo(FIN);
                    assertThat(error.tipo()).isEqualTo(ErrorDominio.Tipo.PROHIBIDO);
                });
    }

    @Test
    void elAutorSinRestriccionPuedePublicar() {
        when(moderacion.restriccionVigente("autor-del-token"))
                .thenReturn(new RestriccionVigente(false, null, null));

        assertThatCode(verificador::exigirQuePuedaPublicar).doesNotThrowAnyException();
    }

    @Test
    void consultaSiempreAlAutorDelToken() {
        when(moderacion.restriccionVigente("autor-del-token"))
                .thenReturn(new RestriccionVigente(false, null, null));

        verificador.exigirQuePuedaPublicar();

        verify(moderacion).restriccionVigente("autor-del-token");
    }

    @Test
    void siModeracionNoRespondeSePropagaElRechazo() {
        when(moderacion.restriccionVigente("autor-del-token"))
                .thenThrow(new ModeracionNoDisponibleException(new RuntimeException("timeout")));

        assertThatThrownBy(verificador::exigirQuePuedaPublicar)
                .isInstanceOfSatisfying(ModeracionNoDisponibleException.class, error ->
                        assertThat(error.tipo())
                                .isEqualTo(ErrorDominio.Tipo.NO_DISPONIBLE));
    }
}
