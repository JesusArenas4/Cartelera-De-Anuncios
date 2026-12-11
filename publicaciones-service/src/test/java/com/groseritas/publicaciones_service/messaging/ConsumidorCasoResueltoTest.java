package com.groseritas.publicaciones_service.messaging;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.dao.QueryTimeoutException;

import com.groseritas.publicaciones_service.aplicacion.OcultarPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;

class ConsumidorCasoResueltoTest {

    private final OcultarPublicacion ocultar = mock(OcultarPublicacion.class);
    private final ConsumidorCasoResuelto consumidor = new ConsumidorCasoResuelto(ocultar);

    /** El evento tal como lo arma PublicadorCasoResuelto en moderacion-service. */
    private static Map<String, Object> evento() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("eventId", "e-1");
        payload.put("version", 1);
        payload.put("casoId", 7);
        payload.put("publicacionId", 100);
        payload.put("autorId", "autor-1");
        payload.put("decision", "OCULTAR_PUBLICACION");
        payload.put("moderadorId", "mod-1");
        payload.put("resueltoEn", "2026-12-10T15:00:00Z");
        return payload;
    }

    @Test
    @DisplayName("OCULTAR_PUBLICACION oculta la publicación del caso")
    void ocultaLaPublicacionDelCaso() {
        when(ocultar.ocultar(100L)).thenReturn(OcultarPublicacion.Resultado.OCULTADA);

        consumidor.recibir(evento());

        verify(ocultar).ocultar(100L);
    }

    @Test
    @DisplayName("El mismo evento dos veces se atiende sin error")
    void elMismoEventoDosVeces() {
        when(ocultar.ocultar(100L)).thenReturn(OcultarPublicacion.Resultado.OCULTADA,
                OcultarPublicacion.Resultado.YA_ESTABA_OCULTA);

        consumidor.recibir(evento());
        assertThatCode(() -> consumidor.recibir(evento())).doesNotThrowAnyException();

        verify(ocultar, times(2)).ocultar(100L);
    }

    @ParameterizedTest(name = "la decisión {0} no oculta nada ni va a fallidos")
    @ValueSource(strings = {"SIN_ACCION", "UNA_DECISION_FUTURA"})
    void otrasDecisionesNoOcultan(String decision) {
        Map<String, Object> otra = evento();
        otra.put("decision", decision);

        assertThatCode(() -> consumidor.recibir(otra)).doesNotThrowAnyException();

        verifyNoInteractions(ocultar);
    }

    @Test
    @DisplayName("Una publicación inexistente va a la cola de fallidos sin reencolar")
    void publicacionInexistenteVaAFallidos() {
        when(ocultar.ocultar(100L)).thenThrow(new PublicacionNoEncontradaException(100L));

        assertThatThrownBy(() -> consumidor.recibir(evento()))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    @DisplayName("Una falla transitoria de la base sale tal cual, para que se reintente")
    void unaFallaTransitoriaSeReintenta() {
        when(ocultar.ocultar(100L)).thenThrow(new QueryTimeoutException("la base no responde"));

        assertThatThrownBy(() -> consumidor.recibir(evento())).isInstanceOf(QueryTimeoutException.class);
    }

    static Stream<Arguments> camposInvalidos() {
        return Stream.of(
                Arguments.of("eventId", null),
                Arguments.of("eventId", " "),
                Arguments.of("version", null),
                Arguments.of("version", "1"),
                Arguments.of("version", 2),
                Arguments.of("publicacionId", null),
                Arguments.of("publicacionId", "100"),
                Arguments.of("publicacionId", 0),
                Arguments.of("decision", null),
                Arguments.of("decision", ""));
    }

    @ParameterizedTest(name = "con {0} = [{1}] el evento va a fallidos")
    @MethodSource("camposInvalidos")
    void unEventoMalFormadoVaAFallidos(String campo, Object valor) {
        Map<String, Object> malo = evento();
        malo.put(campo, valor);

        assertThatThrownBy(() -> consumidor.recibir(malo)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(ocultar);
    }

    @Test
    @DisplayName("Un evento vacío va a fallidos")
    void unEventoVacioVaAFallidos() {
        assertThatThrownBy(() -> consumidor.recibir(null)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }
}
