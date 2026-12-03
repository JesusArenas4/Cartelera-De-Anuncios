package com.groseritas.publicaciones_service.controller;

import com.groseritas.publicaciones_service.repository.PublicacionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PublicacionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PublicacionRepository publicacionRepository;

    @BeforeEach
    void limpiar() {
        publicacionRepository.deleteAll();
    }

    @Test
    @DisplayName("POST /publicaciones responde 201 y toma el autor exclusivamente del JWT")
    void creaPublicacionConAutorDelToken() throws Exception {
        UUID autorReal = UUID.randomUUID();
        UUID autorSuplantado = UUID.randomUUID();

        String body = """
                {
                  "titulo": "Monitor 24 pulgadas en venta",
                  "cuerpo": "Poco uso, entrega en el campus",
                  "categoria": "COMPRA_VENTA",
                  "autorId": "%s"
                }
                """.formatted(autorSuplantado);

        mockMvc.perform(post("/publicaciones")
                        .with(jwt().jwt(token -> token.subject(autorReal.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.titulo").value("Monitor 24 pulgadas en venta"))
                .andExpect(jsonPath("$.categoria").value("COMPRA_VENTA"))
                .andExpect(jsonPath("$.autorId").value(autorReal.toString()))
                .andExpect(jsonPath("$.estado").value("VISIBLE"));

        assertThat(publicacionRepository.findAll())
                .hasSize(1)
                .first()
                .extracting("autorId")
                .isEqualTo(autorReal);
    }

    @Test
    @DisplayName("POST /publicaciones con título vacío responde 400 en formato ProblemDetail")
    void tituloVacioResponde400ProblemDetail() throws Exception {
        String body = """
                {
                  "titulo": "   ",
                  "cuerpo": "Contenido válido",
                  "categoria": "ACADEMICO"
                }
                """;

        mockMvc.perform(post("/publicaciones")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.campos[0].campo").value("titulo"));

        assertThat(publicacionRepository.count()).isZero();
    }

    @Test
    @DisplayName("POST /publicaciones con categoría inexistente responde 400 en formato ProblemDetail")
    void categoriaInexistenteResponde400ProblemDetail() throws Exception {
        String body = """
                {
                  "titulo": "Busco grupo de estudio",
                  "cuerpo": "Para el parcial de bases de datos",
                  "categoria": "DEPORTES"
                }
                """;

        mockMvc.perform(post("/publicaciones")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("La categoría 'DEPORTES' no existe."));

        assertThat(publicacionRepository.count()).isZero();
    }

    @Test
    @DisplayName("POST /publicaciones sin token responde 401")
    void sinTokenResponde401() throws Exception {
        String body = """
                {
                  "titulo": "Anuncio sin autenticar",
                  "cuerpo": "Cuerpo",
                  "categoria": "GENERAL"
                }
                """;

        mockMvc.perform(post("/publicaciones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
    }
}