package com.groseritas.publicaciones_service.messaging;

import com.groseritas.publicaciones_service.config.RabbitMQConfig;
import com.groseritas.publicaciones_service.event.PublicacionCreadaEvent;
import com.groseritas.publicaciones_service.event.PublicacionReportadaEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashMap;
import java.util.Map;

@Service
public class PublicacionEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(PublicacionEventPublisher.class);
    private final RabbitTemplate rabbitTemplate;

    public PublicacionEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /**
     * Emite PublicacionReportada (HU-07). Sale de inmediato y deja pasar el {@code AmqpException}: el
     * reporte no se guarda en este servicio, así que quien llama tiene que saber si no salió.
     */
    public void publicarEventoReporte(PublicacionReportadaEvent event) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("eventId", event.eventId());
        payload.put("version", event.version());
        payload.put("publicacionId", event.publicacionId());
        payload.put("textoPublicacion", event.textoPublicacion());
        payload.put("autorPublicacionId", event.autorPublicacionId());
        payload.put("motivo", event.motivo());
        payload.put("reportanteId", event.reportanteId());
        payload.put("ocurridoEn", event.ocurridoEn().toString());

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE_NAME,
                RabbitMQConfig.ROUTING_KEY_REPORTADA,
                payload
        );

        // Sin reportanteId: quién reportó no se escribe en los registros (RQ-01).
        log.info("Evento PublicacionReportada enviado: eventId={} publicacionId={}",
                event.eventId(), event.publicacionId());
    }

    /**
     * Emite PublicacionCreada (HU-14) cuando la transacción que guardó la publicación confirma:
     * si se revierte, moderación nunca se entera de una publicación que no existe.
     *
     * Si RabbitMQ no está disponible, la publicación igual queda creada y solo se registra el
     * fallo: el marcado señala, no autoriza, así que no debe impedir publicar.
     */
    public void publicarPublicacionCreada(PublicacionCreadaEvent event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    enviarPublicacionCreada(event);
                }
            });
        } else {
            enviarPublicacionCreada(event);
        }
    }

    private void enviarPublicacionCreada(PublicacionCreadaEvent event) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("publicacionId", event.publicacionId());
        payload.put("autorId", event.autorId());
        payload.put("titulo", event.titulo());
        payload.put("cuerpo", event.cuerpo());
        payload.put("fechaCreacion", event.fechaCreacion());
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_NAME, RabbitMQConfig.ROUTING_KEY_CREADA, payload);
            log.info("Evento PublicacionCreada enviado para publicacionId={}", event.publicacionId());
        } catch (AmqpException e) {
            log.error("No se pudo enviar PublicacionCreada para publicacionId={}: {}",
                    event.publicacionId(), e.getMessage());
        }
    }
}