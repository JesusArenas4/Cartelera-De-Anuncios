package com.groseritas.publicaciones_service.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE_NAME = "groseritas.events.exchange";
    /** PublicacionReportada (HU-07). Mismos nombres y argumentos que en moderacion-service. */
    public static final String QUEUE_PUBLICACION_REPORTADA = "moderacion.publicaciones.reportadas.queue";
    public static final String ROUTING_KEY_REPORTADA = "publicacion.reportada";

    /** Exchange de fallidos. Lo declara moderacion-service; aquí solo se nombra en la cola. */
    public static final String DLX_NAME = "groseritas.events.dlx";

    /** PublicacionCreada (HU-14): la cola la declara moderacion-service, que es quien la consume. */
    public static final String ROUTING_KEY_CREADA = "publicacion.creada";

    @Bean
    public DirectExchange eventsExchange() {
        return new DirectExchange(EXCHANGE_NAME);
    }

    @Bean
    public Queue publicacionReportadaQueue() {
        // Se declara en los dos servicios con los mismos argumentos (RabbitMQ rechaza una cola
        // redeclarada con argumentos distintos). Así el reporte no se pierde si publicaciones-service
        // arranca antes de que moderacion-service haya creado la cola.
        return QueueBuilder.durable(QUEUE_PUBLICACION_REPORTADA)
                .deadLetterExchange(DLX_NAME)
                .deadLetterRoutingKey(ROUTING_KEY_REPORTADA)
                .build();
    }

    @Bean
    public Binding publicacionReportadaBinding(Queue publicacionReportadaQueue, DirectExchange eventsExchange) {
        return BindingBuilder.bind(publicacionReportadaQueue)
                .to(eventsExchange)
                .with(ROUTING_KEY_REPORTADA);
    }

    /**
     * Los eventos viajan en JSON en los dos servicios. Con el conversor por defecto viajaban
     * serializados en Java y el consumidor rechazaba el HashMap salvo que se "confiara en todo",
     * que abre la puerta a deserializar clases arbitrarias (RQ-01). Spring Boot usa este bean en
     * el RabbitTemplate y en los listeners.
     */
    @Bean
    public MessageConverter conversorJson() {
        return new JacksonJsonMessageConverter();
    }
}