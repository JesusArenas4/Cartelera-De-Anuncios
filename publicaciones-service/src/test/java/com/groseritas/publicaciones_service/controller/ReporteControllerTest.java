package com.groseritas.publicaciones_service.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.event.PublicacionReportadaEvent;
import com.groseritas.publicaciones_service.messaging.PublicacionEventPublisher;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;

/** POST /api/publicaciones/{id}/reportes (HU-07) con H2 y el broker simulado. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReporteControllerTest {

    private static final String MOTIVO = "{\"motivo\": \"Es spam\"}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PublicacionRepository publicaciones;

    @MockitoBean
    private PublicacionEventPublisher eventos;

    private final UUID autor = UUID.randomUUID();
    private final UUID reportante = UUID.randomUUID();
    private Long publicacionId;

    private static RequestPostProcessor conRol(UUID sub, String rol) {
        return jwt().jwt(token -> token.subject(sub.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    @BeforeEach
    void guardarPublicacion() {
        publicaciones.deleteAll();
        publicacionId = publicaciones
                .save(Publicacion.crear("Monitor en venta", "Poco uso", Categoria.COMPRA_VENTA, autor))
                .getId();
    }

    @Test
    @DisplayName("un autor reporta una publicación ajena: 202, confirmación y evento emitido")
    void reporteAjenoResponde202YEmiteElEvento() throws Exception {
        mockMvc.perform(post("/api/publicaciones/{id}/reportes", publicacionId)
                        .with(conRol(reportante, "autor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(MOTIVO))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.publicacionId").value(publicacionId))
                .andExpect(jsonPath("$.estado").value("RECIBIDO"));

        ArgumentCaptor<PublicacionReportadaEvent> captura = ArgumentCaptor.forClass(PublicacionReportadaEvent.class);
        verify(eventos).publicarEventoReporte(captura.capture());
        assertThat(captura.getValue().reportanteId()).isEqualTo(reportante.toString());
        assertThat(captura.getValue().autorPublicacionId()).isEqualTo(autor.toString());
        assertThat(captura.getValue().motivo()).isEqualTo("Es spam");
    }

    @Test
    @DisplayName("la respuesta pública no contiene el identificador de quien reportó")
    void laRespuestaNoRevelaQuienReporto() throws Exception {
        MvcResult resultado = mockMvc.perform(post("/api/publicaciones/{id}/reportes", publicacionId)
                        .with(conRol(reportante, "autor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(MOTIVO))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.reportanteId").doesNotExist())
                .andReturn();

        assertThat(resultado.getResponse().getContentAsString()).doesNotContain(reportante.toString());
    }

    @Test
    @DisplayName("el reportante sale del token: un reportanteId en el cuerpo se ignora")
    void elReportanteSeTomaDelToken() throws Exception {
        UUID suplantado = UUID.randomUUID();

        mockMvc.perform(post("/api/publicaciones/{id}/reportes", publicacionId)
                        .with(conRol(reportante, "autor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"Es spam\", \"reportanteId\": \"" + suplantado + "\"}"))
                .andExpect(status().isAccepted());

        ArgumentCaptor<PublicacionReportadaEvent> captura = ArgumentCaptor.forClass(PublicacionReportadaEvent.class);
        verify(eventos).publicarEventoReporte(captura.capture());
        assertThat(captura.getValue().reportanteId()).isEqualTo(reportante.toString());
    }

    @Test
    @DisplayName("reportar la propia publicación responde 400 en ProblemDetail y no emite nada")
    void reportarLaPropiaResponde400() throws Exception {
        mockMvc.perform(post("/api/publicaciones/{id}/reportes", publicacionId)
                        .with(conRol(autor, "autor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(MOTIVO))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("No puede reportar su propia publicación."));

        verify(eventos, never()).publicarEventoReporte(any());
    }

    @Test
    @DisplayName("un motivo vacío responde 400 con el campo inválido")
    void motivoVacioResponde400() throws Exception {
        mockMvc.perform(post("/api/publicaciones/{id}/reportes", publicacionId)
                        .with(conRol(reportante, "autor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("motivo"));

        verify(eventos, never()).publicarEventoReporte(any());
    }

    @Test
    @DisplayName("un motivo de más de 500 caracteres responde 400")
    void motivoLargoResponde400() throws Exception {
        mockMvc.perform(post("/api/publicaciones/{id}/reportes", publicacionId)
                        .with(conRol(reportante, "autor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\": \"" + "a".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("motivo"));
    }

    @Test
    @DisplayName("una publicación que no existe responde 404")
    void publicacionInexistenteResponde404() throws Exception {
        mockMvc.perform(post("/api/publicaciones/{id}/reportes", publicacionId + 1000)
                        .with(conRol(reportante, "autor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(MOTIVO))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        verify(eventos, never()).publicarEventoReporte(any());
    }

    @Test
    @DisplayName("si RabbitMQ no responde, el reporte falla con 503 en lugar de perderse")
    void brokerCaidoResponde503() throws Exception {
        doThrow(new AmqpConnectException(new RuntimeException("sin conexión")))
                .when(eventos).publicarEventoReporte(any());

        mockMvc.perform(post("/api/publicaciones/{id}/reportes", publicacionId)
                        .with(conRol(reportante, "autor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(MOTIVO))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @DisplayName("sin token responde 401")
    void sinTokenResponde401() throws Exception {
        mockMvc.perform(post("/api/publicaciones/{id}/reportes", publicacionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(MOTIVO))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("un moderador no reporta: 403")
    void moderadorResponde403() throws Exception {
        mockMvc.perform(post("/api/publicaciones/{id}/reportes", publicacionId)
                        .with(conRol(UUID.randomUUID(), "moderador"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(MOTIVO))
                .andExpect(status().isForbidden());

        verify(eventos, never()).publicarEventoReporte(any());
    }
}
