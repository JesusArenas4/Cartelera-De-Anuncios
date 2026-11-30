package com.groseritas.publicaciones_service.api.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.publicaciones_service.dominio.restriccion.AutorRestringidoException;
import com.groseritas.publicaciones_service.dominio.restriccion.ModeracionNoDisponibleException;

/** Con los dos manejadores registrados, como en la aplicación: el de restricción tiene prioridad. */
class ManejadorRestriccionTest {

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.standaloneSetup(new ControladorDePrueba())
                .setControllerAdvice(new ManejadorErrores(), new ManejadorRestriccion())
                .build();
    }

    @Test
    void autorRestringidoResponde403ConMotivoYFin() throws Exception {
        mvc.perform(get("/prueba/restringido"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.motivo").value("Spam reiterado"))
                .andExpect(jsonPath("$.fin").value("2026-12-08T00:00:00Z"));
    }

    @Test
    void moderacionNoDisponibleResponde503() throws Exception {
        mvc.perform(get("/prueba/no-disponible"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.motivo").doesNotExist());
    }

    @RestController
    static class ControladorDePrueba {

        @GetMapping("/prueba/restringido")
        void restringido() {
            throw new AutorRestringidoException("Spam reiterado", Instant.parse("2026-12-08T00:00:00Z"));
        }

        @GetMapping("/prueba/no-disponible")
        void noDisponible() {
            throw new ModeracionNoDisponibleException(new RuntimeException("timeout"));
        }
    }
}
