package com.groseritas.publicaciones_service.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import com.groseritas.publicaciones_service.config.RabbitMQConfig;
import com.groseritas.publicaciones_service.event.PublicacionReportadaEvent;

/** El contrato versionado de PublicacionReportada tal como sale hacia RabbitMQ (HU-07). */
class PublicacionEventPublisherReporteTest {

    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final PublicacionEventPublisher publisher = new PublicacionEventPublisher(rabbit);

    @Test
    @SuppressWarnings("unchecked")
    void elPayloadTraeLosOchoCamposDelContratoVersion1() {
        PublicacionReportadaEvent evento = new PublicacionReportadaEvent("e-1", 1, 7L, "Título\nCuerpo",
                "autor-1", "Es spam", "reportante-1", Instant.parse("2026-12-07T15:00:00Z"));

        publisher.publicarEventoReporte(evento);

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(rabbit).convertAndSend(eq(RabbitMQConfig.EXCHANGE_NAME), eq(RabbitMQConfig.ROUTING_KEY_REPORTADA),
                payload.capture());
        assertThat((Map<String, Object>) payload.getValue())
                .containsOnlyKeys("eventId", "version", "publicacionId", "textoPublicacion",
                        "autorPublicacionId", "motivo", "reportanteId", "ocurridoEn")
                .containsEntry("eventId", "e-1")
                .containsEntry("version", 1)
                .containsEntry("publicacionId", 7L)
                .containsEntry("motivo", "Es spam")
                .containsEntry("reportanteId", "reportante-1")
                .containsEntry("ocurridoEn", "2026-12-07T15:00:00Z");
    }
}
