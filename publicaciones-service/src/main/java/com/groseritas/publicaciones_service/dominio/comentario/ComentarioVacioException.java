package com.groseritas.publicaciones_service.dominio.comentario;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/** El comentario no tiene texto (o solo espacios); la api responde 400. */
public class ComentarioVacioException extends ErrorDominio {

    public ComentarioVacioException() {
        super(Tipo.DATO_INVALIDO, "El comentario no puede estar vacío");
    }
}
