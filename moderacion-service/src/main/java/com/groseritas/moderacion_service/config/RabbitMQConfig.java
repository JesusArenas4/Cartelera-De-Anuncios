package com.groseritas.moderacion_service.config;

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

    /** PublicacionReportada (HU-07): moderacion-service abre o actualiza el caso con el reporte. */
    public static final String QUEUE_PUBLICACION_REPORTADA = "moderacion.publicaciones.reportadas.queue";
    public static final String ROUTING_KEY_REPORTADA = "publicacion.reportada";
    public static final String QUEUE_PUBLICACION_REPORTADA_FALLIDOS = "moderacion.publicaciones.reportadas.dlq";

    /** PublicacionCreada (HU-14): moderacion-service evalúa el texto con las reglas de marcado. */
    public static final String QUEUE_PUBLICACION_CREADA = "moderacion.publicaciones.creadas.queue";
    public static final String ROUTING_KEY_CREADA = "publicacion.creada";

    /**
     * CasoResuelto (HU-17): lo emite moderacion-service al resolver un caso. La cola la declara
     * quien lo consume (publicaciones-service, para ocultar la publicación en HU-18).
     */
    public static final String ROUTING_KEY_CASO_RESUELTO = "caso.resuelto";

    /**
     * Cola de fallidos: un evento que no se puede procesar se aparta aquí en lugar de reintentarse
     * para siempre y bloquear a los que vienen detrás.
     */
    public static final String DLX_NAME = "groseritas.events.dlx";
    public static final String QUEUE_PUBLICACION_CREADA_FALLIDOS = "moderacion.publicaciones.creadas.dlq";

    @Bean
    public DirectExchange eventsExchange() {
        return new DirectExchange(EXCHANGE_NAME);
    }

    @Bean
    public Queue publicacionReportadaQueue() {
        // Mismos argumentos que declara publicaciones-service: RabbitMQ rechaza una cola
        // redeclarada con argumentos distintos.
        return QueueBuilder.durable(QUEUE_PUBLICACION_REPORTADA)
                .deadLetterExchange(DLX_NAME)
                .deadLetterRoutingKey(ROUTING_KEY_REPORTADA)
                .build();
    }

    @Bean
    public Queue publicacionReportadaFallidosQueue() {
        return QueueBuilder.durable(QUEUE_PUBLICACION_REPORTADA_FALLIDOS).build();
    }

    @Bean
    public Binding publicacionReportadaFallidosBinding(Queue publicacionReportadaFallidosQueue,
            DirectExchange fallidosExchange) {
        return BindingBuilder.bind(publicacionReportadaFallidosQueue)
                .to(fallidosExchange)
                .with(ROUTING_KEY_REPORTADA);
    }

    @Bean
    public Binding publicacionReportadaBinding(Queue publicacionReportadaQueue, DirectExchange eventsExchange) {
        return BindingBuilder.bind(publicacionReportadaQueue)
                .to(eventsExchange)
                .with(ROUTING_KEY_REPORTADA);
    }

    @Bean
    public DirectExchange fallidosExchange() {
        return new DirectExchange(DLX_NAME);
    }

    @Bean
    public Queue publicacionCreadaQueue() {
        return QueueBuilder.durable(QUEUE_PUBLICACION_CREADA)
                .deadLetterExchange(DLX_NAME)
                .deadLetterRoutingKey(ROUTING_KEY_CREADA)
                .build();
    }

    @Bean
    public Queue publicacionCreadaFallidosQueue() {
        return QueueBuilder.durable(QUEUE_PUBLICACION_CREADA_FALLIDOS).build();
    }

    @Bean
    public Binding publicacionCreadaBinding(Queue publicacionCreadaQueue, DirectExchange eventsExchange) {
        return BindingBuilder.bind(publicacionCreadaQueue)
                .to(eventsExchange)
                .with(ROUTING_KEY_CREADA);
    }

    @Bean
    public Binding publicacionCreadaFallidosBinding(Queue publicacionCreadaFallidosQueue,
            DirectExchange fallidosExchange) {
        return BindingBuilder.bind(publicacionCreadaFallidosQueue)
                .to(fallidosExchange)
                .with(ROUTING_KEY_CREADA);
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
