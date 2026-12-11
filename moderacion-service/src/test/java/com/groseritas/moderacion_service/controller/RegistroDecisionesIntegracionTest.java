package com.groseritas.moderacion_service.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.groseritas.moderacion_service.aplicacion.ResolucionService;
import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.dominio.resolucion.Decision;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.RegistroDecisionRepositorio;
import com.groseritas.moderacion_service.seguridad.Roles;
import com.groseritas.moderacion_service.seguridad.TokensDePrueba;

/**
 * GET /api/decisiones (HU-20) con H2 y tokens firmados: tres resoluciones aparecen en el registro
 * con fecha, moderador, decisión, justificación y caso; el autor recibe 403 y no hay forma de
 * editar ni borrar.
 *
 * El registro no se puede vaciar entre pruebas (es de solo inserción) y la base H2 se comparte con
 * otras clases. Por eso el reloj de esta clase está en 2030: sus decisiones son siempre las más
 * recientes y ocupan la primera página.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({ TokensDePrueba.Decodificador.class, RegistroDecisionesIntegracionTest.RelojAjustable.class })
class RegistroDecisionesIntegracionTest {

    static final Instant BASE = Instant.parse("2030-01-01T10:00:00Z");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private CasoRepositorio casos;
    @Autowired
    private RegistroDecisionRepositorio registro;
    @Autowired
    private ResolucionService resolucion;
    @Autowired
    private RelojAjustable.Reloj reloj;

    @Test
    void tresResolucionesAparecenDeLaMasRecienteALaMasAntiguaConTodosSusDatos() throws Exception {
        Long primero = resolverEn(BASE.plusSeconds(1), "mod-1", "Primera: uso literal");
        Long segundo = resolverEn(BASE.plusSeconds(2), "mod-2", "Segunda: es una cita");
        Long tercero = resolverEn(BASE.plusSeconds(3), "mod-1", "Tercera: falso positivo");

        mvc.perform(comoModerador(get("/api/decisiones").param("pagina", "0").param("tamano", "3")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamano").value(3))
                .andExpect(jsonPath("$.elementos.length()").value(3))
                .andExpect(jsonPath("$.elementos[0].casoId").value(tercero))
                .andExpect(jsonPath("$.elementos[0].decision").value("SIN_ACCION"))
                .andExpect(jsonPath("$.elementos[0].moderadorId").value("mod-1"))
                .andExpect(jsonPath("$.elementos[0].justificacion").value("Tercera: falso positivo"))
                .andExpect(jsonPath("$.elementos[0].fecha").value("2030-01-01T10:00:03Z"))
                .andExpect(jsonPath("$.elementos[0].publicacionId").value(100))
                .andExpect(jsonPath("$.elementos[0].autorId").value("autor-1"))
                .andExpect(jsonPath("$.elementos[1].casoId").value(segundo))
                .andExpect(jsonPath("$.elementos[1].moderadorId").value("mod-2"))
                .andExpect(jsonPath("$.elementos[2].casoId").value(primero))
                .andExpect(jsonPath("$.elementos[2].justificacion").value("Primera: uso literal"));
    }

    @Test
    void laSegundaPaginaSigueDondeTerminoLaPrimera() throws Exception {
        resolverEn(BASE.plusSeconds(10), "mod-1", "Más antigua");
        Long reciente = resolverEn(BASE.plusSeconds(11), "mod-1", "Más reciente");

        mvc.perform(comoModerador(get("/api/decisiones").param("tamano", "1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos[0].casoId").value(reciente))
                .andExpect(jsonPath("$.hayMas").value(true));
        mvc.perform(comoModerador(get("/api/decisiones").param("pagina", "1").param("tamano", "1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elementos[0].justificacion").value("Más antigua"));
    }

    @Test
    void unaPaginaInvalidaResponde400() throws Exception {
        mvc.perform(comoModerador(get("/api/decisiones").param("pagina", "-1")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("La página no puede ser negativa"));
        mvc.perform(comoModerador(get("/api/decisiones").param("tamano", "500")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unAutorRecibe403() throws Exception {
        mvc.perform(get("/api/decisiones")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("autor-1", Roles.AUTOR)))
                .andExpect(status().isForbidden());
    }

    @Test
    void niElModeradorPuedeEditarNiBorrarUnaDecision() throws Exception {
        resolverEn(BASE.plusSeconds(20), "mod-1", "Intocable");
        long antes = registro.count();

        mvc.perform(comoModerador(delete("/api/decisiones"))).andExpect(status().isMethodNotAllowed());
        mvc.perform(comoModerador(put("/api/decisiones").contentType(MediaType.APPLICATION_JSON).content("{}")))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(comoModerador(delete("/api/decisiones/1"))).andExpect(status().is4xxClientError());
        mvc.perform(comoModerador(patch("/api/decisiones/1").contentType(MediaType.APPLICATION_JSON).content("{}")))
                .andExpect(status().is4xxClientError());

        assertThat(registro.count()).isEqualTo(antes);
    }

    private Long resolverEn(Instant instante, String moderador, String justificacion) {
        reloj.fijar(instante);
        Long casoId = casos.save(CasoEntidad.marcado(100L, "autor-1", "Es una estafa",
                List.of(new Evidencia("R-001", "estafa", "fraude", 7, 13)), instante.minusSeconds(60))).getId();
        resolucion.resolver(casoId, Decision.SIN_ACCION, justificacion, moderador);
        return casoId;
    }

    private static MockHttpServletRequestBuilder comoModerador(MockHttpServletRequestBuilder peticion) {
        return peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("mod-1", Roles.MODERADOR));
    }

    @TestConfiguration
    static class RelojAjustable {

        @Bean
        @Primary
        Reloj relojAjustable() {
            return new Reloj();
        }

        /** Un reloj que la prueba mueve para fijar la fecha de cada decisión. */
        static class Reloj extends Clock {
            private volatile Instant ahora = BASE;

            void fijar(Instant instante) {
                this.ahora = instante;
            }

            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zona) {
                return Clock.fixed(ahora, zona);
            }

            @Override
            public Instant instant() {
                return ahora;
            }
        }
    }
}
