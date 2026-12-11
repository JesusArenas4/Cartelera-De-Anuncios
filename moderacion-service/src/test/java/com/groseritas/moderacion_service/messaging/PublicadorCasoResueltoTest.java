package com.groseritas.moderacion_service.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.groseritas.moderacion_service.config.RabbitMQConfig;
import com.groseritas.moderacion_service.dominio.resolucion.Decision;
import com.groseritas.moderacion_service.dominio.resolucion.Resolucion;

class PublicadorCasoResueltoTest {

    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final PublicadorCasoResuelto publicador = new PublicadorCasoResuelto(rabbit);
    private final Resolucion resolucion = new Resolucion(7L, Decision.SIN_ACCION, "mod-1",
            "Uso literal", Instant.parse("2026-12-10T15:00:00Z"));

    @AfterEach
    void limpiarTransaccion() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void enviaElCasoLaPublicacionYLaDecisionSinLaJustificacion() {
        publicador.casoResuelto(resolucion, 100L, "autor-1");

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(rabbit).convertAndSend(eq(RabbitMQConfig.EXCHANGE_NAME), eq(RabbitMQConfig.ROUTING_KEY_CASO_RESUELTO),
                payload.capture());
        Map<String, Object> evento = (Map<String, Object>) payload.getValue();
        assertThat(evento)
                .containsEntry("casoId", 7L)
                .containsEntry("publicacionId", 100L)
                .containsEntry("autorId", "autor-1")
                .containsEntry("decision", "SIN_ACCION")
                .containsEntry("resueltoEn", "2026-12-10T15:00:00Z")
                .containsEntry("version", 1)
                .containsKey("eventId")
                .doesNotContainKey("justificacion");
    }

    @Test
    void dentroDeUnaTransaccionEsperaAlCommit() {
        TransactionSynchronizationManager.initSynchronization();

        publicador.casoResuelto(resolucion, 100L, "autor-1");
        verifyNoInteractions(rabbit);

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(rabbit).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    @Test
    void siRabbitNoRespondeLaResolucionNoFalla() {
        doThrow(new AmqpConnectException(new java.net.ConnectException("rechazada")))
                .when(rabbit).convertAndSend(anyString(), anyString(), any(Object.class));

        assertThatCode(() -> publicador.casoResuelto(resolucion, 100L, "autor-1")).doesNotThrowAnyException();
    }
}
