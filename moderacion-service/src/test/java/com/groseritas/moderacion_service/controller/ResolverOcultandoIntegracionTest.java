package com.groseritas.moderacion_service.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.groseritas.moderacion_service.config.RabbitMQConfig;
import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.dominio.resolucion.Decision;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.RegistroDecisionRepositorio;
import com.groseritas.moderacion_service.seguridad.Roles;
import com.groseritas.moderacion_service.seguridad.TokensDePrueba;

/** Resolver un caso ocultando la publicación (HU-18): queda registrado y sale CasoResuelto. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TokensDePrueba.Decodificador.class)
class ResolverOcultandoIntegracionTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private CasoRepositorio casos;
    @Autowired
    private RegistroDecisionRepositorio registro;
    @MockitoBean
    private RabbitTemplate rabbit;

    private Long casoId;

    @BeforeEach
    void preparar() {
        casos.deleteAll();
        casoId = casos.save(CasoEntidad.marcado(100L, "autor-1", "Es una estafa",
                List.of(new Evidencia("R-001", "estafa", "fraude", 7, 13)), Instant.now())).getId();
    }

    @Test
    @DisplayName("Ocultar cierra el caso, queda en el registro y emite CasoResuelto con la publicación")
    @SuppressWarnings("unchecked")
    void ocultarCierraElCasoYAvisa() throws Exception {
        resolver(Roles.MODERADOR)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("OCULTAR_PUBLICACION"));

        assertThat(casos.findById(casoId).orElseThrow().getEstado()).isEqualTo(EstadoCaso.RESUELTO);
        assertThat(registro.findByCasoId(casoId)).singleElement()
                .satisfies(fila -> assertThat(fila.aDominio().decision()).isEqualTo(Decision.OCULTAR_PUBLICACION));

        ArgumentCaptor<Object> evento = ArgumentCaptor.forClass(Object.class);
        verify(rabbit).convertAndSend(eq(RabbitMQConfig.EXCHANGE_NAME),
                eq(RabbitMQConfig.ROUTING_KEY_CASO_RESUELTO), evento.capture());
        // Los campos que lee ConsumidorCasoResuelto en publicaciones-service.
        assertThat((Map<String, Object>) evento.getValue())
                .containsEntry("version", 1)
                .containsEntry("publicacionId", 100L)
                .containsEntry("decision", "OCULTAR_PUBLICACION")
                .containsKey("eventId");
    }

    @Test
    @DisplayName("Un autor no puede ocultar: 403 y no sale ningún evento")
    void unAutorNoPuedeOcultar() throws Exception {
        resolver(Roles.AUTOR).andExpect(status().isForbidden());

        assertThat(casos.findById(casoId).orElseThrow().getEstado()).isEqualTo(EstadoCaso.PENDIENTE);
        verify(rabbit, never()).convertAndSend(any(String.class), any(String.class), any(Object.class));
    }

    private ResultActions resolver(String rol) throws Exception {
        return mvc.perform(post("/api/casos/{id}/resolucion", casoId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("persona-1", rol))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"decision":"OCULTAR_PUBLICACION","justificacion":"Es una estafa confirmada"}"""));
    }
}
