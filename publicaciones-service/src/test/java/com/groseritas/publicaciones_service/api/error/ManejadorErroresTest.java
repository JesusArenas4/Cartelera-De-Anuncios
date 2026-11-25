package com.groseritas.publicaciones_service.api.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

/** MockMvc standalone: comprueba el formato de error sin base de datos ni contexto de Spring Boot. */
class ManejadorErroresTest {

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.standaloneSetup(new ControladorDePrueba())
                .setControllerAdvice(new ManejadorErrores())
                .build();
    }

    @ParameterizedTest(name = "{0} responde {1}")
    @CsvSource({"DATO_INVALIDO,400", "PROHIBIDO,403", "NO_ENCONTRADO,404", "CONFLICTO,409", "NO_DISPONIBLE,503"})
    void errorDeDominio(String tipo, int estado) throws Exception {
        mvc.perform(get("/prueba/" + tipo))
                .andExpect(status().is(estado))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(estado))
                .andExpect(jsonPath("$.detail").value("mensaje de prueba"));
    }

    @Test
    @DisplayName("Un campo inválido responde 400 y nombra el campo")
    void validacion() throws Exception {
        mvc.perform(post("/prueba").contentType(MediaType.APPLICATION_JSON).content("{\"titulo\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.campos[0].campo").value("titulo"));
    }

    @Test
    @DisplayName("Un JSON ilegible responde 400 con el mismo formato")
    void jsonIlegible() throws Exception {
        mvc.perform(post("/prueba").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @DisplayName("El error conserva su causa para el registro")
    void conservaCausa() {
        Throwable causa = new IllegalStateException("origen");
        assertThat(new ErrorDePrueba(ErrorDominio.Tipo.NO_DISPONIBLE, causa)).hasCause(causa);
    }

    @RestController
    static class ControladorDePrueba {

        @GetMapping("/prueba/{tipo}")
        void fallar(@PathVariable("tipo") ErrorDominio.Tipo tipo) {
            throw new ErrorDePrueba(tipo, null);
        }

        @PostMapping("/prueba")
        void recibir(@Valid @RequestBody Solicitud solicitud) {
        }
    }

    record Solicitud(@NotBlank String titulo) {
    }

    static class ErrorDePrueba extends ErrorDominio {
        ErrorDePrueba(Tipo tipo, Throwable causa) {
            super(tipo, "mensaje de prueba", causa);
        }
    }
}
