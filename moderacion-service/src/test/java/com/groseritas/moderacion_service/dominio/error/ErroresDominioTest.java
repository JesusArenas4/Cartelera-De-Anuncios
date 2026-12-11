package com.groseritas.moderacion_service.dominio.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.groseritas.moderacion_service.dominio.caso.CasoNoEncontradoException;
import com.groseritas.moderacion_service.dominio.caso.FiltroCasoInvalidoException;

/**
 * Cada error del dominio declara su tipo, que es lo que la capa api traduce a un código HTTP. El
 * nombre de cada caso dice qué error cambió de tipo o de mensaje (RQ-02).
 */
class ErroresDominioTest {

    static Stream<Arguments> errores() {
        return Stream.of(
                Arguments.of("CasoNoEncontradoException", ErrorDominio.Tipo.NO_ENCONTRADO,
                        new CasoNoEncontradoException(9L), "No existe el caso 9"),
                Arguments.of("FiltroCasoInvalidoException", ErrorDominio.Tipo.DATO_INVALIDO,
                        new FiltroCasoInvalidoException("La página no puede ser negativa"), "La página no puede ser negativa"));
    }

    @ParameterizedTest(name = "{0} es {1} y su mensaje dice: {3}")
    @MethodSource("errores")
    void cadaErrorDeclaraSuTipoYSuMensaje(String nombre, ErrorDominio.Tipo tipo, ErrorDominio error, String mensaje) {
        assertThat(error.tipo()).as("Tipo de %s", nombre).isEqualTo(tipo);
        assertThat(error).as("Mensaje de %s", nombre).hasMessageContaining(mensaje);
    }
}
