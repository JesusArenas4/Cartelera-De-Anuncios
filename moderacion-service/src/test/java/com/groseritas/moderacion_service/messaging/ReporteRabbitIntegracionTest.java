package com.groseritas.moderacion_service.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import com.groseritas.moderacion_service.config.RabbitMQConfig;
import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.EventoProcesadoRepositorio;
import com.groseritas.moderacion_service.seguridad.TokensDePrueba;

/**
 * HU-07 de punta a punta con un RabbitMQ real (Testcontainers): el evento entra por el exchange,
 * lo toma el listener de verdad y se comprueba lo que queda en la base (H2).
 *
 * Si no hay Docker la clase se omite en lugar de fallar; en CI (ubuntu-latest) Docker existe, así
 * que corre siempre.
 */
@SpringBootTest(properties = "spring.rabbitmq.listener.simple.auto-startup=true")
@ActiveProfiles("test")
@Import(TokensDePrueba.Decodificador.class)
class ReporteRabbitIntegracionTest {

    /** Criterio de aceptación de HU-07: el caso aparece en la cola en menos de 5 s. */
    private static final Duration LIMITE = Duration.ofSeconds(5);

    @SuppressWarnings("resource")
    static final GenericContainer<?> RABBIT = new GenericContainer<>(
            DockerImageName.parse("rabbitmq:3-management-alpine"))
            .withExposedPorts(5672)
            .waitingFor(Wait.forLogMessage(".*Server startup complete.*", 1));

    @BeforeAll
        static void arrancarRabbit() {
            assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Esta prueba necesita Docker");
            RABBIT.start();
        }

        @org.junit.jupiter.api.AfterAll
        static void detenerRabbit() {
            if (RABBIT.isRunning()) {
                RABBIT.stop();
            }
        }

    @DynamicPropertySource
    static void apuntarAlBroker(DynamicPropertyRegistry registro) {
        registro.add("spring.rabbitmq.host", RABBIT::getHost);
        registro.add("spring.rabbitmq.port", () -> RABBIT.getMappedPort(5672));
    }

    @Autowired
    private RabbitTemplate rabbit;
    @Autowired
    private CasoRepositorio casos;
    @Autowired
    private EventoProcesadoRepositorio eventos;

    @BeforeEach
    void limpiar() {
        casos.deleteAll();
        eventos.deleteAllInBatch();
    }

    @Test
    @DisplayName("el caso aparece en la cola en menos de 5 s")
    void elCasoApareceEnMenosDeCincoSegundos() {
        long inicio = System.nanoTime();
        publicar(evento(UUID.randomUUID().toString(), 9001L, "reportante-1"));

        CasoEntidad caso = esperarCaso(9001L);
        Duration tardo = Duration.ofNanos(System.nanoTime() - inicio);

        assertThat(tardo).isLessThan(LIMITE);
        assertThat(caso.getEstado()).isEqualTo(EstadoCaso.PENDIENTE);
        assertThat(caso.getTexto()).isEqualTo("Título\nCuerpo");
        assertThat(caso.getReportes()).singleElement()
                .satisfies(reporte -> assertThat(reporte.motivo()).isEqualTo("Es spam"));
    }

    @Test
    @DisplayName("el mismo evento recibido dos veces no duplica el caso")
    void elMismoEventoDosVecesNoDuplicaElCaso() {
        Map<String, Object> repetido = evento(UUID.randomUUID().toString(), 9002L, "reportante-1");
        publicar(repetido);
        publicar(repetido);
        // Centinela: con un solo consumidor la cola se procesa en orden, así que cuando este caso
        // existe, los dos anteriores ya se procesaron.
        publicar(evento(UUID.randomUUID().toString(), 9003L, "reportante-2"));
        esperarCaso(9003L);

        List<CasoEntidad> delRepetido = casos.findByPublicacionId(9002L);
        assertThat(delRepetido).hasSize(1);
        assertThat(delRepetido.get(0).getReportes()).hasSize(1);
    }

    @Test
    @DisplayName("un evento mal formado va a la cola de fallidos y no deja nada guardado")
    void unEventoMalFormadoVaALaColaDeFallidos() {
        Map<String, Object> malFormado = evento(UUID.randomUUID().toString(), 9004L, "reportante-1");
        malFormado.remove("motivo");
        publicar(malFormado);

        Message fallido = rabbit.receive(RabbitMQConfig.QUEUE_PUBLICACION_REPORTADA_FALLIDOS, 10_000);

        assertThat(fallido).as("el evento inválido debe terminar en la cola de fallidos").isNotNull();
        assertThat(casos.findByPublicacionId(9004L)).isEmpty();
    }

    @Test
    @DisplayName("un evento de una versión desconocida va a la cola de fallidos")
    void unaVersionDesconocidaVaALaColaDeFallidos() {
        Map<String, Object> futuro = evento(UUID.randomUUID().toString(), 9005L, "reportante-1");
        futuro.put("version", 2);
        publicar(futuro);

        Message fallido = rabbit.receive(RabbitMQConfig.QUEUE_PUBLICACION_REPORTADA_FALLIDOS, 10_000);

        assertThat(fallido).isNotNull();
        assertThat(casos.findByPublicacionId(9005L)).isEmpty();
    }

    private void publicar(Map<String, Object> payload) {
        rabbit.convertAndSend(RabbitMQConfig.EXCHANGE_NAME, RabbitMQConfig.ROUTING_KEY_REPORTADA, payload);
    }

    /** Consulta la base hasta que aparezca el caso o pasen 5 s. */
    private CasoEntidad esperarCaso(long publicacionId) {
        long limite = System.nanoTime() + LIMITE.toNanos();
        while (System.nanoTime() < limite) {
            List<CasoEntidad> encontrados = casos.findByPublicacionId(publicacionId);
            if (!encontrados.isEmpty()) {
                return encontrados.get(0);
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                fail("Interrumpido mientras esperaba el caso");
            }
        }
        return fail("El caso de la publicación " + publicacionId + " no apareció en " + LIMITE.toSeconds() + " s");
    }

    private static Map<String, Object> evento(String eventId, long publicacionId, String reportanteId) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("eventId", eventId);
        payload.put("version", 1);
        payload.put("publicacionId", publicacionId);
        payload.put("textoPublicacion", "Título\nCuerpo");
        payload.put("autorPublicacionId", "autor-1");
        payload.put("motivo", "Es spam");
        payload.put("reportanteId", reportanteId);
        payload.put("ocurridoEn", "2026-12-07T15:00:00Z");
        return payload;
    }
}
