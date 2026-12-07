package com.groseritas.moderacion_service.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.dominio.caso.Reporte;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.seguridad.Roles;
import com.groseritas.moderacion_service.seguridad.TokensDePrueba;

/** GET /api/casos (HU-15) con H2 y tokens firmados: orden por antigüedad, sin resueltos y 403 al autor. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TokensDePrueba.Decodificador.class)
class CasoControllerIntegracionTest {

    static final Instant BASE = Instant.parse("2026-12-07T08:00:00Z");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private CasoRepositorio casos;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void limpiar() {
        casos.deleteAll();
    }

    @Test
    void listaSoloLosPendientesDelMasAntiguoAlMasReciente() throws Exception {
        // Se guardan desordenados a propósito: el orden lo pone la consulta, no la inserción.
        reportado(300L, BASE.plusSeconds(300));
        marcado(100L, BASE.plusSeconds(100));
        CasoEntidad resuelto = reportado(50L, BASE);
        reportado(200L, BASE.plusSeconds(200));
        resolver(resuelto);

        mvc.perform(comoModerador(get("/api/casos")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos[*].publicacionId").value(contains(100, 200, 300)))
                .andExpect(jsonPath("$.totalPendientes").value(3))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.hayMas").value(false));
    }

    @Test
    void cadaCasoTraeElTextoCopiadoSusReportesYSuEvidencia() throws Exception {
        marcado(100L, BASE);
        reportado(200L, BASE.plusSeconds(1));

        mvc.perform(comoModerador(get("/api/casos")))
                .andExpect(jsonPath("$.elementos[0].texto").value("Gana dinero\nEstafa segura"))
                .andExpect(jsonPath("$.elementos[0].evidencias[0].termino").value("estafa"))
                .andExpect(jsonPath("$.elementos[0].evidencias[0].categoriaSenal").value("fraude"))
                .andExpect(jsonPath("$.elementos[0].cantidadReportes").value(0))
                .andExpect(jsonPath("$.elementos[1].cantidadReportes").value(1))
                .andExpect(jsonPath("$.elementos[1].reportes[0].motivo").value("Es spam"))
                .andExpect(jsonPath("$.elementos[1].evidencias", hasSize(0)));
    }

    @Test
    void laColaNoRevelaQuienReporto() throws Exception {
        reportado(200L, BASE);

        String cuerpo = mvc.perform(comoModerador(get("/api/casos")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(cuerpo).doesNotContain("reportante-secreto").doesNotContain("reportanteId");
    }

    @Test
    void paginaPorAntiguedad() throws Exception {
        for (int i = 0; i < 5; i++) {
            reportado(100L + i, BASE.plusSeconds(i));
        }

        mvc.perform(comoModerador(get("/api/casos").param("pagina", "1").param("tamano", "2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos[*].publicacionId").value(contains(102, 103)))
                .andExpect(jsonPath("$.totalPendientes").value(5))
                .andExpect(jsonPath("$.hayMas").value(true));
    }

    @Test
    void unAutorRecibe403() throws Exception {
        reportado(200L, BASE);

        mvc.perform(get("/api/casos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("autor-1", Roles.AUTOR)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.elementos").doesNotExist())
                .andExpect(jsonPath("$.detail").value("No tiene permiso para realizar esta operación."));
    }

    @Test
    void sinToken401() throws Exception {
        mvc.perform(get("/api/casos")).andExpect(status().isUnauthorized());
    }

    @Test
    void unTamanoFueraDeRangoEs400ConProblemDetail() throws Exception {
        mvc.perform(comoModerador(get("/api/casos").param("tamano", "0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("El tamaño de página debe estar entre 1 y 50"));
    }

    @Test
    void unaPaginaNegativaEs400() throws Exception {
        mvc.perform(comoModerador(get("/api/casos").param("pagina", "-1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La página no puede ser negativa"));
    }

    private CasoEntidad reportado(Long publicacionId, Instant creadoEn) {
        return casos.save(CasoEntidad.reportado(publicacionId, "autor-1", "Título\nCuerpo",
                new Reporte("reportante-secreto", "Es spam", creadoEn), creadoEn));
    }

    private CasoEntidad marcado(Long publicacionId, Instant creadoEn) {
        return casos.save(CasoEntidad.marcado(publicacionId, "autor-1", "Gana dinero\nEstafa segura",
                List.of(new Evidencia("R-1", "estafa", "fraude", 12, 18)), creadoEn));
    }

    /** Resolver llega con HU-17; aquí basta con cambiar el estado en la base. */
    private void resolver(CasoEntidad caso) {
        jdbc.update("update caso set estado = 'RESUELTO' where id = ?", caso.getId());
    }

    private static MockHttpServletRequestBuilder comoModerador(MockHttpServletRequestBuilder peticion) {
        return peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("mod-1", Roles.MODERADOR));
    }
}
