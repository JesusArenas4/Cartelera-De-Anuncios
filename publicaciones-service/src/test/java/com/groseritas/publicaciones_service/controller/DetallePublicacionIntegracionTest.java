package com.groseritas.publicaciones_service.controller;

import static org.assertj.core.api.Assertions.assertThat;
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

/** HU-11. Se llama *IntegracionTest y no *IT porque el pom no tiene failsafe y las *IT no corren. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DetallePublicacionIntegracionTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 12, 1, 8, 30);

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
    void entregaElDetalleConElCuerpo200() throws Exception {
        UUID autor = UUID.randomUUID();
        long id = datos.insertar("Clases de guitarra", "SERVICIOS", autor, "VISIBLE", FECHA);

        mvc.perform(get("/api/publicaciones/{id}", id).with(usuario("ROLE_autor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.titulo").value("Clases de guitarra"))
                .andExpect(jsonPath("$.cuerpo").value("Cuerpo de Clases de guitarra"))
                .andExpect(jsonPath("$.categoria").value("SERVICIOS"))
                .andExpect(jsonPath("$.autorId").value(autor.toString()));
    }

    @Test
    void unaQueNoExisteResponde404ConProblemDetail() throws Exception {
        mvc.perform(get("/api/publicaciones/{id}", 999_999).with(usuario("ROLE_autor")))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("La publicación no existe"));
    }

    @Test
    void unaOcultaRespondeIgualQueUnaQueNoExiste() throws Exception {
        long oculta = datos.oculta("Retirada por moderación", FECHA);
        long inexistente = oculta + 1_000;

        JsonNode deLaOculta = problema(oculta);
        JsonNode deLaInexistente = problema(inexistente);

        // Todo igual salvo instance, que es la ruta pedida.
        for (String campo : new String[] { "type", "title", "status", "detail" }) {
            assertThat(deLaOculta.get(campo)).as(campo).isEqualTo(deLaInexistente.get(campo));
        }
        assertThat(deLaOculta.toString()).doesNotContain("Retirada");
    }

    private JsonNode problema(long id) throws Exception {
        String cuerpo = mvc.perform(get("/api/publicaciones/{id}", id).with(usuario("ROLE_autor")))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        return JsonMapper.builder().build().readTree(cuerpo);
    }

    @Test
    void elModeradorTampocoLaVePorEsteEndpoint() throws Exception {
        long oculta = datos.oculta("Retirada por moderación", FECHA);

        mvc.perform(get("/api/publicaciones/{id}", oculta).with(usuario("ROLE_moderador")))
                .andExpect(status().isNotFound());
    }

    @Test
    void unIdQueNoEsNumeroResponde400() throws Exception {
        mvc.perform(get("/api/publicaciones/{id}", "abc").with(usuario("ROLE_autor")))
                .andExpect(status().isBadRequest());
    }

    private static RequestPostProcessor usuario(String rol) {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString()))
                .authorities(new SimpleGrantedAuthority(rol));
    }
}
