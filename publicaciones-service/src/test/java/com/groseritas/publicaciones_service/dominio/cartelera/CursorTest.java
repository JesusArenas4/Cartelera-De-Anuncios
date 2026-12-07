package com.groseritas.publicaciones_service.dominio.cartelera;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CursorTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 12, 3, 10, 15, 30, 123_456_000);

    @Test
    void codificarYDecodificarDevuelveElMismoCursor() {
        Cursor original = new Cursor(FECHA, 42);

        assertThat(Cursor.decodificar(original.codificar())).isEqualTo(original);
    }

    @Test
    void conservaLosMicrosegundosDeLaFecha() {
        Cursor decodificado = Cursor.decodificar(new Cursor(FECHA, 7).codificar());

        assertThat(decodificado.fecha().getNano()).isEqualTo(123_456_000);
    }

    @Test
    void conservaUnaFechaSinSegundos() {
        // LocalDateTime.toString() omite los segundos cuando son cero: "2026-12-03T10:15".
        Cursor enPunto = new Cursor(LocalDateTime.of(2026, 12, 3, 10, 15), 1);

        assertThat(Cursor.decodificar(enPunto.codificar())).isEqualTo(enPunto);
    }

    @Test
    void elTextoEsSeguroParaUnaUrl() {
        String texto = new Cursor(FECHA, Long.MAX_VALUE).codificar();

        assertThat(texto).matches("[A-Za-z0-9_-]+");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "   ", "no-es-base64!!", "%%%" })
    void rechazaTextosQueNoSonCursores(String texto) {
        assertThatThrownBy(() -> Cursor.decodificar(texto)).isInstanceOf(CursorInvalidoException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "sin-separador", "2026-12-03T10:15:30|", "|42", "ayer|42",
            "2026-12-03T10:15:30|cuarenta", "2026-12-03T10:15:30|0", "2026-12-03T10:15:30|-5",
            "2026-13-40T10:15:30|42" })
    void rechazaContenidosAlterados(String plano) {
        String texto = Base64.getUrlEncoder().withoutPadding().encodeToString(plano.getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> Cursor.decodificar(texto)).isInstanceOf(CursorInvalidoException.class);
    }

    @Test
    void rechazaTextosDemasiadoLargos() {
        String largo = "A".repeat(Cursor.LARGO_MAXIMO + 1);

        assertThatThrownBy(() -> Cursor.decodificar(largo)).isInstanceOf(CursorInvalidoException.class);
    }

    @Test
    void noSeConstruyeSinFechaNiConIdNoPositivo() {
        assertThatThrownBy(() -> new Cursor(null, 1)).isInstanceOf(CursorInvalidoException.class);
        assertThatThrownBy(() -> new Cursor(FECHA, 0)).isInstanceOf(CursorInvalidoException.class);
    }

    @Test
    void elMensajeNoDiceQueParteFallo() {
        assertThatThrownBy(() -> Cursor.decodificar("eHh4"))
                .hasMessage("El cursor de la cartelera no es válido");
    }
}
