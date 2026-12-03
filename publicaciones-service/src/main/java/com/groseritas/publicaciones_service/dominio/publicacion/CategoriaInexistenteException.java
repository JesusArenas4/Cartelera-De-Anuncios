package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

public class CategoriaInexistenteException extends ErrorDominio {

    public CategoriaInexistenteException(String categoria) {
        super(Tipo.DATO_INVALIDO, "La categoría '" + categoria + "' no existe.");
    }
}