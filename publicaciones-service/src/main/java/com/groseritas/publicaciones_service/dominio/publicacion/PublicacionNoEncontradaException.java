package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/**
 * La publicación no existe o el que pregunta no puede verla (oculta); la api responde 404.
 *
 * Los dos casos dan el mismo mensaje a propósito (RQ-01): distinguirlos le diría a un autor qué
 * publicaciones fueron ocultadas por moderación.
 */
public class PublicacionNoEncontradaException extends ErrorDominio {

    public PublicacionNoEncontradaException() {
        super(Tipo.NO_ENCONTRADO, "La publicación no existe");
    }
}
