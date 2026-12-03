package com.groseritas.publicaciones_service.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.groseritas.publicaciones_service.soporte.PublicacionesDePrueba;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CarteleraControllerIntegracionTest {

    private static final LocalDateTime BASE = LocalDateTime.of(2026, 12, 1, 8, 0);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private PublicacionesDePrueba datos;

    @BeforeEach
    void preparar() {
        datos = new PublicacionesDePrueba(jdbc);
        datos.borrarTodo();
    }

    @Test
    void entregaLaPrimeraPaginaYUnCursorQueTraeLaSiguiente() throws Exception {
        for (int i = 0; i < 25; i++) {
            datos.visible("Anuncio " + i, BASE.plusMinutes(i));
        }

        String cuerpo = mvc.perform(get("/api/publicaciones").with(autor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos", hasSize(20)))
                .andExpect(jsonPath("$.elementos[0].titulo").value("Anuncio 24"))
                .andExpect(jsonPath("$.elementos[0].cuerpo").doesNotExist())
                .andExpect(jsonPath("$.siguienteCursor").isString())
                .andReturn().getResponse().getContentAsString();
        JsonNode primera = JsonMapper.builder().build().readTree(cuerpo);

        mvc.perform(get("/api/publicaciones").param("cursor", primera.get("siguienteCursor").asString())
                        .with(autor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos", hasSize(5)))
                .andExpect(jsonPath("$.elementos[0].titulo").value("Anuncio 4"))
                .andExpect(jsonPath("$.siguienteCursor").value(nullValue()));
    }

    @Test
    void filtraPorCategoriaYAutor() throws Exception {
        UUID ana = UUID.randomUUID();
        datos.insertar("Evento de Ana", "EVENTOS", ana, "VISIBLE", BASE);
        datos.insertar("Venta de Ana", "COMPRA_VENTA", ana, "VISIBLE", BASE);
        datos.insertar("Evento de otro", "EVENTOS", UUID.randomUUID(), "VISIBLE", BASE);

        mvc.perform(get("/api/publicaciones").param("categoria", "eventos").param("autorId", ana.toString())
                        .with(autor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos", hasSize(1)))
                .andExpect(jsonPath("$.elementos[0].titulo").value("Evento de Ana"));
    }

    @Test
    void unCursorAlteradoResponde400ConProblemDetail() throws Exception {
        mvc.perform(get("/api/publicaciones").param("cursor", "no-lo-emitio-el-servicio").with(autor()))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("El cursor de la cartelera no es válido"));
    }

    @Test
    void unTamanoFueraDeRangoResponde400() throws Exception {
        mvc.perform(get("/api/publicaciones").param("tamano", "500").with(autor()))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void unaCategoriaQueNoExisteResponde400() throws Exception {
        mvc.perform(get("/api/publicaciones").param("categoria", "DEPORTES").with(autor()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void sinPublicacionesDevuelveUnaPaginaVacia() throws Exception {
        mvc.perform(get("/api/publicaciones").with(autor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos", hasSize(0)))
                .andExpect(jsonPath("$.siguienteCursor").value(nullValue()));
    }

    private static RequestPostProcessor autor() {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_autor"));
    }
}
