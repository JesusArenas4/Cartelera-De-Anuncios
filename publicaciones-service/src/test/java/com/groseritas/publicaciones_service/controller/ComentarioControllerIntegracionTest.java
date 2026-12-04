package com.groseritas.publicaciones_service.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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

/** HU-12. Se llama *IntegracionTest y no *IT porque el pom no tiene failsafe y las *IT no corren. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ComentarioControllerIntegracionTest {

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
    void comentaYResponde201ConElAutorDelToken() throws Exception {
        long publicacion = datos.visible("Vendo bicicleta", FECHA);
        UUID autor = UUID.randomUUID();

        mvc.perform(comentar(publicacion, """
                {"texto": "  ¿Sigue disponible?  ", "autorId": "%s"}""".formatted(UUID.randomUUID()))
                        .with(autor(autor)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/publicaciones/" + publicacion + "/comentarios/")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.publicacionId").value(publicacion))
                .andExpect(jsonPath("$.texto").value("¿Sigue disponible?"))
                .andExpect(jsonPath("$.autorId").value(autor.toString()));

        assertThat(jdbc.queryForObject("select autor_id from comentarios where publicacion_id = ?", UUID.class,
                publicacion)).isEqualTo(autor);
    }

    @Test
    void unComentarioVacioResponde400ConProblemDetail() throws Exception {
        long publicacion = datos.visible("Vendo bicicleta", FECHA);

        mvc.perform(comentar(publicacion, "{\"texto\": \"   \"}").with(autor(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("El comentario no puede estar vacío"));

        assertThat(cuantos()).isZero();
    }

    @Test
    void sinCuerpoResponde400() throws Exception {
        long publicacion = datos.visible("Vendo bicicleta", FECHA);

        mvc.perform(post("/api/publicaciones/{id}/comentarios", publicacion)
                        .contentType(MediaType.APPLICATION_JSON).with(autor(UUID.randomUUID())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void enUnaPublicacionQueNoExisteResponde404() throws Exception {
        mvc.perform(comentar(999_999, "{\"texto\": \"Hola\"}").with(autor(UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("La publicación no existe"));
    }

    @Test
    void enUnaPublicacionOcultaResponde404YNoGuarda() throws Exception {
        long oculta = datos.oculta("Retirada", FECHA);

        mvc.perform(comentar(oculta, "{\"texto\": \"Hola\"}").with(autor(UUID.randomUUID())))
                .andExpect(status().isNotFound());

        assertThat(cuantos()).isZero();
    }

    @Test
    void unModeradorNoComenta403() throws Exception {
        long publicacion = datos.visible("Vendo bicicleta", FECHA);

        mvc.perform(comentar(publicacion, "{\"texto\": \"Hola\"}")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_moderador"))))
                .andExpect(status().isForbidden());
    }

    private int cuantos() {
        return jdbc.queryForObject("select count(*) from comentarios", Integer.class);
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder comentar(long id,
            String cuerpo) {
        return post("/api/publicaciones/{id}/comentarios", id).contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private static RequestPostProcessor autor(UUID sub) {
        return jwt().jwt(token -> token.subject(sub.toString())).authorities(new SimpleGrantedAuthority("ROLE_autor"));
    }
}
