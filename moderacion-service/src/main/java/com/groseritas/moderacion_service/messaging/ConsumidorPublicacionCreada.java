package com.groseritas.moderacion_service.messaging;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import com.groseritas.moderacion_service.aplicacion.MarcadoService;
import com.groseritas.moderacion_service.config.RabbitMQConfig;
import com.groseritas.moderacion_service.event.PublicacionCreadaEvent;

/**
 * Recibe PublicacionCreada y la pasa por el marcado automático (HU-14).
 *
 * Un evento mal formado se rechaza sin reencolar: RabbitMQ lo manda a la cola de fallidos y la
 * cola principal sigue con el siguiente. Reencolarlo lo haría fallar para siempre y bloquearía
 * a todos los que vienen detrás.
 */
@Component
public class ConsumidorPublicacionCreada {

    private static final Logger log = LoggerFactory.getLogger(ConsumidorPublicacionCreada.class);

    private final MarcadoService marcado;

    public ConsumidorPublicacionCreada(MarcadoService marcado) {
        this.marcado = marcado;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_PUBLICACION_CREADA)
    public void recibir(Map<String, Object> payload) {
        PublicacionCreadaEvent evento = leer(payload);
        try {
            MarcadoService.Resultado resultado = marcado.marcar(evento);
            log.info("PublicacionCreada publicacionId={} -> {}", evento.publicacionId(), resultado);
        } catch (DataIntegrityViolationException carrera) {
            // Otra entrega del mismo evento ganó la carrera y ya lo registró: no hay nada que hacer.
            log.info("PublicacionCreada publicacionId={} -> DUPLICADO (concurrente)", evento.publicacionId());
        }
    }

    static PublicacionCreadaEvent leer(Map<String, Object> payload) {
        if (payload == null) {
            throw invalido("evento vacío");
        }
        if (!(payload.get("publicacionId") instanceof Number id) || id.longValue() <= 0) {
            throw invalido("publicacionId ausente o inválido");
        }
        String autorId = texto(payload, "autorId");
        if (autorId == null || autorId.isBlank()) {
            throw invalido("autorId ausente");
        }
        String titulo = texto(payload, "titulo");
        String cuerpo = texto(payload, "cuerpo");
        if (titulo == null || cuerpo == null || (titulo.isBlank() && cuerpo.isBlank())) {
            throw invalido("sin texto que evaluar");
        }
        return new PublicacionCreadaEvent(id.longValue(), autorId, titulo, cuerpo, texto(payload, "fechaCreacion"));
    }

    private static String texto(Map<String, Object> payload, String campo) {
        Object valor = payload.get(campo);
        if (valor != null && !(valor instanceof String)) {
            throw invalido(campo + " no es texto");
        }
        return (String) valor;
    }

    private static AmqpRejectAndDontRequeueException invalido(String motivo) {
        // El motivo no incluye el contenido del evento: el texto de la publicación no va al log.
        return new AmqpRejectAndDontRequeueException("PublicacionCreada inválida: " + motivo);
    }
}
