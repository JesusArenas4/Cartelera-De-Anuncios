package com.groseritas.publicaciones_service.dominio.cartelera;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Base64;

/**
 * Posición en una lista paginada por cursor: la fecha y el id del último elemento entregado.
 *
 * En la cartelera (HU-04) la página siguiente empieza en lo estrictamente anterior a (fecha, id),
 * con orden (fecha desc, id desc); en los comentarios (HU-13), en lo estrictamente posterior, con
 * orden (fecha, id). El id desempata elementos con la misma fecha, así que ninguno se repite ni
 * se salta entre páginas. No hay OFFSET: pedir la página 100 cuesta lo mismo que pedir la 1
 * (RQ-03).
 *
 * Para el cliente es un texto opaco (base64url de "fecha|id"): no debe construirlo ni leerlo,
 * solo devolverlo tal como le llegó.
 */
public record Cursor(LocalDateTime fecha, long id) {

    /** Un cursor legítimo mide unos 40 caracteres; más que esto es basura. */
    static final int LARGO_MAXIMO = 100;

    private static final char SEPARADOR = '|';

    public Cursor {
        if (fecha == null) {
            throw new CursorInvalidoException();
        }
        if (id <= 0) {
            throw new CursorInvalidoException();
        }
    }

    public String codificar() {
        String plano = fecha + String.valueOf(SEPARADOR) + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(plano.getBytes(StandardCharsets.UTF_8));
    }

    /** @throws CursorInvalidoException si el texto no es un cursor que haya emitido el servicio */
    public static Cursor decodificar(String texto) {
        if (texto == null || texto.isBlank() || texto.length() > LARGO_MAXIMO) {
            throw new CursorInvalidoException();
        }
        try {
            String plano = new String(Base64.getUrlDecoder().decode(texto.strip()), StandardCharsets.UTF_8);
            int separador = plano.lastIndexOf(SEPARADOR);
            if (separador < 0) {
                throw new CursorInvalidoException();
            }
            LocalDateTime fecha = LocalDateTime.parse(plano.substring(0, separador));
            long id = Long.parseLong(plano.substring(separador + 1));
            return new Cursor(fecha, id);
        } catch (IllegalArgumentException | DateTimeParseException e) {
            // IllegalArgumentException cubre base64 mal formado y NumberFormatException.
            throw new CursorInvalidoException();
        }
    }
}
