package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

public class LimiteImagenesException extends ErrorDominio {

    public LimiteImagenesException(int maximoPermitido) {
        super(Tipo.DATO_INVALIDO, "Una publicación puede tener como máximo " + maximoPermitido + " imágenes.");
    }
}