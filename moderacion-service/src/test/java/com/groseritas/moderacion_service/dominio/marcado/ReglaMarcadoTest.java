package com.groseritas.moderacion_service.dominio.marcado;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ReglaMarcadoTest {

    @ParameterizedTest(name = "una regla con término ''{0}'' no se puede crear")
    @NullSource
    @ValueSource(strings = {"", "   ", "\t\n"})
    void rechazaTerminoNuloOVacio(String termino) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> new ReglaMarcado("r-1", termino, "fraude", true));
        assertEquals("El término de la regla de marcado no puede ser nulo ni vacío", error.getMessage());
    }

    @Test
    @DisplayName("Una regla con término válido conserva sus datos")
    void conservaSusDatos() {
        ReglaMarcado regla = new ReglaMarcado("r-1", "estafa", "fraude", true);

        assertEquals("r-1", regla.id());
        assertEquals("estafa", regla.termino());
        assertEquals("fraude", regla.categoriaSenal());
        assertEquals(true, regla.activa());
    }
}
