package com.groseritas.moderacion_service.messaging;

import com.groseritas.moderacion_service.config.RabbitMQConfig;
import com.groseritas.moderacion_service.event.PublicacionReportadaEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class PublicacionReportadaListener {

    private static final Logger log = LoggerFactory.getLogger(PublicacionReportadaListener.class);

    @RabbitListener(queues = RabbitMQConfig.QUEUE_PUBLICACION_REPORTADA)
    public void recibirPublicacionReportada(Map<String, Object> payload) {
        PublicacionReportadaEvent event = new PublicacionReportadaEvent(
                ((Number) payload.get("publicacionId")).longValue(),
                (String) payload.get("textoPublicacion"),
                (String) payload.get("autorPublicacionId"),
                (String) payload.get("reportanteId"),
                (String) payload.get("motivo"),
                (String) payload.get("fechaReporte")
        );

        log.info("Evento PublicacionReportada recibido en moderacion-service -> publicacionId={}, reportante={}, motivo='{}'",
                event.publicacionId(), event.reportanteId(), event.motivo());
    }
}