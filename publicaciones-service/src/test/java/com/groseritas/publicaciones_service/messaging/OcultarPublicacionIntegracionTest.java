package com.groseritas.publicaciones_service.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;
import com.groseritas.publicaciones_service.seguridad.Roles;
import com.groseritas.publicaciones_service.seguridad.TokensDePrueba;
import com.groseritas.publicaciones_service.soporte.ComentariosDePrueba;
import com.groseritas.publicaciones_service.soporte.PublicacionesDePrueba;

/**
 * HU-18 con H2 y las migraciones: cuando llega CasoResuelto con OCULTAR_PUBLICACION, la publicación
 * desaparece para todos pero sigue en la base. El paso por RabbitMQ se prueba en
 * {@link CasoResueltoRabbitIntegracionTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TokensDePrueba.Decodificador.class)
class OcultarPublicacionIntegracionTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 12, 1, 8, 30);

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ConsumidorCasoResuelto consumidor;
    @Autowired
    private PublicacionRepository repositorio;
    @Autowired
    private PlatformTransactionManager transacciones;

    private final UUID autor = UUID.randomUUID();
    private PublicacionesDePrueba publicaciones;
    private long id;

    @BeforeEach
    void preparar() {
        publicaciones = new PublicacionesDePrueba(jdbc);
        publicaciones.borrarTodo();
        id = publicaciones.insertar("Bicicleta", "COMPRA_VENTA", autor, "VISIBLE", FECHA);
    }

    @Test
    @DisplayName("Al ocultar, desaparece de la cartelera y del detalle de su autor, y sigue en la base")
    void alOcultarDesapareceYSigueEnLaBase() throws Exception {
        new ComentariosDePrueba(jdbc).insertar(id, "¿Sigue disponible?", FECHA.plusHours(1));
        long otra = publicaciones.insertar("Mesa", "COMPRA_VENTA", autor, "VISIBLE", FECHA);

        consumidor.recibir(casoResuelto("OCULTAR_PUBLICACION"));

        mvc.perform(get("/api/publicaciones").header(HttpHeaders.AUTHORIZATION, delAutor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos", hasSize(1)))
                .andExpect(jsonPath("$.elementos[0].id").value(otra));
        mvc.perform(get("/api/publicaciones").param("autorId", autor.toString())
                        .header(HttpHeaders.AUTHORIZATION, delAutor()))
                .andExpect(jsonPath("$.elementos", hasSize(1)));
        mvc.perform(get("/api/publicaciones/{id}", id).header(HttpHeaders.AUTHORIZATION, delAutor()))
                .andExpect(status().isNotFound());
        assertThat(estadoEnLaBase()).isEqualTo("OCULTA");
        assertThat(jdbc.queryForObject("select count(*) from comentarios where publicacion_id = ?",
                Integer.class, id)).isEqualTo(1);
    }

    @Test
    @DisplayName("El mismo evento dos veces deja el mismo resultado")
    void elMismoEventoDosVeces() {
        Map<String, Object> evento = casoResuelto("OCULTAR_PUBLICACION");

        consumidor.recibir(evento);
        consumidor.recibir(evento);

        assertThat(estadoEnLaBase()).isEqualTo("OCULTA");
    }

    @Test
    @DisplayName("Cerrar sin acción no toca la publicación")
    void sinAccionNoLaToca() {
        consumidor.recibir(casoResuelto("SIN_ACCION"));

        assertThat(estadoEnLaBase()).isEqualTo("VISIBLE");
    }

    @Test
    @DisplayName("El autor no puede editar una publicación oculta: recibe 404")
    void elAutorNoPuedeEditarla() throws Exception {
        consumidor.recibir(casoResuelto("OCULTAR_PUBLICACION"));

        mvc.perform(put("/api/publicaciones/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, delAutor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo":"Otro","cuerpo":"Otro cuerpo","categoria":"GENERAL"}"""))
                .andExpect(status().isNotFound());

        assertThat(estadoEnLaBase()).isEqualTo("OCULTA");
        assertThat(jdbc.queryForObject("select titulo from publicaciones where id = ?", String.class, id))
                .isEqualTo("Bicicleta");
    }

    @Test
    @DisplayName("Una edición en curso mientras se oculta no la devuelve a la cartelera")
    void editarMientrasSeOcultaNoLaDevuelveALaCartelera() {
        TransactionTemplate edicion = new TransactionTemplate(transacciones);
        TransactionTemplate aparte = new TransactionTemplate(transacciones);
        aparte.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        edicion.executeWithoutResult(t -> {
            var leida = repositorio.findById(id).orElseThrow();
            aparte.executeWithoutResult(t2 -> consumidor.recibir(casoResuelto("OCULTAR_PUBLICACION")));
            leida.editar("Título nuevo", "Cuerpo nuevo", Categoria.GENERAL);
        });

        assertThat(estadoEnLaBase()).isEqualTo("OCULTA");
    }

    private Map<String, Object> casoResuelto(String decision) {
        return Map.of("eventId", "e-1", "version", 1, "casoId", 7, "publicacionId", id, "decision", decision);
    }

    private String estadoEnLaBase() {
        return jdbc.queryForObject("select estado from publicaciones where id = ?", String.class, id);
    }

    private String delAutor() {
        return "Bearer " + TokensDePrueba.de(autor.toString(), Roles.AUTOR);
    }
}
