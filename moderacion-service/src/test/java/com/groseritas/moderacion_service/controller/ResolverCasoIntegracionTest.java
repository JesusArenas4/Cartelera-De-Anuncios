package com.groseritas.moderacion_service.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.groseritas.moderacion_service.aplicacion.ResolucionService;
import com.groseritas.moderacion_service.dominio.caso.CasoYaResueltoException;
import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.dominio.resolucion.Decision;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.RegistroDecisionRepositorio;
import com.groseritas.moderacion_service.seguridad.Roles;
import com.groseritas.moderacion_service.seguridad.TokensDePrueba;

/**
 * POST /api/casos/{id}/resolucion (HU-17) con H2 y tokens firmados: 200 y registro, 400 sin
 * justificación, 409 al resolver dos veces (también a la vez), 404 y 403 para el autor.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({ TokensDePrueba.Decodificador.class, ResolverCasoIntegracionTest.RelojFijo.class })
class ResolverCasoIntegracionTest {

    static final Instant AHORA = Instant.parse("2026-12-10T15:00:00Z");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private CasoRepositorio casos;
    @Autowired
    private RegistroDecisionRepositorio registro;
    @Autowired
    private ResolucionService servicio;

    @BeforeEach
    void limpiar() {
        // El registro no se puede borrar (es de solo inserción): cada prueba usa casos nuevos y
        // cuenta solo las filas de su caso.
        casos.deleteAll();
    }

    @Test
    void resolverSinAccionResponde200QuedaEnElRegistroYSaleDeLaCola() throws Exception {
        Long id = casoPendiente();

        resolver(id, "{\"decision\":\"SIN_ACCION\",\"justificacion\":\"  El término se usa en sentido literal. \"}",
                TokensDePrueba.de("mod-1", Roles.MODERADOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.casoId").value(id))
                .andExpect(jsonPath("$.decision").value("SIN_ACCION"))
                .andExpect(jsonPath("$.moderadorId").value("mod-1"))
                .andExpect(jsonPath("$.justificacion").value("El término se usa en sentido literal."))
                .andExpect(jsonPath("$.fecha").value("2026-12-10T15:00:00Z"));

        assertThat(casos.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoCaso.RESUELTO);
        assertThat(registro.findByCasoId(id)).singleElement().satisfies(fila -> {
            assertThat(fila.aDominio().moderadorId()).isEqualTo("mod-1");
            assertThat(fila.aDominio().justificacion()).isEqualTo("El término se usa en sentido literal.");
            assertThat(fila.aDominio().fecha()).isEqualTo(AHORA);
        });
        mvc.perform(get("/api/casos").header(HttpHeaders.AUTHORIZATION,
                "Bearer " + TokensDePrueba.de("mod-1", Roles.MODERADOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPendientes").value(0));
    }

    @Test
    void elModeradorSaleDelTokenAunqueElCuerpoTraigaOtro() throws Exception {
        Long id = casoPendiente();

        resolver(id, "{\"decision\":\"SIN_ACCION\",\"justificacion\":\"Motivo\",\"moderadorId\":\"impostor\"}",
                TokensDePrueba.de("mod-1", Roles.MODERADOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moderadorId").value("mod-1"));
    }

    @Test
    void sinJustificacionResponde400YElCasoSigueEnLaCola() throws Exception {
        Long id = casoPendiente();

        resolver(id, "{\"decision\":\"SIN_ACCION\",\"justificacion\":\"   \"}",
                TokensDePrueba.de("mod-1", Roles.MODERADOR))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("La justificación es obligatoria para resolver un caso."));

        assertThat(casos.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoCaso.PENDIENTE);
        assertThat(registro.findByCasoId(id)).isEmpty();
    }

    @Test
    void sinDecisionOConUnaDesconocidaResponde400() throws Exception {
        Long id = casoPendiente();
        String token = TokensDePrueba.de("mod-1", Roles.MODERADOR);

        resolver(id, "{\"justificacion\":\"Motivo\"}", token).andExpect(status().isBadRequest());
        resolver(id, "{\"decision\":\"BORRAR_TODO\",\"justificacion\":\"Motivo\"}", token)
                .andExpect(status().isBadRequest());
        assertThat(registro.findByCasoId(id)).isEmpty();
    }

    @Test
    void resolverDosVecesResponde409YQuedaUnaSolaDecision() throws Exception {
        Long id = casoPendiente();

        resolver(id, "{\"decision\":\"SIN_ACCION\",\"justificacion\":\"Primera\"}",
                TokensDePrueba.de("mod-1", Roles.MODERADOR)).andExpect(status().isOk());
        resolver(id, "{\"decision\":\"SIN_ACCION\",\"justificacion\":\"Segunda\"}",
                TokensDePrueba.de("mod-2", Roles.MODERADOR))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(registro.findByCasoId(id)).singleElement()
                .satisfies(fila -> assertThat(fila.aDominio().justificacion()).isEqualTo("Primera"));
    }

    @Test
    void dosModeradoresALaVez_unoGanaYElOtroRecibeConflicto() throws Exception {
        Long id = casoPendiente();
        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            List<Future<String>> resultados = new ArrayList<>();
            for (String moderador : List.of("mod-1", "mod-2")) {
                Callable<String> intento = () -> {
                    salida.await();
                    try {
                        servicio.resolver(id, Decision.SIN_ACCION, "Decisión de " + moderador, moderador);
                        return "OK";
                    } catch (CasoYaResueltoException conflicto) {
                        return "409";
                    }
                };
                resultados.add(hilos.submit(intento));
            }
            salida.countDown();
            List<String> obtenidos = new ArrayList<>();
            for (Future<String> resultado : resultados) {
                obtenidos.add(resultado.get());
            }
            assertThat(obtenidos).containsExactlyInAnyOrder("OK", "409");
        } finally {
            hilos.shutdownNow();
        }
        assertThat(registro.findByCasoId(id)).hasSize(1);
    }

    @Test
    void unCasoInexistenteResponde404() throws Exception {
        resolver(999_999L, "{\"decision\":\"SIN_ACCION\",\"justificacion\":\"Motivo\"}",
                TokensDePrueba.de("mod-1", Roles.MODERADOR))
                .andExpect(status().isNotFound());
    }

    @Test
    void unAutorRecibe403YElCasoNoCambia() throws Exception {
        Long id = casoPendiente();

        resolver(id, "{\"decision\":\"SIN_ACCION\",\"justificacion\":\"Motivo\"}",
                TokensDePrueba.de("autor-1", Roles.AUTOR))
                .andExpect(status().isForbidden());

        assertThat(casos.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoCaso.PENDIENTE);
        assertThat(registro.findByCasoId(id)).isEmpty();
    }

    @Test
    void sinTokenResponde401() throws Exception {
        Long id = casoPendiente();

        mvc.perform(post("/api/casos/{id}/resolucion", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"decision\":\"SIN_ACCION\",\"justificacion\":\"Motivo\"}"))
                .andExpect(status().isUnauthorized());
    }

    private Long casoPendiente() {
        return casos.save(CasoEntidad.marcado(100L, "autor-1", "Es una estafa",
                List.of(new Evidencia("R-001", "estafa", "fraude", 7, 13)), AHORA.minusSeconds(3600))).getId();
    }

    private ResultActions resolver(Long id, String cuerpo, String token) throws Exception {
        return mvc.perform(post("/api/casos/{id}/resolucion", id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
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
