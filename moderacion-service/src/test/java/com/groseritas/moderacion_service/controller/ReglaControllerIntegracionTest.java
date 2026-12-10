package com.groseritas.moderacion_service.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.groseritas.moderacion_service.aplicacion.MarcadoService;
import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.event.PublicacionCreadaEvent;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.EventoProcesadoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.ReglaMarcadoRepositorio;
import com.groseritas.moderacion_service.seguridad.Roles;
import com.groseritas.moderacion_service.seguridad.TokensDePrueba;
import com.jayway.jsonpath.JsonPath;

/**
 * /api/reglas (HU-23) con H2 y tokens firmados: alta, duplicado y desactivación, y que lo que el
 * moderador cambia es lo que el marcado automático aplica a las publicaciones nuevas.
 *
 * Las reglas iniciales (R-001 a R-008) se dejan como están; cada prueba borra las que agregó.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TokensDePrueba.Decodificador.class)
class ReglaControllerIntegracionTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ReglaMarcadoRepositorio reglas;
    @Autowired
    private MarcadoService marcado;
    @Autowired
    private CasoRepositorio casos;
    @Autowired
    private EventoProcesadoRepositorio eventos;

    private final List<String> agregadas = new ArrayList<>();

    @BeforeEach
    void limpiar() {
        casos.deleteAll();
        eventos.deleteAllInBatch();
    }

    @AfterEach
    void borrarLasAgregadas() {
        reglas.deleteAllById(agregadas);
        casos.deleteAll();
        eventos.deleteAllInBatch();
    }

    @Test
    void elModeradorConsultaLasReglasInicialesConSuEstado() throws Exception {
        mvc.perform(comoModerador(get("/api/reglas")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == 'R-001')].termino").value("estafa"))
                .andExpect(jsonPath("$[?(@.id == 'R-001')].categoriaSenal").value("fraude"))
                .andExpect(jsonPath("$[?(@.id == 'R-001')].activa").value(true));
    }

    @Test
    void alAgregarUnaReglaQuedaActivaNormalizadaYMarcaLasPublicacionesNuevas() throws Exception {
        String id = idDe(agregar("  Pago   por ADELANTADO ", "Fraude")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(matchesPattern("R-[0-9A-F]{8}")))
                .andExpect(jsonPath("$.termino").value("pago por adelantado"))
                .andExpect(jsonPath("$.categoriaSenal").value("fraude"))
                .andExpect(jsonPath("$.activa").value(true)));

        mvc.perform(comoModerador(get("/api/reglas")))
                .andExpect(jsonPath("$[?(@.id == '" + id + "')].termino").value("pago por adelantado"));

        marcado.marcar(evento(300L, "Moto en venta", "Pago por adelantado y te la envío"));

        assertThat(casos.findByPublicacionId(300L)).singleElement()
                .satisfies(caso -> assertThat(caso.getEvidencias())
                        .containsExactly(new Evidencia(id, "pago por adelantado", "fraude", 14, 33)));
    }

    @Test
    void unTerminoQueYaTieneUnaReglaActivaResponde409AunqueCambienMayusculasYTildes() throws Exception {
        agregar("DINERO FACIL", "spam")
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Ya existe una regla activa con el término «dinero facil»"));

        assertThat(reglas.findAll()).filteredOn(r -> r.aDominio().tieneElTermino("dinero facil")).hasSize(1);
    }

    @Test
    void alDesactivarUnaReglaDejaDeMarcarPeroLosCasosYaCreadosConservanSuEvidencia() throws Exception {
        String id = idDe(agregar("ganga increíble", "spam").andExpect(status().isCreated()));
        marcado.marcar(evento(301L, "Ganga increíble", "celular"));

        mvc.perform(comoModerador(post("/api/reglas/{id}/desactivacion", id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.activa").value(false));

        mvc.perform(comoModerador(get("/api/reglas")))
                .andExpect(jsonPath("$[?(@.id == '" + id + "')].activa").value(false));

        marcado.marcar(evento(302L, "Ganga increíble", "otro celular"));
        assertThat(casos.findByPublicacionId(302L)).isEmpty();
        assertThat(casos.findByPublicacionId(301L)).singleElement()
                .satisfies(caso -> assertThat(caso.getEvidencias())
                        .containsExactly(new Evidencia(id, "ganga increible", "spam", 0, 15)));

        // Desactivada, el término se puede volver a agregar como una regla nueva.
        String otra = idDe(agregar("Ganga increíble", "spam").andExpect(status().isCreated()));
        assertThat(otra).isNotEqualTo(id);
    }

    @Test
    void desactivarUnaReglaInexistenteResponde404ConProblemDetail() throws Exception {
        mvc.perform(comoModerador(post("/api/reglas/{id}/desactivacion", "R-NO-EXISTE")))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("No existe la regla R-NO-EXISTE"));
    }

    @Test
    void unTerminoOUnaCategoriaVaciosResponden400ConLosCampos() throws Exception {
        agregar("   ", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[?(@.campo == 'termino')].mensaje").value("El término es obligatorio"))
                .andExpect(jsonPath("$.campos[?(@.campo == 'categoriaSenal')].mensaje")
                        .value("La categoría es obligatoria"));
    }

    @Test
    void unAutorNoPuedeAgregarNiDesactivarReglas() throws Exception {
        mvc.perform(comoAutor(post("/api/reglas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termino\":\"hola\",\"categoriaSenal\":\"spam\"}")))
                .andExpect(status().isForbidden());
        mvc.perform(comoAutor(post("/api/reglas/{id}/desactivacion", "R-001")))
                .andExpect(status().isForbidden());

        assertThat(reglas.findById("R-001")).get().satisfies(r -> assertThat(r.aDominio().activa()).isTrue());
    }

    private ResultActions agregar(String termino, String categoria)
            throws Exception {
        String cuerpo = "{\"termino\":\"" + termino + "\",\"categoriaSenal\":\"" + categoria + "\"}";
        return mvc.perform(comoModerador(post("/api/reglas").contentType(MediaType.APPLICATION_JSON).content(cuerpo)));
    }

    private String idDe(ResultActions respuesta) throws Exception {
        String id = JsonPath.read(respuesta.andReturn().getResponse().getContentAsString(), "$.id");
        agregadas.add(id);
        return id;
    }

    private static PublicacionCreadaEvent evento(long id, String titulo, String cuerpo) {
        return new PublicacionCreadaEvent(id, "autor-1", titulo, cuerpo, "2026-12-10T10:00");
    }

    private static MockHttpServletRequestBuilder comoModerador(MockHttpServletRequestBuilder peticion) {
        return peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("mod-1", Roles.MODERADOR));
    }

    private static MockHttpServletRequestBuilder comoAutor(MockHttpServletRequestBuilder peticion) {
        return peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("autor-1", Roles.AUTOR));
    }
}
