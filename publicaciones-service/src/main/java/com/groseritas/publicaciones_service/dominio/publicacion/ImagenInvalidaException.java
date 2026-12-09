package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

public class ImagenInvalidaException extends ErrorDominio {

    public ImagenInvalidaException(String mensaje) {
        super(Tipo.DATO_INVALIDO, mensaje);
    }
}