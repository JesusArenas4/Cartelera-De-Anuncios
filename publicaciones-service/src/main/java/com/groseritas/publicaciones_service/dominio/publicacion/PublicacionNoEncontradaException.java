package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/**
 * La publicación no existe o el que pregunta no puede verla (oculta); la api responde 404.
 *
 * Para la consulta del detalle (HU-11) los dos casos dan el mismo mensaje a propósito (RQ-01):
 * distinguirlos le diría a un autor qué publicaciones fueron ocultadas por moderación.
 */
public class PublicacionNoEncontradaException extends ErrorDominio {

    /** Detalle de una publicación (HU-11): mismo mensaje exista o esté oculta. */
    public PublicacionNoEncontradaException() {
        super(Tipo.NO_ENCONTRADO, "La publicación no existe");
    }

    /** Edición de una publicación (HU-02): el id es el que mandó el propio autor. */
    public PublicacionNoEncontradaException(Long id) {
        super(Tipo.NO_ENCONTRADO, "No existe una publicación con id " + id + ".");
    }
}
