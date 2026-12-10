package com.groseritas.moderacion_service.dominio.marcado;

import com.groseritas.moderacion_service.dominio.error.ErrorDominio;

/** No hay una regla con ese id; la api responde 404 (HU-23). */
public class ReglaNoEncontradaException extends ErrorDominio {

    public ReglaNoEncontradaException(String id) {
        super(Tipo.NO_ENCONTRADO, "No existe la regla " + id);
    }
}
