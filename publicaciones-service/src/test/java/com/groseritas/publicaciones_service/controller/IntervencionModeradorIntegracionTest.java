package com.groseritas.publicaciones_service.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.groseritas.publicaciones_service.seguridad.Roles;
import com.groseritas.publicaciones_service.seguridad.TokensDePrueba;
import com.groseritas.publicaciones_service.soporte.PublicacionesDePrueba;

/**
 * HU-22 de punta a punta: el moderador edita o borra lo ajeno solo con justificación (200/204, o
 * 400 sin ella), cada acción queda registrada, y un autor que no es el dueño recibe 403.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TokensDePrueba.Decodificador.class)
class IntervencionModeradorIntegracionTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 12, 1, 8, 30);
    private static final String EDICION = """
            {"titulo":"Bicicleta","cuerpo":"Texto corregido por moderación","categoria":"COMPRA_VENTA"%s}""";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private PublicacionesDePrueba publicaciones;
    private final UUID autor = UUID.randomUUID();
    private final String moderador = UUID.randomUUID().toString();

    @BeforeEach
    void preparar() {
        publicaciones = new PublicacionesDePrueba(jdbc);
        publicaciones.borrarTodo();
        jdbc.update("delete from intervenciones_moderador");
    }

    @Test
    void elModeradorEditaLoAjenoConJustificacionY200ConRegistro() throws Exception {
        long id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);

        editar(id, moderadorToken(), ",\"justificacion\":\"Tenía un teléfono personal\"")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cuerpo").value("Texto corregido por moderación"));

        assertThat(jdbc.queryForObject("select cuerpo from publicaciones where id = ?", String.class, id))
                .isEqualTo("Texto corregido por moderación");
        Map<String, Object> registro = unicoRegistro(id);
        assertThat(registro.get("accion")).isEqualTo("EDITAR");
        assertThat(registro.get("moderador_id")).isEqualTo(moderador);
        assertThat(registro.get("justificacion")).isEqualTo("Tenía un teléfono personal");
        assertThat(registro.get("fecha")).isNotNull();
    }

    @Test
    void elModeradorSinJustificacionAlEditarRecibe400YNadaCambia() throws Exception {
        long id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);

        editar(id, moderadorToken(), ",\"justificacion\":\"   \"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La justificación es obligatoria para editar o borrar contenido ajeno"));
        editar(id, moderadorToken(), "").andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("select cuerpo from publicaciones where id = ?", String.class, id))
                .isNotEqualTo("Texto corregido por moderación");
        assertThat(registros(id)).isZero();
    }

    @Test
    void unAutorQueNoEsElDuenoRecibe403AunqueJustifiqueAlEditar() throws Exception {
        long id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);

        editar(id, TokensDePrueba.de(UUID.randomUUID().toString(), Roles.AUTOR), ",\"justificacion\":\"Me pareció mal\"")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("No tiene permiso para realizar esta operación."));

        assertThat(registros(id)).isZero();
    }

    @Test
    void elModeradorBorraLoAjenoConJustificacionY204YElRegistroSobrevive() throws Exception {
        long id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);

        eliminar(id, moderadorToken(), "{\"justificacion\":\"Estafa confirmada\"}")
                .andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("select count(*) from publicaciones where id = ?", Integer.class, id)).isZero();
        Map<String, Object> registro = unicoRegistro(id);
        assertThat(registro.get("accion")).isEqualTo("ELIMINAR");
        assertThat(registro.get("justificacion")).isEqualTo("Estafa confirmada");
    }

    @Test
    void elModeradorSinJustificacionAlBorrarRecibe400YNoSeBorra() throws Exception {
        long id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);

        eliminar(id, moderadorToken(), "{\"justificacion\":\"\"}").andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("select count(*) from publicaciones where id = ?", Integer.class, id)).isOne();
        assertThat(registros(id)).isZero();
    }

    @Test
    void unAutorQueNoEsElDuenoRecibe403AunqueJustifiqueAlBorrar() throws Exception {
        long id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);

        eliminar(id, TokensDePrueba.de(UUID.randomUUID().toString(), Roles.AUTOR), "{\"justificacion\":\"No me gusta\"}")
                .andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject("select count(*) from publicaciones where id = ?", Integer.class, id)).isOne();
        assertThat(registros(id)).isZero();
    }

    @Test
    void elDuenoNoNecesitaJustificarNiDejaRegistro() throws Exception {
        long id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);

        editar(id, TokensDePrueba.de(autor.toString(), Roles.AUTOR), "").andExpect(status().isOk());

        assertThat(registros(id)).isZero();
    }

    private String moderadorToken() {
        return TokensDePrueba.de(moderador, Roles.MODERADOR);
    }

    private ResultActions editar(long id, String token, String extra) throws Exception {
        return mvc.perform(put("/api/publicaciones/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(EDICION.formatted(extra)));
    }

    private ResultActions eliminar(long id, String token, String cuerpo) throws Exception {
        return mvc.perform(delete("/api/publicaciones/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
    }

    private int registros(long id) {
        return jdbc.queryForObject(
                "select count(*) from intervenciones_moderador where publicacion_id = ?", Integer.class, id);
    }

    private Map<String, Object> unicoRegistro(long id) {
        assertThat(registros(id)).isOne();
        return jdbc.queryForMap(
                "select accion, moderador_id, justificacion, fecha from intervenciones_moderador where publicacion_id = ?",
                id);
    }
}
