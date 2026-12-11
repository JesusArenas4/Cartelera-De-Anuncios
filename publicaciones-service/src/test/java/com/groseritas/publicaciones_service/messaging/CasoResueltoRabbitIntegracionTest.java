package com.groseritas.publicaciones_service.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import com.groseritas.publicaciones_service.config.RabbitMQConfig;
import com.groseritas.publicaciones_service.seguridad.Roles;
import com.groseritas.publicaciones_service.seguridad.TokensDePrueba;
import com.groseritas.publicaciones_service.soporte.PublicacionesDePrueba;

/**
 * HU-18 con un RabbitMQ real (Testcontainers): CasoResuelto entra por el exchange, lo toma el
 * listener y la publicación desaparece de la cartelera. Sin Docker la clase se omite; en CI corre.
 */
@SpringBootTest(properties = "spring.rabbitmq.listener.simple.auto-startup=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TokensDePrueba.Decodificador.class)
@DirtiesContext // El listener no puede seguir vivo cuando se apaga su RabbitMQ.
class CasoResueltoRabbitIntegracionTest {

    private static final Duration LIMITE = Duration.ofSeconds(10);
    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 12, 1, 8, 30);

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

    @AfterAll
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
    private JdbcTemplate jdbc;
    @Autowired
    private MockMvc mvc;

    private PublicacionesDePrueba publicaciones;

    @BeforeEach
    void limpiar() {
        publicaciones = new PublicacionesDePrueba(jdbc);
        publicaciones.borrarTodo();
        while (rabbit.receive(RabbitMQConfig.QUEUE_CASO_RESUELTO_FALLIDOS) != null) {
            // Vacía los fallidos de la prueba anterior.
        }
    }

    @Test
    @DisplayName("al resolver con ocultar, la publicación desaparece de la cartelera y sigue en la base")
    void alResolverDesapareceDeLaCarteleraYSigueEnLaBase() throws Exception {
        long id = publicaciones.visible("Estafa", FECHA);

        publicar(casoResuelto(id));
        esperarOculta(id);

        mvc.perform(get("/api/publicaciones").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + TokensDePrueba.de(UUID.randomUUID().toString(), Roles.AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos", hasSize(0)));
    }

    @Test
    @DisplayName("el mismo evento dos veces no cambia el resultado ni va a fallidos")
    void elMismoEventoDosVeces() {
        long id = publicaciones.visible("Estafa", FECHA);
        long centinela = publicaciones.visible("Otra", FECHA.plusMinutes(1));
        Map<String, Object> evento = casoResuelto(id);

        publicar(evento);
        publicar(evento);
        // Con un solo consumidor la cola va en orden: cuando esta queda oculta, las otras ya pasaron.
        publicar(casoResuelto(centinela));
        esperarOculta(centinela);

        assertThat(estado(id)).isEqualTo("OCULTA");
        assertThat(rabbit.receive(RabbitMQConfig.QUEUE_CASO_RESUELTO_FALLIDOS, 500)).isNull();
    }

    @Test
    @DisplayName("una publicación inexistente va a fallidos y no bloquea a la siguiente")
    void unaPublicacionInexistenteVaAFallidos() {
        long id = publicaciones.visible("Estafa", FECHA);

        publicar(casoResuelto(id + 1_000_000));
        publicar(casoResuelto(id));

        Message fallido = rabbit.receive(RabbitMQConfig.QUEUE_CASO_RESUELTO_FALLIDOS, LIMITE.toMillis());
        assertThat(fallido).as("el evento sin publicación debe terminar en la cola de fallidos").isNotNull();
        esperarOculta(id);
    }

    private void publicar(Map<String, Object> payload) {
        rabbit.convertAndSend(RabbitMQConfig.EXCHANGE_NAME, RabbitMQConfig.ROUTING_KEY_CASO_RESUELTO, payload);
    }

    private String estado(long id) {
        return jdbc.queryForObject("select estado from publicaciones where id = ?", String.class, id);
    }

    private void esperarOculta(long id) {
        long limite = System.nanoTime() + LIMITE.toNanos();
        while (System.nanoTime() < limite) {
            if ("OCULTA".equals(estado(id))) {
                return;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                fail("Interrumpido mientras esperaba");
            }
        }
        fail("La publicación " + id + " no quedó oculta en " + LIMITE.toSeconds() + " s");
    }

    /** El evento tal como lo arma PublicadorCasoResuelto en moderacion-service. */
    private static Map<String, Object> casoResuelto(long publicacionId) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("eventId", UUID.randomUUID().toString());
        payload.put("version", 1);
        payload.put("casoId", 7L);
        payload.put("publicacionId", publicacionId);
        payload.put("autorId", "autor-1");
        payload.put("decision", "OCULTAR_PUBLICACION");
        payload.put("moderadorId", "mod-1");
        payload.put("resueltoEn", "2026-12-10T15:00:00Z");
        return payload;
    }
}
