package com.groseritas.publicaciones_service.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.groseritas.publicaciones_service.seguridad.Roles;
import com.groseritas.publicaciones_service.seguridad.TokensDePrueba;
import com.groseritas.publicaciones_service.soporte.ComentariosDePrueba;
import com.groseritas.publicaciones_service.soporte.PublicacionesDePrueba;

/**
 * HU-03 con H2, las migraciones de Flyway y tokens firmados de verdad: el {@code sub} del token es
 * el que decide si la publicación es suya.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TokensDePrueba.Decodificador.class)
class EliminarPublicacionIntegracionTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 12, 1, 8, 30);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private PublicacionesDePrueba publicaciones;
    private ComentariosDePrueba comentarios;
    private final UUID autor = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        publicaciones = new PublicacionesDePrueba(jdbc);
        comentarios = new ComentariosDePrueba(jdbc);
        publicaciones.borrarTodo();
    }

    @Test
    void elAutorLaEliminaY204ConSusComentarios() throws Exception {
        long id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);
        comentarios.insertar(id, "¿Sigue disponible?", FECHA.plusHours(1));
        comentarios.insertar(id, "¿Precio?", FECHA.plusHours(2));

        eliminar(id, TokensDePrueba.de(autor.toString(), Roles.AUTOR)).andExpect(status().isNoContent());

        assertThat(existe(id)).isFalse();
        assertThat(jdbc.queryForObject("select count(*) from comentarios where publicacion_id = ?", Integer.class, id))
                .isZero();
    }

    @Test
    void otroAutorRecibe403GenericoYLaPublicacionSigue() throws Exception {
        long id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);

        eliminar(id, TokensDePrueba.de(UUID.randomUUID().toString(), Roles.AUTOR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("No tiene permiso para realizar esta operación."));

        assertThat(existe(id)).isTrue();
    }

    @Test
    void elIdDeAutorQueVengaEnLaPeticionNoCuenta() throws Exception {
        long id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);

        mvc.perform(delete("/api/publicaciones/{id}", id)
                        .param("autorId", autor.toString())
                        .header("X-Autor-Id", autor.toString())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + TokensDePrueba.de(UUID.randomUUID().toString(), Roles.AUTOR)))
                .andExpect(status().isForbidden());

        assertThat(existe(id)).isTrue();
    }

    @Test
    void elModeradorSinJustificacionRecibe400YNoSeBorra() throws Exception {
        long id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);

        eliminar(id, TokensDePrueba.de(UUID.randomUUID().toString(), Roles.MODERADOR))
                .andExpect(status().isBadRequest());

        assertThat(existe(id)).isTrue();
    }

    @Test
    void siNoExisteResponde404() throws Exception {
        eliminar(999_999, TokensDePrueba.de(autor.toString(), Roles.AUTOR))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void unaOcultaPorModeracionRespondeComoSiNoExistieraYNoSeBorra() throws Exception {
        long id = publicaciones.insertar("Retirada", "GENERAL", autor, "OCULTA", FECHA);

        eliminar(id, TokensDePrueba.de(autor.toString(), Roles.AUTOR)).andExpect(status().isNotFound());

        assertThat(existe(id)).isTrue();
    }

    @Test
    void sinToken401() throws Exception {
        long id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);

        mvc.perform(delete("/api/publicaciones/{id}", id)).andExpect(status().isUnauthorized());

        assertThat(existe(id)).isTrue();
    }

    private ResultActions eliminar(long id, String token) throws Exception {
        return mvc.perform(delete("/api/publicaciones/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private boolean existe(long id) {
        return jdbc.queryForObject("select count(*) from publicaciones where id = ?", Integer.class, id) == 1;
    }
}
