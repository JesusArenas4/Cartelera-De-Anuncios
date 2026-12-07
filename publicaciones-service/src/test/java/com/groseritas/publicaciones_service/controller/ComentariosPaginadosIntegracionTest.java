package com.groseritas.publicaciones_service.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.groseritas.publicaciones_service.soporte.ComentariosDePrueba;
import com.groseritas.publicaciones_service.soporte.PublicacionesDePrueba;

import jakarta.persistence.EntityManagerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** HU-13. Se llama *IntegracionTest y no *IT porque el pom no tiene failsafe y las *IT no corren. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ComentariosPaginadosIntegracionTest {

    private static final LocalDateTime BASE = LocalDateTime.of(2026, 12, 1, 9, 0);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManagerFactory emf;

    private PublicacionesDePrueba publicaciones;
    private ComentariosDePrueba comentarios;

    @BeforeEach
    void preparar() {
        publicaciones = new PublicacionesDePrueba(jdbc);
        comentarios = new ComentariosDePrueba(jdbc);
        publicaciones.borrarTodo();
    }

    @Test
    void recorreLosComentariosDelMasViejoAlMasNuevoSinRepetirNiSaltarse() throws Exception {
        long publicacion = publicaciones.visible("Vendo bicicleta", BASE);
        long otra = publicaciones.visible("Otra", BASE);
        List<Long> esperados = new ArrayList<>();
        for (int i = 0; i < 45; i++) {
            // De a tres por minuto: el id desempata.
            esperados.add(comentarios.insertar(publicacion, "Comentario " + i, BASE.plusMinutes(i / 3)));
            comentarios.insertar(otra, "De otra " + i, BASE.plusMinutes(i / 3));
        }

        List<Long> recorridos = new ArrayList<>();
        String cursor = null;
        int paginas = 0;
        do {
            var peticion = get("/api/publicaciones/{id}/comentarios", publicacion).param("tamano", "20")
                    .with(usuario("ROLE_autor"));
            if (cursor != null) {
                peticion.param("cursor", cursor);
            }
            JsonNode pagina = JSON.readTree(mvc.perform(peticion).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString());
            pagina.get("elementos").forEach(c -> recorridos.add(c.get("id").asLong()));
            cursor = pagina.get("siguienteCursor").isNull() ? null : pagina.get("siguienteCursor").asString();
            paginas++;
        } while (cursor != null);

        assertThat(paginas).isEqualTo(3);
        assertThat(recorridos).containsExactlyElementsOf(esperados);
    }

    @Test
    void elModeradorTambienLosLee() throws Exception {
        long publicacion = publicaciones.visible("Vendo bicicleta", BASE);
        comentarios.insertar(publicacion, "Hola", BASE);

        mvc.perform(get("/api/publicaciones/{id}/comentarios", publicacion).with(usuario("ROLE_moderador")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos", hasSize(1)))
                .andExpect(jsonPath("$.elementos[0].texto").value("Hola"))
                .andExpect(jsonPath("$.siguienteCursor").value(nullValue()));
    }

    @Test
    void losDeUnaPublicacionOcultaOInexistenteResponden404() throws Exception {
        long oculta = publicaciones.oculta("Retirada", BASE);
        comentarios.insertar(oculta, "No debería verse", BASE);

        mvc.perform(get("/api/publicaciones/{id}/comentarios", oculta).with(usuario("ROLE_autor")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/publicaciones/{id}/comentarios", 999_999).with(usuario("ROLE_autor")))
                .andExpect(status().isNotFound());
    }

    @Test
    void unCursorAlteradoResponde400() throws Exception {
        long publicacion = publicaciones.visible("Vendo bicicleta", BASE);

        mvc.perform(get("/api/publicaciones/{id}/comentarios", publicacion).param("cursor", "xyz")
                        .with(usuario("ROLE_autor")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El cursor de paginación no es válido"));
    }

    @Test
    void elNumeroDeConsultasNoCreceConLosComentarios() throws Exception {
        long pocos = publicaciones.visible("Con 2 comentarios", BASE);
        long muchos = publicaciones.visible("Con 50 comentarios", BASE);
        for (int i = 0; i < 2; i++) {
            comentarios.insertar(pocos, "c" + i, BASE.plusMinutes(i));
        }
        for (int i = 0; i < 50; i++) {
            comentarios.insertar(muchos, "c" + i, BASE.plusMinutes(i));
        }

        long conPocos = consultasAlListar(pocos);
        long conMuchos = consultasAlListar(muchos);

        assertThat(conMuchos).isEqualTo(conPocos);
        // ¿Está visible? y la página: nada más.
        assertThat(conMuchos).isEqualTo(2);
    }

    private long consultasAlListar(long publicacion) throws Exception {
        Statistics estadisticas = emf.unwrap(SessionFactory.class).getStatistics();
        estadisticas.clear();
        mvc.perform(get("/api/publicaciones/{id}/comentarios", publicacion).param("tamano", "50")
                        .with(usuario("ROLE_autor")))
                .andExpect(status().isOk());
        return estadisticas.getPrepareStatementCount();
    }

    private static RequestPostProcessor usuario(String rol) {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString()))
                .authorities(new SimpleGrantedAuthority(rol));
    }
}
