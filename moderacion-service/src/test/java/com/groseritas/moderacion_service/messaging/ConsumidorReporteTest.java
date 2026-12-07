package com.groseritas.moderacion_service.messaging;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.dao.DataIntegrityViolationException;

import com.groseritas.moderacion_service.aplicacion.RegistrarReporte;
import com.groseritas.moderacion_service.event.PublicacionReportadaEvent;

/** El consumidor sin broker ni base: solo lo que hace con cada evento que le llega (HU-07). */
class ConsumidorReporteTest {

    private final RegistrarReporte registro = mock(RegistrarReporte.class);
    private final ConsumidorReporte consumidor = new ConsumidorReporte(registro);

    @Test
    void unEventoValidoPasaAlRegistroConTodosSusCampos() {
        consumidor.recibir(valido());

        verify(registro).registrar(new PublicacionReportadaEvent("e-1", 1, 5L, "Título\nCuerpo", "autor-1",
                "Es spam", "reportante-1", Instant.parse("2026-12-07T15:00:00Z")));
    }

    @Test
    void aceptaVersionEIdComoEnteroOLargo() {
        Map<String, Object> payload = valido();
        payload.put("version", 1L);
        payload.put("publicacionId", 5);

        consumidor.recibir(payload);

        verify(registro).registrar(any());
    }

    @ParameterizedTest
    @ValueSource(strings = { "eventId", "version", "publicacionId", "textoPublicacion", "autorPublicacionId",
            "motivo", "reportanteId", "ocurridoEn" })
    void sinUnCampoObligatorioVaALaColaDeFallidos(String campo) {
        Map<String, Object> payload = valido();
        payload.remove(campo);

        assertThatThrownBy(() -> consumidor.recibir(payload)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(registro);
    }

    @ParameterizedTest
    @ValueSource(strings = { "eventId", "textoPublicacion", "autorPublicacionId", "motivo", "reportanteId" })
    void unCampoDeTextoEnBlancoVaALaColaDeFallidos(String campo) {
        Map<String, Object> payload = valido();
        payload.put(campo, "   ");

        assertThatThrownBy(() -> consumidor.recibir(payload)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(registro);
    }

    @Test
    void unaVersionQueNoConoceVaALaColaDeFallidos() {
        Map<String, Object> payload = valido();
        payload.put("version", 2);

        assertThatThrownBy(() -> consumidor.recibir(payload))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class)
                .hasMessageContaining("versión 2");
        verifyNoInteractions(registro);
    }

    @Test
    void unaVersionQueNoEsNumeroVaALaColaDeFallidos() {
        Map<String, Object> payload = valido();
        payload.put("version", "uno");

        assertThatThrownBy(() -> consumidor.recibir(payload)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void unIdDePublicacionNoNumericoONoPositivoVaALaColaDeFallidos() {
        Map<String, Object> texto = valido();
        texto.put("publicacionId", "cinco");
        Map<String, Object> cero = valido();
        cero.put("publicacionId", 0);

        assertThatThrownBy(() -> consumidor.recibir(texto)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> consumidor.recibir(cero)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(registro);
    }

    @Test
    void unCampoDeTextoConOtroTipoVaALaColaDeFallidos() {
        Map<String, Object> payload = valido();
        payload.put("reportanteId", 42);

        assertThatThrownBy(() -> consumidor.recibir(payload)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void unMotivoDeMasDe500CaracteresVaALaColaDeFallidos() {
        Map<String, Object> payload = valido();
        payload.put("motivo", "a".repeat(501));

        assertThatThrownBy(() -> consumidor.recibir(payload)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(registro);
    }

    @Test
    void unaFechaQueNoEsIsoVaALaColaDeFallidos() {
        Map<String, Object> payload = valido();
        payload.put("ocurridoEn", "ayer");

        assertThatThrownBy(() -> consumidor.recibir(payload)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(registro);
    }

    @Test
    void unEventoNuloVaALaColaDeFallidos() {
        assertThatThrownBy(() -> consumidor.recibir(null)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void elMensajeDeRechazoNoRevelaQuienReportoNiElTexto() {
        Map<String, Object> payload = valido();
        payload.remove("motivo");

        assertThatThrownBy(() -> consumidor.recibir(payload))
                .hasMessageNotContaining("reportante-1")
                .hasMessageNotContaining("Título");
    }

    @Test
    void siOtraEntregaDelMismoEventoGanoLaCarreraNoHaceNadaMas() {
        when(registro.registrar(any())).thenThrow(new DataIntegrityViolationException("clave repetida"));

        assertThatCode(() -> consumidor.recibir(valido())).doesNotThrowAnyException();
    }

    @Test
    void unaFallaTransitoriaSaleParaQueElContenedorReintente() {
        when(registro.registrar(any())).thenThrow(new IllegalStateException("la base no responde"));

        assertThatThrownBy(() -> consumidor.recibir(valido()))
                .isInstanceOf(IllegalStateException.class)
                .isNotInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    private static Map<String, Object> valido() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("eventId", "e-1");
        payload.put("version", 1);
        payload.put("publicacionId", 5L);
        payload.put("textoPublicacion", "Título\nCuerpo");
        payload.put("autorPublicacionId", "autor-1");
        payload.put("motivo", "Es spam");
        payload.put("reportanteId", "reportante-1");
        payload.put("ocurridoEn", "2026-12-07T15:00:00Z");
        return payload;
    }
}
