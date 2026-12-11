package com.groseritas.publicaciones_service.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import com.groseritas.publicaciones_service.soporte.PublicacionesDePrueba;

/**
 * HU-21 de punta a punta: el moderador ve la publicación oculta (200); el autor recibe 403, incluso
 * si la oculta es suya, y lo oculto sigue sin aparecer por el detalle de siempre.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TokensDePrueba.Decodificador.class)
class ConsultaOcultaIntegracionTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 12, 1, 8, 30);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private PublicacionesDePrueba publicaciones;
    private final UUID autor = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        publicaciones = new PublicacionesDePrueba(jdbc);
        publicaciones.borrarTodo();
    }

    @Test
    void elModeradorVeLaOculta200() throws Exception {
        long id = publicaciones.insertar("Retirada", "GENERAL", autor, "OCULTA", FECHA);

        consultar(id, TokensDePrueba.de(UUID.randomUUID().toString(), Roles.MODERADOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.titulo").value("Retirada"))
                .andExpect(jsonPath("$.estado").value("OCULTA"))
                .andExpect(jsonPath("$.autorId").value(autor.toString()));
    }

    @Test
    void elAutorRecibe403GenericoAunqueLaOcultaSeaSuya() throws Exception {
        long id = publicaciones.insertar("Retirada", "GENERAL", autor, "OCULTA", FECHA);

        consultar(id, TokensDePrueba.de(autor.toString(), Roles.AUTOR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("No tiene permiso para realizar esta operación."));
    }

    @Test
    void elAutorRecibeEl403TambienSiNoExisteParaNoEnumerar() throws Exception {
        consultar(999_999, TokensDePrueba.de(autor.toString(), Roles.AUTOR)).andExpect(status().isForbidden());
    }

    @Test
    void unaVisibleNoSaleComoOculta404() throws Exception {
        long id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);

        consultar(id, TokensDePrueba.de(UUID.randomUUID().toString(), Roles.MODERADOR))
                .andExpect(status().isNotFound());
    }

    @Test
    void siNoExiste404ParaElModerador() throws Exception {
        consultar(999_999, TokensDePrueba.de(UUID.randomUUID().toString(), Roles.MODERADOR))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void sinToken401() throws Exception {
        long id = publicaciones.insertar("Retirada", "GENERAL", autor, "OCULTA", FECHA);

        mvc.perform(get("/api/publicaciones/ocultas/{id}", id)).andExpect(status().isUnauthorized());
    }

    private ResultActions consultar(long id, String token) throws Exception {
        return mvc.perform(get("/api/publicaciones/ocultas/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
