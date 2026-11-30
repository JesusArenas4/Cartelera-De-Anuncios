package com.groseritas.moderacion_service.dominio.marcado;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Prueba de humo del evaluador. Los casos positivos y negativos de cada propiedad están en
 * {@code MotorMarcadoPositivosTest} y {@code MotorMarcadoNegativosTest}.
 */
class MotorMarcadoTest {

    @Test
    @DisplayName("Ordena por inicio las coincidencias de varias reglas")
    void ordenaPorInicioVariasReglas() {
        List<ReglaMarcado> reglas = List.of(
                new ReglaMarcado("r-2", "transferencia", "fraude", true),
                new ReglaMarcado("r-1", "estafa", "fraude", true));

        List<Coincidencia> coincidencias = new MotorMarcado()
                .evaluar("Una estafa: pida la transferencia ya", reglas);

        assertEquals(List.of(
                new Coincidencia("r-1", "estafa", "fraude", 4, 10),
                new Coincidencia("r-2", "transferencia", "fraude", 20, 33)), coincidencias);
    }

    @Test
    @DisplayName("La normalización conserva la longitud y la ñ")
    void normalizacionUnoAUno() {
        String original = "ÁÉÍÓÚ Üñ Ñandú";
        String normalizado = MotorMarcado.normalizar(original);

        assertEquals(original.length(), normalizado.length());
        assertEquals("aeiou uñ ñandu", normalizado);
    }
}
