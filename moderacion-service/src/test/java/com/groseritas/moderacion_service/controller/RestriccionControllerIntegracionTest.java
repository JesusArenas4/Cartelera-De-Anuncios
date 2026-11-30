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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.groseritas.moderacion_service.dominio.restriccion.Restriccion;
import com.groseritas.moderacion_service.infraestructura.persistencia.RestriccionEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.RestriccionRepositorio;
import com.groseritas.moderacion_service.seguridad.Roles;
import com.groseritas.moderacion_service.seguridad.TokensDePrueba;

/** GET /api/restricciones/autores/{autorId}/vigente con base de datos H2 y tokens firmados. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TokensDePrueba.Decodificador.class, RestriccionControllerIntegracionTest.RelojFijo.class })
class RestriccionControllerIntegracionTest {

    static final Instant AHORA = Instant.parse("2026-12-01T12:00:00Z");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private RestriccionRepositorio repositorio;

    @BeforeEach
    void limpiar() {
        repositorio.deleteAll();
    }

    @Test
    void elAutorRestringidoVeElMotivoYHastaCuando() throws Exception {
        guardar("autor-1", "Spam reiterado", AHORA.plusSeconds(86_400));

        consultar("autor-1", TokensDePrueba.de("autor-1", Roles.AUTOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restringido").value(true))
                .andExpect(jsonPath("$.motivo").value("Spam reiterado"))
                .andExpect(jsonPath("$.fin").value("2026-12-02T12:00:00Z"));
    }

    @Test
    void sinRestriccionResponde200NoRestringido() throws Exception {
        consultar("autor-1", TokensDePrueba.de("autor-1", Roles.AUTOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restringido").value(false))
                .andExpect(jsonPath("$.motivo").isEmpty())
                .andExpect(jsonPath("$.fin").isEmpty());
    }

    @Test
    void unaRestriccionVencidaYaNoCuenta() throws Exception {
        guardar("autor-1", "Antigua", AHORA.minusSeconds(1));

        consultar("autor-1", TokensDePrueba.de("autor-1", Roles.AUTOR))
                .andExpect(jsonPath("$.restringido").value(false));
    }

    @Test
    void conVariasVigentesMuestraLaQueTerminaMasTarde() throws Exception {
        guardar("autor-1", "Corta", AHORA.plusSeconds(60));
        guardar("autor-1", "Larga", AHORA.plusSeconds(7_200));

        consultar("autor-1", TokensDePrueba.de("autor-1", Roles.AUTOR))
                .andExpect(jsonPath("$.motivo").value("Larga"));
    }

    @Test
    void unAutorNoPuedeConsultarLaRestriccionDeOtro() throws Exception {
        guardar("autor-2", "Acoso", AHORA.plusSeconds(60));

        consultar("autor-2", TokensDePrueba.de("autor-1", Roles.AUTOR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.motivo").doesNotExist())
                .andExpect(jsonPath("$.detail").value("No tiene permiso para realizar esta operación."));
    }

    @Test
    void elMismo403SiElOtroAutorNoTieneRestriccion() throws Exception {
        consultar("autor-2", TokensDePrueba.de("autor-1", Roles.AUTOR))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("No tiene permiso para realizar esta operación."));
    }

    @Test
    void elModeradorConsultaLaDeCualquierAutor() throws Exception {
        guardar("autor-2", "Acoso", AHORA.plusSeconds(60));

        consultar("autor-2", TokensDePrueba.de("mod-1", Roles.MODERADOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restringido").value(true));
    }

    @Test
    void sinToken401() throws Exception {
        mvc.perform(get("/api/restricciones/autores/autor-1/vigente"))
                .andExpect(status().isUnauthorized());
    }

    private void guardar(String autorId, String motivo, Instant fin) {
        repositorio.save(RestriccionEntidad.desde(new Restriccion(autorId, motivo, fin)));
    }

    private ResultActions consultar(String autorId, String token) throws Exception {
        return mvc.perform(get("/api/restricciones/autores/{autorId}/vigente", autorId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class RelojFijo {
        @Bean
        @Primary
        Clock relojDePrueba() {
            return Clock.fixed(AHORA, ZoneOffset.UTC);
        }
    }
}
