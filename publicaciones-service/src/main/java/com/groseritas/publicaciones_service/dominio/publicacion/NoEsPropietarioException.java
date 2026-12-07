package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

public class NoEsPropietarioException extends ErrorDominio {

    public NoEsPropietarioException(Long id) {
        super(Tipo.PROHIBIDO, "No tienes permiso para editar la publicación con id " + id + ".");
    }
}