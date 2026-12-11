package com.groseritas.publicaciones_service.messaging;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.groseritas.publicaciones_service.aplicacion.OcultarPublicacion;
import com.groseritas.publicaciones_service.config.RabbitMQConfig;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.event.CasoResueltoEvent;

/**
 * Recibe CasoResuelto y, si la decisión fue ocultar, retira la publicación de la cartelera (HU-18).
 *
 * <ul>
 *   <li>Otra decisión (por ejemplo, SIN_ACCION): no hay nada que hacer aquí y el evento se da por
 *       atendido.</li>
 *   <li>Evento mal formado, de una versión desconocida o de una publicación que no existe: va a la
 *       cola de fallidos sin reencolar. Reencolarlo lo haría fallar para siempre y bloquearía a los
 *       que vienen detrás.</li>
 *   <li>Falla transitoria (la base no responde): se reintenta según
 *       {@code spring.rabbitmq.listener.simple.retry.*} y, agotados los intentos, va a fallidos.</li>
 *   <li>El mismo evento dos veces: la publicación ya está oculta y no cambia nada.</li>
 * </ul>
 */
@Component
public class ConsumidorCasoResuelto {

    private static final Logger log = LoggerFactory.getLogger(ConsumidorCasoResuelto.class);

    private final OcultarPublicacion ocultarPublicacion;

    public ConsumidorCasoResuelto(OcultarPublicacion ocultarPublicacion) {
        this.ocultarPublicacion = ocultarPublicacion;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_CASO_RESUELTO)
    public void recibir(Map<String, Object> payload) {
        CasoResueltoEvent evento = leer(payload);
        if (!evento.pideOcultar()) {
            log.info("CasoResuelto eventId={} -> sin efecto en publicaciones (decision={})",
                    evento.eventId(), evento.decision());
            return;
        }
        try {
            OcultarPublicacion.Resultado resultado = ocultarPublicacion.ocultar(evento.publicacionId());
            log.info("CasoResuelto eventId={} publicacionId={} -> {}",
                    evento.eventId(), evento.publicacionId(), resultado);
        } catch (PublicacionNoEncontradaException inexistente) {
            log.warn("CasoResuelto eventId={} -> a fallidos: no existe la publicación {}",
                    evento.eventId(), evento.publicacionId());
            throw new AmqpRejectAndDontRequeueException("CasoResuelto: la publicación no existe", inexistente);
        }
    }

    static CasoResueltoEvent leer(Map<String, Object> payload) {
        if (payload == null) {
            throw invalido("evento vacío");
        }
        String eventId = textoObligatorio(payload, "eventId");
        if (!(payload.get("version") instanceof Number version)) {
            throw invalido("version ausente o inválida");
        }
        if (version.intValue() != CasoResueltoEvent.VERSION_SOPORTADA) {
            throw invalido("versión " + version + " no soportada");
        }
        if (!(payload.get("publicacionId") instanceof Number id) || id.longValue() <= 0) {
            throw invalido("publicacionId ausente o inválido");
        }
        return new CasoResueltoEvent(eventId, version.intValue(), id.longValue(),
                textoObligatorio(payload, "decision"));
    }

    private static String textoObligatorio(Map<String, Object> payload, String campo) {
        if (!(payload.get(campo) instanceof String texto) || texto.isBlank()) {
            throw invalido(campo + " ausente o inválido");
        }
        return texto;
    }

    private static AmqpRejectAndDontRequeueException invalido(String motivo) {
        return new AmqpRejectAndDontRequeueException("CasoResuelto inválido: " + motivo);
    }
}
