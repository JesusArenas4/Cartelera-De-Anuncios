package com.groseritas.moderacion_service.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.groseritas.moderacion_service.aplicacion.ResolucionService;
import com.groseritas.moderacion_service.dominio.caso.Reporte;
import com.groseritas.moderacion_service.dominio.resolucion.Decision;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.RegistroDecisionRepositorio;
import com.groseritas.moderacion_service.seguridad.Roles;
import com.groseritas.moderacion_service.seguridad.TokensDePrueba;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({ TokensDePrueba.Decodificador.class, ResumenIntegracionTest.RelojFijo.class })
class ResumenIntegracionTest {

    static final Instant AHORA = Instant.parse("2026-12-10T15:00:00Z");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private CasoRepositorio casos;
    @Autowired
    private RegistroDecisionRepositorio registro;
    @Autowired
    private ResolucionService resolucion;

    @BeforeEach
    void limpiar() {
        casos.deleteAll();
    }

    @Test
    void sinCasosRespondeCeros() throws Exception {
        long decisionesPrevias = registro.count();

        mvc.perform(get("/api/resumen")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("mod-1", Roles.MODERADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCasos").value(0))
                .andExpect(jsonPath("$.pendientes").value(0))
                .andExpect(jsonPath("$.resueltos").value(0))
                .andExpect(jsonPath("$.totalDecisiones").value(decisionesPrevias))
                .andExpect(jsonPath("$.tiempoPromedioResolucionMinutos").value(0.0))
                .andExpect(jsonPath("$.porMotivo").isEmpty());
    }

    @Test
    void losTotalesCoincidenConLosCasosYElRegistroDeDecisiones() throws Exception {
        long decisionesAntes = registro.count();

        // Caso 1: pendiente, motivo "Spam"
        casos.save(CasoEntidad.reportado(1L, "autor-1", "Promo",
                new Reporte("rep-1", "Spam", AHORA.minusSeconds(1800)), AHORA.minusSeconds(1800)));

        // Caso 2: resuelto 30 minutos después de abrirse, motivo "Spam"
        CasoEntidad caso2 = casos.save(CasoEntidad.reportado(2L, "autor-2", "Promo 2",
                new Reporte("rep-2", "Spam", AHORA.minusSeconds(1800)), AHORA.minusSeconds(1800)));
        resolucion.resolver(caso2.getId(), Decision.SIN_ACCION, "Falso positivo", "mod-1");

        // Caso 3: resuelto 90 minutos después de abrirse, motivo "Fraude"
        CasoEntidad caso3 = casos.save(CasoEntidad.reportado(3L, "autor-3", "Estafa",
                new Reporte("rep-3", "Fraude", AHORA.minusSeconds(5400)), AHORA.minusSeconds(5400)));
        resolucion.resolver(caso3.getId(), Decision.OCULTAR_PUBLICACION, "Estafa confirmada", "mod-1");

        mvc.perform(get("/api/resumen")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("mod-1", Roles.MODERADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCasos").value(3))
                .andExpect(jsonPath("$.pendientes").value(1))
                .andExpect(jsonPath("$.resueltos").value(2))
                .andExpect(jsonPath("$.totalDecisiones").value(decisionesAntes + 2))
                .andExpect(jsonPath("$.tiempoPromedioResolucionMinutos").value(60.0))
                .andExpect(jsonPath("$.porMotivo[0].motivo").value("Spam"))
                .andExpect(jsonPath("$.porMotivo[0].cantidad").value(2))
                .andExpect(jsonPath("$.porMotivo[1].motivo").value("Fraude"))
                .andExpect(jsonPath("$.porMotivo[1].cantidad").value(1));
    }

    @Test
    void autorRecibe403YSinToken401() throws Exception {
        mvc.perform(get("/api/resumen")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("autor-1", Roles.AUTOR)))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/resumen"))
                .andExpect(status().isUnauthorized());
    }

    @TestConfiguration
    static class RelojFijo {
        @Bean
        @Primary
        Clock relojFijo() {
            return Clock.fixed(AHORA, ZoneOffset.UTC);
        }
    }
}