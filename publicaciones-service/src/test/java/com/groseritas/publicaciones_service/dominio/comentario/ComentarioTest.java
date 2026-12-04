package com.groseritas.publicaciones_service.dominio.comentario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ComentarioTest {

    private static final UUID AUTOR = UUID.randomUUID();

    @Test
    void guardaElTextoSinEspaciosAlrededorYElAutor() {
        Comentario comentario = Comentario.crear(7, AUTOR, "  ¿Sigue disponible?  ");

        assertThat(comentario.getTexto()).isEqualTo("¿Sigue disponible?");
        assertThat(comentario.getPublicacionId()).isEqualTo(7);
        assertThat(comentario.getAutorId()).isEqualTo(AUTOR);
    }

    @Test
    void laFechaQuedaEnMicrosegundos() {
        Comentario comentario = Comentario.crear(7, AUTOR, "Hola");

        assertThat(comentario.getFechaCreacion())
                .isEqualTo(comentario.getFechaCreacion().truncatedTo(ChronoUnit.MICROS));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "   ", "\n\t" })
    void unComentarioVacioNoSeCrea(String texto) {
        assertThatThrownBy(() -> Comentario.crear(7, AUTOR, texto)).isInstanceOf(ComentarioVacioException.class)
                .hasMessage("El comentario no puede estar vacío");
    }

    @Test
    void aceptaHastaElLargoMaximoYRechazaUnoMas() {
        assertThat(Comentario.crear(7, AUTOR, "a".repeat(Comentario.LARGO_MAXIMO)).getTexto())
                .hasSize(Comentario.LARGO_MAXIMO);
        assertThatThrownBy(() -> Comentario.crear(7, AUTOR, "a".repeat(Comentario.LARGO_MAXIMO + 1)))
                .isInstanceOf(ComentarioDemasiadoLargoException.class);
    }

    @Test
    void losEspaciosAlrededorNoCuentanParaElLargo() {
        String justo = "  " + "a".repeat(Comentario.LARGO_MAXIMO) + "  ";

        assertThat(Comentario.crear(7, AUTOR, justo).getTexto()).hasSize(Comentario.LARGO_MAXIMO);
    }

    @Test
    void sinAutorNoSeCrea() {
        assertThatThrownBy(() -> Comentario.crear(7, null, "Hola")).isInstanceOf(IllegalArgumentException.class);
    }
}
