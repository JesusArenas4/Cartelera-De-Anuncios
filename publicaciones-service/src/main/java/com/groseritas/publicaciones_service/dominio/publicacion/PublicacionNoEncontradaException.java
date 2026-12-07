package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

public class PublicacionNoEncontradaException extends ErrorDominio {

    public PublicacionNoEncontradaException(Long id) {
        super(Tipo.NO_ENCONTRADO, "No existe una publicación con id " + id + ".");
    }
}