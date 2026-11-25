package com.groseritas.moderacion_service.dominio.marcado;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Casos en los que el motor NO debe marcar.
 *
 * Un falso positivo expone a un autor ante un moderador por algo que no escribió (RQ-01). El
 * nombre de cada caso incluye la regla y el texto para que el fallo diga qué regla se violó (RQ-02).
 */
class MotorMarcadoNegativosTest {

    private final MotorMarcado motor = new MotorMarcado();

    @ParameterizedTest(name = "regla ''{0}'' no debe marcar: {1}")
    @CsvSource(delimiter = '|', textBlock = """
            # El término dentro de otra palabra
            puta         | Se me dañó la computadora
            puta         | Hubo una disputa en la junta
            puta         | Reputación intachable
            estafa       | El estafador fue capturado
            dinero fácil | Gana dinero fácilmente
            # Las palabras del término separadas por otra palabra
            dinero fácil | dinero muy fácil
            # Texto limpio
            estafa       | Vendo bicicleta en buen estado
            """)
    void noMarcaSinPalabraCompleta(String termino, String texto) {
        ReglaMarcado regla = new ReglaMarcado("r-" + termino, termino, "prueba", true);

        assertEquals(List.of(), motor.evaluar(texto, List.of(regla)),
                () -> "La regla '" + termino + "' no debía marcar nada en: " + texto);
    }

    @ParameterizedTest(name = "regla inactiva ''{0}'' no debe marcar: {1}")
    @CsvSource(delimiter = '|', textBlock = """
            estafa       | Esto es una estafa
            dinero fácil | Gana dinero fácil
            """)
    void ignoraReglasInactivas(String termino, String texto) {
        ReglaMarcado inactiva = new ReglaMarcado("r-" + termino, termino, "prueba", false);

        assertEquals(List.of(), motor.evaluar(texto, List.of(inactiva)),
                () -> "La regla inactiva '" + termino + "' no debía marcar nada en: " + texto);
    }

    @ParameterizedTest(name = "regla ''estafa'' no debe marcar texto vacío: [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void noMarcaTextoVacio(String texto) {
        ReglaMarcado regla = new ReglaMarcado("r-1", "estafa", "fraude", true);

        assertEquals(List.of(), motor.evaluar(texto, List.of(regla)),
                () -> "La regla 'estafa' no debía marcar nada en un texto vacío: [" + texto + "]");
    }

    @ParameterizedTest(name = "sin reglas no se marca nada: {0}")
    @NullAndEmptySource
    void sinReglasNoMarca(Collection<ReglaMarcado> reglas) {
        assertEquals(List.of(), motor.evaluar("Esto es una estafa", reglas));
    }

    @Test
    @DisplayName("Solo marca la regla activa cuando hay una activa y otra inactiva")
    void soloMarcaLaActiva() {
        List<ReglaMarcado> reglas = List.of(
                new ReglaMarcado("activa", "estafa", "fraude", true),
                new ReglaMarcado("inactiva", "dinero", "fraude", false));

        List<Coincidencia> coincidencias = motor.evaluar("estafa con dinero", reglas);

        assertEquals(List.of(new Coincidencia("activa", "estafa", "fraude", 0, 6)), coincidencias,
                "La regla inactiva 'dinero' no debía marcar");
    }

    @Test
    @DisplayName("La lista de coincidencias no se puede modificar")
    void devuelveListaInmutable() {
        List<Coincidencia> coincidencias = motor.evaluar("estafa",
                List.of(new ReglaMarcado("r-1", "estafa", "fraude", true)));

        assertThrows(UnsupportedOperationException.class, () -> coincidencias.add(null));
    }
}
