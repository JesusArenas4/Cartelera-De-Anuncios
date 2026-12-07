package com.groseritas.moderacion_service.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.dominio.caso.Reporte;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.seguridad.Roles;
import com.groseritas.moderacion_service.seguridad.TokensDePrueba;

/** GET /api/casos/{id} (HU-16) con H2 y tokens firmados: las tres evidencias juntas, 404 y 403 al autor. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TokensDePrueba.Decodificador.class)
class DetalleCasoIntegracionTest {

    static final Instant BASE = Instant.parse("2026-12-07T08:00:00Z");
    static final String TEXTO = "Gana dinero\nEstafa segura, deposita ya";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private CasoRepositorio casos;

    @BeforeEach
    void limpiar() {
        casos.deleteAll();
    }

    @Test
    void elModeradorVeJuntosElTextoLosMotivosQuienReportoYLosTerminos() throws Exception {
        Long id = casoConLasTresEvidencias();

        mvc.perform(comoModerador(get("/api/casos/{id}", id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.publicacionId").value(100))
                .andExpect(jsonPath("$.autorId").value("autor-1"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                // El texto copiado
                .andExpect(jsonPath("$.texto").value(TEXTO))
                // Los motivos y quién reportó
                .andExpect(jsonPath("$.cantidadReportes").value(2))
                .andExpect(jsonPath("$.reportes[0].reportanteId").value("reportante-1"))
                .andExpect(jsonPath("$.reportes[0].motivo").value("Es una estafa"))
                .andExpect(jsonPath("$.reportes[1].reportanteId").value("reportante-2"))
                .andExpect(jsonPath("$.reportes[1].motivo").value("Pide dinero por adelantado"))
                // Los términos marcados, con su posición sobre el texto
                .andExpect(jsonPath("$.evidencias[0].termino").value("estafa"))
                .andExpect(jsonPath("$.evidencias[0].categoriaSenal").value("fraude"))
                .andExpect(jsonPath("$.evidencias[0].inicio").value(12))
                .andExpect(jsonPath("$.evidencias[0].fin").value(18))
                .andExpect(jsonPath("$.evidencias[1].termino").value("deposita"))
                .andExpect(jsonPath("$.evidencias[1].inicio").value(27))
                .andExpect(jsonPath("$.evidencias[1].fin").value(35));
    }

    @Test
    void unCasoInexistenteResponde404ConProblemDetail() throws Exception {
        mvc.perform(comoModerador(get("/api/casos/{id}", 999_999)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("No existe el caso 999999"));
    }

    @Test
    void unAutorRecibe403SinVerNadaDelCaso() throws Exception {
        Long id = casoConLasTresEvidencias();

        mvc.perform(comoAutor(get("/api/casos/{id}", id)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("No tiene permiso para realizar esta operación."))
                .andExpect(jsonPath("$.texto").doesNotExist())
                .andExpect(jsonPath("$.reportes").doesNotExist());
    }

    @Test
    void elAutorRecibeEl403MismoSiElCasoNoExiste() throws Exception {
        // Un 404 para el autor revelaría qué casos existen.
        mvc.perform(comoAutor(get("/api/casos/{id}", 999_999)))
                .andExpect(status().isForbidden());
    }

    @Test
    void sinToken401() throws Exception {
        mvc.perform(get("/api/casos/{id}", 1)).andExpect(status().isUnauthorized());
    }

    private Long casoConLasTresEvidencias() {
        CasoEntidad caso = CasoEntidad.marcado(100L, "autor-1", TEXTO, List.of(
                new Evidencia("R-1", "estafa", "fraude", 12, 18),
                new Evidencia("R-2", "deposita", "fraude", 27, 35)), BASE);
        caso.agregarReporte(new Reporte("reportante-1", "Es una estafa", BASE.plusSeconds(10)));
        caso.agregarReporte(new Reporte("reportante-2", "Pide dinero por adelantado", BASE.plusSeconds(20)));
        return casos.save(caso).getId();
    }

    private static MockHttpServletRequestBuilder comoModerador(MockHttpServletRequestBuilder peticion) {
        return peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("mod-1", Roles.MODERADOR));
    }

    private static MockHttpServletRequestBuilder comoAutor(MockHttpServletRequestBuilder peticion) {
        return peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("autor-1", Roles.AUTOR));
    }
}
