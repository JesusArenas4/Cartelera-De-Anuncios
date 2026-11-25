package com.groseritas.moderacion_service.dominio.marcado;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Casos en los que el motor DEBE marcar.
 *
 * El nombre de cada caso incluye la regla y el texto: si alguien invierte una condición del
 * motor, el informe de pruebas dice qué regla dejó de marcar y sobre qué texto (RQ-02).
 */
class MotorMarcadoPositivosTest {

    private final MotorMarcado motor = new MotorMarcado();

    /**
     * Columnas: término de la regla | texto | fragmentos esperados, separados por ';', tal como
     * aparecen en el texto original (comprueba a la vez que las posiciones apuntan al original).
     */
    @ParameterizedTest(name = "regla ''{0}'' debe marcar: {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            # Mayúsculas
            estafa       | ESTAFA garantizada                  | ESTAFA
            estafa       | Esto es una EsTaFa                  | EsTaFa
            # Tildes en el texto o en el término
            estafa       | Esto es una estáfa                  | estáfa
            estáfa       | Esto es una estafa                  | estafa
            dinero fácil | Gana DINERO FACIL hoy               | DINERO FACIL
            # Varias palabras, con espacios de más entre ellas
            dinero fácil | Gana dinero fácil desde casa        | dinero fácil
            dinero fácil | "Gana dinero    fácil"              | dinero    fácil
            # Varias ocurrencias de la misma regla
            estafa       | estafa, otra estafa y ESTAFA.       | estafa;estafa;ESTAFA
            # Signos de puntuación como límite de palabra
            puta         | ¡puta!                              | puta
            estafa       | (estafa)                            | estafa
            # El término es todo el texto
            estafa       | estafa                              | estafa
            """)
    void marcaElTermino(String termino, String texto, String fragmentosEsperados) {
        ReglaMarcado regla = new ReglaMarcado("r-" + termino, termino, "prueba", true);

        List<String> fragmentos = motor.evaluar(texto, List.of(regla)).stream()
                .map(c -> texto.substring(c.inicio(), c.fin()))
                .toList();

        assertEquals(Arrays.asList(fragmentosEsperados.split(";")), fragmentos,
                () -> "La regla '" + termino + "' debía marcar " + fragmentosEsperados + " en: " + texto);
    }

    @ParameterizedTest(name = "regla ''{0}'' debe marcar: {1} en [{2}, {3})")
    @CsvSource(delimiter = '|', textBlock = """
            estafa       | Ojo: esto es una estafa | 17 | 23
            dinero fácil | ¡Gana dinero fácil!     |  6 | 18
            estafa       | Una ESTÁFA total        |  4 | 10
            """)
    void marcaEnLaPosicionExacta(String termino, String texto, int inicio, int fin) {
        ReglaMarcado regla = new ReglaMarcado("r-1", termino, "fraude", true);

        List<Coincidencia> coincidencias = motor.evaluar(texto, List.of(regla));

        assertEquals(List.of(new Coincidencia("r-1", termino, "fraude", inicio, fin)), coincidencias,
                () -> "La regla '" + termino + "' debía marcar [" + inicio + ", " + fin + ") en: " + texto);
    }
}
