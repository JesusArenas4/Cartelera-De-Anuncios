package com.groseritas.publicaciones_service.messaging;

import com.groseritas.publicaciones_service.config.RabbitMQConfig;
import com.groseritas.publicaciones_service.event.PublicacionReportadaEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class PublicacionEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(PublicacionEventPublisher.class);
    private final RabbitTemplate rabbitTemplate;

    public PublicacionEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publicarEventoReporte(PublicacionReportadaEvent event) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("publicacionId", event.publicacionId());
        payload.put("textoPublicacion", event.textoPublicacion());
        payload.put("autorPublicacionId", event.autorPublicacionId());
        payload.put("reportanteId", event.reportanteId());
        payload.put("motivo", event.motivo());
        payload.put("fechaReporte", event.fechaReporte());

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE_NAME,
                RabbitMQConfig.ROUTING_KEY_REPORTADA,
                payload
        );

        log.info("Evento PublicacionReportada enviado para publicacionId={} por reportanteId={}",
                event.publicacionId(), event.reportanteId());
    }
}