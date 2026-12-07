package com.groseritas.moderacion_service.messaging;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.dao.DataIntegrityViolationException;

import com.groseritas.moderacion_service.aplicacion.MarcadoService;
import com.groseritas.moderacion_service.event.PublicacionCreadaEvent;

class ConsumidorPublicacionCreadaTest {

    private final MarcadoService marcado = mock(MarcadoService.class);
    private final ConsumidorPublicacionCreada consumidor = new ConsumidorPublicacionCreada(marcado);

    @Test
    void unEventoValidoPasaAlMarcado() {
        consumidor.recibir(valido());

        verify(marcado).marcar(new PublicacionCreadaEvent(5L, "autor-1", "Título", "Cuerpo", "2026-12-06T10:00"));
    }

    @Test
    void aceptaElIdComoEnteroComoLoDeserializaJackson() {
        Map<String, Object> payload = valido();
        payload.put("publicacionId", 5);

        consumidor.recibir(payload);

        verify(marcado).marcar(any());
    }

    @ParameterizedTest
    @ValueSource(strings = { "publicacionId", "autorId", "titulo", "cuerpo" })
    void sinUnCampoObligatorioVaALaColaDeFallidos(String campo) {
        Map<String, Object> payload = valido();
        payload.remove(campo);

        assertThatThrownBy(() -> consumidor.recibir(payload)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(marcado);
    }

    @Test
    void unIdNoNumericoOCeroVaALaColaDeFallidos() {
        Map<String, Object> texto = valido();
        texto.put("publicacionId", "cinco");
        Map<String, Object> cero = valido();
        cero.put("publicacionId", 0);

        assertThatThrownBy(() -> consumidor.recibir(texto)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> consumidor.recibir(cero)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(marcado);
    }

    @Test
    void unCampoDeTextoConOtroTipoVaALaColaDeFallidos() {
        Map<String, Object> payload = valido();
        payload.put("cuerpo", 42);

        assertThatThrownBy(() -> consumidor.recibir(payload)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void sinTextoQueEvaluarVaALaColaDeFallidos() {
        Map<String, Object> payload = valido();
        payload.put("titulo", " ");
        payload.put("cuerpo", "");

        assertThatThrownBy(() -> consumidor.recibir(payload)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void unEventoNuloVaALaColaDeFallidos() {
        assertThatThrownBy(() -> consumidor.recibir(null)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void unaEntregaDuplicadaConcurrenteNoSeReintenta() {
        when(marcado.marcar(any())).thenThrow(new DataIntegrityViolationException("clave repetida"));

        assertThatCode(() -> consumidor.recibir(valido())).doesNotThrowAnyException();
    }

    private static Map<String, Object> valido() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("publicacionId", 5L);
        payload.put("autorId", "autor-1");
        payload.put("titulo", "Título");
        payload.put("cuerpo", "Cuerpo");
        payload.put("fechaCreacion", "2026-12-06T10:00");
        return payload;
    }
}
