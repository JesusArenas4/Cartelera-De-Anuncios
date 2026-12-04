package com.groseritas.publicaciones_service.dominio.comentario;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/** El comentario pasa del largo permitido; la api responde 400. */
public class ComentarioDemasiadoLargoException extends ErrorDominio {

    public ComentarioDemasiadoLargoException() {
        super(Tipo.DATO_INVALIDO, "El comentario no puede superar los " + Comentario.LARGO_MAXIMO + " caracteres");
    }
}
