package com.groseritas.publicaciones_service.dominio.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.groseritas.publicaciones_service.dominio.cartelera.CursorInvalidoException;
import com.groseritas.publicaciones_service.dominio.cartelera.FiltroInvalidoException;
import com.groseritas.publicaciones_service.dominio.comentario.ComentarioDemasiadoLargoException;
import com.groseritas.publicaciones_service.dominio.comentario.ComentarioVacioException;
import com.groseritas.publicaciones_service.dominio.publicacion.CategoriaInexistenteException;
import com.groseritas.publicaciones_service.dominio.publicacion.ImagenInvalidaException;
import com.groseritas.publicaciones_service.dominio.publicacion.ImagenNoEncontradaException;
import com.groseritas.publicaciones_service.dominio.publicacion.LimiteImagenesException;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.dominio.publicacion.ReporteNoDisponibleException;
import com.groseritas.publicaciones_service.dominio.publicacion.ReporteSobrePropiaException;
import com.groseritas.publicaciones_service.dominio.publicacion.ReporteSobrePublicacionInexistenteException;
import com.groseritas.publicaciones_service.dominio.restriccion.AutorRestringidoException;
import com.groseritas.publicaciones_service.dominio.restriccion.ModeracionNoDisponibleException;

/**
 * Cada error del dominio declara su tipo, que es lo que la capa api traduce a un código HTTP. El
 * nombre de cada caso dice qué error cambió de tipo o de mensaje (RQ-02).
 */
class ErroresDominioTest {

    private static final Instant FIN = Instant.parse("2026-12-31T23:59:59Z");
    private static final Throwable CAUSA = new IllegalStateException("sin conexión");

    static Stream<Arguments> errores() {
        return Stream.of(
                Arguments.of("CursorInvalidoException", ErrorDominio.Tipo.DATO_INVALIDO,
                        new CursorInvalidoException(), "cursor"),
                Arguments.of("FiltroInvalidoException", ErrorDominio.Tipo.DATO_INVALIDO,
                        new FiltroInvalidoException("El autor del filtro no es válido"), "El autor del filtro no es válido"),
                Arguments.of("ComentarioVacioException", ErrorDominio.Tipo.DATO_INVALIDO,
                        new ComentarioVacioException(), "vacío"),
                Arguments.of("ComentarioDemasiadoLargoException", ErrorDominio.Tipo.DATO_INVALIDO,
                        new ComentarioDemasiadoLargoException(), "1000"),
                Arguments.of("CategoriaInexistenteException", ErrorDominio.Tipo.DATO_INVALIDO,
                        new CategoriaInexistenteException("DEPORTES"), "DEPORTES"),
                Arguments.of("ImagenInvalidaException", ErrorDominio.Tipo.DATO_INVALIDO,
                        new ImagenInvalidaException("El archivo de imagen está vacío."), "vacío"),
                Arguments.of("LimiteImagenesException", ErrorDominio.Tipo.DATO_INVALIDO,
                        new LimiteImagenesException(3), "como máximo 3 imágenes"),
                Arguments.of("ImagenNoEncontradaException", ErrorDominio.Tipo.NO_ENCONTRADO,
                        new ImagenNoEncontradaException(), "La imagen no existe"),
                Arguments.of("PublicacionNoEncontradaException", ErrorDominio.Tipo.NO_ENCONTRADO,
                        new PublicacionNoEncontradaException(), "La publicación no existe"),
                Arguments.of("ReporteSobrePublicacionInexistenteException", ErrorDominio.Tipo.NO_ENCONTRADO,
                        new ReporteSobrePublicacionInexistenteException(12L), "La publicación 12 no existe"),
                Arguments.of("ReporteSobrePropiaException", ErrorDominio.Tipo.DATO_INVALIDO,
                        new ReporteSobrePropiaException(), "su propia publicación"),
                Arguments.of("ReporteNoDisponibleException", ErrorDominio.Tipo.NO_DISPONIBLE,
                        new ReporteNoDisponibleException(CAUSA), "No se pudo enviar el reporte"),
                Arguments.of("AutorRestringidoException", ErrorDominio.Tipo.PROHIBIDO,
                        new AutorRestringidoException("Spam", FIN), "restricción vigente"),
                Arguments.of("ModeracionNoDisponibleException", ErrorDominio.Tipo.NO_DISPONIBLE,
                        new ModeracionNoDisponibleException(CAUSA), "No se pudo comprobar si puede publicar"));
    }

    @ParameterizedTest(name = "{0} es {1} y su mensaje dice: {3}")
    @MethodSource("errores")
    void cadaErrorDeclaraSuTipoYSuMensaje(String nombre, ErrorDominio.Tipo tipo, ErrorDominio error, String mensaje) {
        assertThat(error.tipo()).as("Tipo de %s", nombre).isEqualTo(tipo);
        assertThat(error).as("Mensaje de %s", nombre).hasMessageContaining(mensaje);
    }

    @Test
    @DisplayName("Un autor restringido recibe el motivo y la fecha de fin de su restricción")
    void elAutorRestringidoRecibeMotivoYFin() {
        AutorRestringidoException error = new AutorRestringidoException("Spam", FIN);

        assertThat(error.motivo()).isEqualTo("Spam");
        assertThat(error.fin()).isEqualTo(FIN);
    }

    @Test
    @DisplayName("Los errores de disponibilidad conservan la causa original")
    void losErroresDeDisponibilidadConservanLaCausa() {
        assertThat(new ReporteNoDisponibleException(CAUSA)).hasCause(CAUSA);
        assertThat(new ModeracionNoDisponibleException(CAUSA)).hasCause(CAUSA);
    }
}
