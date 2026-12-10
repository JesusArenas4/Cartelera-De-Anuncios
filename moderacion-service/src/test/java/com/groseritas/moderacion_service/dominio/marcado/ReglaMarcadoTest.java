package com.groseritas.moderacion_service.dominio.marcado;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

    @ParameterizedTest(name = "''{0}'' se normaliza como ''{1}''")
    @CsvSource(delimiter = '|', value = {
            "estafa|estafa",
            "ESTAFA|estafa",
            "Estúpido|estupido",
            "'  dinero   Fácil  '|dinero facil",
            "AÑO|año",
            "pingüino|pinguino"})
    void normalizaElTermino(String termino, String esperado) {
        assertEquals(esperado, ReglaMarcado.normalizarTermino(termino));
    }

    @Test
    @DisplayName("Tabuladores y saltos de línea entre palabras quedan como un solo espacio")
    void colapsaCualquierEspacioEnBlanco() {
        assertEquals("haz clic aqui", ReglaMarcado.normalizarTermino("Haz\tclic\n aquí"));
    }

    @Test
    void normalizarUnTerminoNuloDevuelveVacio() {
        assertEquals("", ReglaMarcado.normalizarTermino(null));
    }

    @Test
    @DisplayName("Dos términos son el mismo si coinciden sin mayúsculas, tildes ni espacios de más")
    void comparaTerminosNormalizados() {
        ReglaMarcado regla = new ReglaMarcado("R-002", "dinero fácil", "fraude", true);

        assertTrue(regla.tieneElTermino("DINERO FACIL"));
        assertTrue(regla.tieneElTermino("  dinero   fácil "));
        assertFalse(regla.tieneElTermino("dinero"));
        assertFalse(regla.tieneElTermino("dinero fácil ya"));
    }

    @Test
    @DisplayName("La ñ no se confunde con la n al comparar términos")
    void laEnieNoEsLaEne() {
        assertFalse(new ReglaMarcado("r-1", "año", "insulto", true).tieneElTermino("ano"));
    }
}
