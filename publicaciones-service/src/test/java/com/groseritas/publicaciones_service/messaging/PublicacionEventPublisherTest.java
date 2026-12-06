package com.groseritas.publicaciones_service.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.groseritas.publicaciones_service.config.RabbitMQConfig;
import com.groseritas.publicaciones_service.event.PublicacionCreadaEvent;

class PublicacionEventPublisherTest {

    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final PublicacionEventPublisher publisher = new PublicacionEventPublisher(rabbit);
    private final PublicacionCreadaEvent evento =
            new PublicacionCreadaEvent(7L, "autor-1", "Título", "Cuerpo", "2026-12-06T10:00");

    @AfterEach
    void limpiarTransaccion() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void sinTransaccionEnviaDeInmediatoConTodosLosCampos() {
        publisher.publicarPublicacionCreada(evento);

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(rabbit).convertAndSend(eq(RabbitMQConfig.EXCHANGE_NAME), eq(RabbitMQConfig.ROUTING_KEY_CREADA),
                payload.capture());
        assertThat((Map<String, Object>) payload.getValue())
                .containsEntry("publicacionId", 7L)
                .containsEntry("autorId", "autor-1")
                .containsEntry("titulo", "Título")
                .containsEntry("cuerpo", "Cuerpo");
    }

    @Test
    void dentroDeUnaTransaccionEsperaAlCommit() {
        TransactionSynchronizationManager.initSynchronization();

        publisher.publicarPublicacionCreada(evento);
        verifyNoInteractions(rabbit);

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(rabbit).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    @Test
    void siRabbitNoRespondeLaPublicacionNoFalla() {
        doThrow(new AmqpConnectException(new java.net.ConnectException("rechazada")))
                .when(rabbit).convertAndSend(anyString(), anyString(), any(Object.class));

        assertThatCode(() -> publisher.publicarPublicacionCreada(evento)).doesNotThrowAnyException();
    }
}
