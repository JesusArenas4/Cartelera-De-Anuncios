package com.groseritas.moderacion_service.messaging;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.groseritas.moderacion_service.config.RabbitMQConfig;
import com.groseritas.moderacion_service.dominio.resolucion.Resolucion;

/**
 * Emite CasoResuelto (HU-17) cuando la transacción que guardó la decisión confirma: si se revierte
 * (por ejemplo, otro moderador ganó el caso), nadie se entera de una decisión que no existe.
 *
 * La justificación no viaja: es para el registro de moderación, no para otros servicios. Tampoco
 * se escribe en el log quién decidió.
 */
@Component
public class PublicadorCasoResuelto {

    static final int VERSION = 1;

    private static final Logger log = LoggerFactory.getLogger(PublicadorCasoResuelto.class);

    private final RabbitTemplate rabbit;

    public PublicadorCasoResuelto(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    public void casoResuelto(Resolucion resolucion, Long publicacionId, String autorId) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("eventId", UUID.randomUUID().toString());
        payload.put("version", VERSION);
        payload.put("casoId", resolucion.casoId());
        payload.put("publicacionId", publicacionId);
        payload.put("autorId", autorId);
        payload.put("decision", resolucion.decision().name());
        payload.put("moderadorId", resolucion.moderadorId());
        payload.put("resueltoEn", resolucion.fecha().toString());

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    enviar(payload);
                }
            });
        } else {
            enviar(payload);
        }
    }

    private void enviar(Map<String, Object> payload) {
        try {
            rabbit.convertAndSend(RabbitMQConfig.EXCHANGE_NAME, RabbitMQConfig.ROUTING_KEY_CASO_RESUELTO, payload);
            log.info("Evento CasoResuelto enviado: eventId={} casoId={} decision={}",
                    payload.get("eventId"), payload.get("casoId"), payload.get("decision"));
        } catch (AmqpException e) {
            // La decisión ya quedó en el registro; el evento se pierde y queda constancia aquí.
            log.error("No se pudo enviar CasoResuelto para casoId={}: {}", payload.get("casoId"), e.getMessage());
        }
    }
}
