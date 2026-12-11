package com.groseritas.moderacion_service.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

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

import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.RegistroDecisionRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.RestriccionRepositorio;
import com.groseritas.moderacion_service.seguridad.Roles;
import com.groseritas.moderacion_service.seguridad.TokensDePrueba;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({ TokensDePrueba.Decodificador.class, RestringirAutorIntegracionTest.RelojMovilConfig.class })
class RestringirAutorIntegracionTest {

    static final Instant INICIO = Instant.parse("2026-12-10T15:00:00Z");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private CasoRepositorio casos;
    @Autowired
    private RestriccionRepositorio restricciones;
    @Autowired
    private RegistroDecisionRepositorio registro;
    @Autowired
    private AtomicReference<Instant> relojActual;

    @BeforeEach
    void limpiar() {
        relojActual.set(INICIO);
        restricciones.deleteAll();
        casos.deleteAll();
    }

    @Test
    void restringirAutorQuedaVigenteYDejaDeEstarloAlVencer() throws Exception {
        Long id = casoPendiente("autor-restringido");
        Instant fechaFin = INICIO.plus(2, ChronoUnit.DAYS);
        String tokenMod = TokensDePrueba.de("mod-1", Roles.MODERADOR);
        String tokenAutor = TokensDePrueba.de("autor-restringido", Roles.AUTOR);

        resolver(id,
                "{\"decision\":\"RESTRINGIR_AUTOR\",\"justificacion\":\"Reincidencia en spam\",\"fechaFin\":\""
                        + fechaFin + "\"}",
                tokenMod)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("RESTRINGIR_AUTOR"))
                .andExpect(jsonPath("$.justificacion").value("Reincidencia en spam"));

        assertThat(casos.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoCaso.RESUELTO);
        assertThat(registro.findByCasoId(id)).hasSize(1);

        // Antes de fechaFin: restricción vigente (publicaciones-service rechazaría con 403)
        relojActual.set(INICIO.plus(1, ChronoUnit.DAYS));
        mvc.perform(get("/api/restricciones/autores/autor-restringido/vigente")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAutor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restringido").value(true))
                .andExpect(jsonPath("$.motivo").value("Reincidencia en spam"))
                .andExpect(jsonPath("$.fin").value(fechaFin.toString()));

        // Al llegar a fechaFin: restricción vencida (el autor puede volver a publicar)
        relojActual.set(fechaFin);
        mvc.perform(get("/api/restricciones/autores/autor-restringido/vigente")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAutor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restringido").value(false));
    }

    @Test
    void restringirSinFechaFinOConFechaPasadaResponde400YNoResuelveElCaso() throws Exception {
        Long id = casoPendiente("autor-2");
        String tokenMod = TokensDePrueba.de("mod-1", Roles.MODERADOR);

        resolver(id, "{\"decision\":\"RESTRINGIR_AUTOR\",\"justificacion\":\"Motivo\"}", tokenMod)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        Instant pasada = INICIO.minus(1, ChronoUnit.HOURS);
        resolver(id,
                "{\"decision\":\"RESTRINGIR_AUTOR\",\"justificacion\":\"Motivo\",\"fechaFin\":\"" + pasada + "\"}",
                tokenMod)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(casos.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoCaso.PENDIENTE);
        assertThat(restricciones.findAll()).isEmpty();
        assertThat(registro.findByCasoId(id)).isEmpty();
    }

    private Long casoPendiente(String autorId) {
        return casos.save(CasoEntidad.marcado(200L, autorId, "Anuncio repetido",
                List.of(new Evidencia("R-001", "spam", "spam", 0, 7)), INICIO.minusSeconds(3600))).getId();
    }

    private ResultActions resolver(Long id, String cuerpo, String token) throws Exception {
        return mvc.perform(post("/api/casos/{id}/resolucion", id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
    }

    @TestConfiguration
    static class RelojMovilConfig {
        @Bean
        AtomicReference<Instant> relojActual() {
            return new AtomicReference<>(INICIO);
        }

        @Bean
        @Primary
        Clock relojMovil(AtomicReference<Instant> relojActual) {
            return new Clock() {
                @Override
                public ZoneId getZone() {
                    return ZoneOffset.UTC;
                }

                @Override
                public Clock withZone(ZoneId zone) {
                    return this;
                }

                @Override
                public Instant instant() {
                    return relojActual.get();
                }
            };
        }
    }
}