package com.groseritas.publicaciones_service.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE_NAME = "groseritas.events.exchange";
    public static final String QUEUE_PUBLICACION_REPORTADA = "publicaciones.reportadas.queue";
    public static final String ROUTING_KEY_REPORTADA = "publicacion.reportada";

    /** PublicacionCreada (HU-14): la cola la declara moderacion-service, que es quien la consume. */
    public static final String ROUTING_KEY_CREADA = "publicacion.creada";

    @Bean
    public DirectExchange eventsExchange() {
        return new DirectExchange(EXCHANGE_NAME);
    }

    @Bean
    public Queue publicacionReportadaQueue() {
        return new Queue(QUEUE_PUBLICACION_REPORTADA, true);
    }

    @Bean
    public Binding publicacionReportadaBinding(Queue publicacionReportadaQueue, DirectExchange eventsExchange) {
        return BindingBuilder.bind(publicacionReportadaQueue)
                .to(eventsExchange)
                .with(ROUTING_KEY_REPORTADA);
    }
}