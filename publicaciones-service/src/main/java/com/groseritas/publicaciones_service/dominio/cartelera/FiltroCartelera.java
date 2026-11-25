package com.groseritas.publicaciones_service.dominio.cartelera;

import java.util.Optional;
import java.util.UUID;

/**
 * Filtro opcional y combinable de la cartelera. Es independiente del cursor: se aplica
 * igual a la primera página y a las siguientes.
 *
 * El autor se filtra por el sub de Keycloak, que es un UUID.
 */
public record FiltroCartelera(Optional<String> categoria, Optional<UUID> autorId) {

    static final int LARGO_MAXIMO_CATEGORIA = 50;

    /** Un parámetro ausente (null) no filtra; uno presente pero vacío es un error del cliente. */
    public static FiltroCartelera de(String categoria, String autorId) {
        return new FiltroCartelera(
                Optional.ofNullable(categoria).map(FiltroCartelera::validarCategoria),
                Optional.ofNullable(autorId).map(FiltroCartelera::validarAutor));
    }

    private static String validarCategoria(String valor) {
        String limpia = valor.strip();
        if (limpia.isEmpty() || limpia.length() > LARGO_MAXIMO_CATEGORIA) {
            throw new FiltroInvalidoException("La categoría del filtro no es válida");
        }
        return limpia;
    }

    private static UUID validarAutor(String valor) {
        String limpio = valor.strip();
        try {
            UUID id = UUID.fromString(limpio);
            // fromString acepta formas abreviadas como "1-1-1-1-1".
            if (id.toString().equalsIgnoreCase(limpio)) {
                return id;
            }
        } catch (IllegalArgumentException e) {
            // Cae al mismo error de abajo.
        }
        throw new FiltroInvalidoException("El autor del filtro no es válido");
    }
}
