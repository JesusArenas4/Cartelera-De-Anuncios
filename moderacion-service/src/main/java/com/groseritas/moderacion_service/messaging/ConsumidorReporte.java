package com.groseritas.moderacion_service.messaging;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import com.groseritas.moderacion_service.aplicacion.RegistrarReporte;
import com.groseritas.moderacion_service.config.RabbitMQConfig;
import com.groseritas.moderacion_service.dominio.caso.Reporte;
import com.groseritas.moderacion_service.event.PublicacionReportadaEvent;

/**
 * Recibe PublicacionReportada y abre o actualiza el caso (HU-07, RF-05).
 *
 * Qué pasa con cada fallo:
 * <ul>
 *   <li>Evento mal formado o de una versión que este consumidor no conoce: se rechaza sin reencolar
 *       ({@link AmqpRejectAndDontRequeueException}) y RabbitMQ lo manda a la cola de fallidos. Reencolarlo
 *       lo haría fallar para siempre y bloquearía los reportes que vienen detrás.</li>
 *   <li>Falla transitoria al guardar (la base no responde): la excepción sale, el contenedor reintenta
 *       según {@code spring.rabbitmq.listener.simple.retry.*} y, agotados los intentos, el mensaje va
 *       a la cola de fallidos.</li>
 *   <li>El mismo evento dos veces: no hace nada ({@link RegistrarReporte} es idempotente).</li>
 * </ul>
 *
 * Quién reportó no se escribe en los registros (RQ-01), y el motivo del rechazo tampoco incluye el
 * contenido del evento.
 */
@Component
public class ConsumidorReporte {

    private static final Logger log = LoggerFactory.getLogger(ConsumidorReporte.class);

    private final RegistrarReporte registro;

    public ConsumidorReporte(RegistrarReporte registro) {
        this.registro = registro;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_PUBLICACION_REPORTADA)
    public void recibir(Map<String, Object> payload) {
        PublicacionReportadaEvent evento = leer(payload);
        try {
            RegistrarReporte.Resultado resultado = registro.registrar(evento);
            log.info("PublicacionReportada eventId={} publicacionId={} -> {}",
                    evento.eventId(), evento.publicacionId(), resultado);
        } catch (DataIntegrityViolationException carrera) {
            // Otra entrega del mismo evento ganó la carrera y ya lo registró: no hay nada que hacer.
            log.info("PublicacionReportada eventId={} publicacionId={} -> DUPLICADO (concurrente)",
                    evento.eventId(), evento.publicacionId());
        }
    }

    static PublicacionReportadaEvent leer(Map<String, Object> payload) {
        if (payload == null) {
            throw invalido("evento vacío");
        }
        String eventId = textoObligatorio(payload, "eventId");
        if (!(payload.get("version") instanceof Number version)) {
            throw invalido("version ausente o inválida");
        }
        if (version.intValue() != PublicacionReportadaEvent.VERSION_SOPORTADA) {
            throw invalido("versión " + version + " no soportada");
        }
        if (!(payload.get("publicacionId") instanceof Number id) || id.longValue() <= 0) {
            throw invalido("publicacionId ausente o inválido");
        }
        String autorPublicacionId = textoObligatorio(payload, "autorPublicacionId");
        String textoPublicacion = textoObligatorio(payload, "textoPublicacion");
        String motivo = textoObligatorio(payload, "motivo");
        if (motivo.length() > Reporte.MOTIVO_MAXIMO) {
            throw invalido("motivo demasiado largo");
        }
        String reportanteId = textoObligatorio(payload, "reportanteId");
        Instant ocurridoEn = instante(textoObligatorio(payload, "ocurridoEn"));
        return new PublicacionReportadaEvent(eventId, version.intValue(), id.longValue(), textoPublicacion,
                autorPublicacionId, motivo, reportanteId, ocurridoEn);
    }

    private static String textoObligatorio(Map<String, Object> payload, String campo) {
        Object valor = payload.get(campo);
        if (valor == null) {
            throw invalido(campo + " ausente");
        }
        if (!(valor instanceof String texto)) {
            throw invalido(campo + " no es texto");
        }
        if (texto.isBlank()) {
            throw invalido(campo + " vacío");
        }
        return texto;
    }

    private static Instant instante(String texto) {
        try {
            return Instant.parse(texto);
        } catch (DateTimeParseException e) {
            throw invalido("ocurridoEn no es una fecha ISO-8601");
        }
    }

    private static AmqpRejectAndDontRequeueException invalido(String motivo) {
        // El motivo no incluye el contenido del evento: ni el texto de la publicación ni quién reportó.
        return new AmqpRejectAndDontRequeueException("PublicacionReportada inválida: " + motivo);
    }
}
