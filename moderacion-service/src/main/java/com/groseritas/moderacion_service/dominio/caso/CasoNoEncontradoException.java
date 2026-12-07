package com.groseritas.moderacion_service.dominio.caso;

import com.groseritas.moderacion_service.dominio.error.ErrorDominio;

/** No hay un caso con ese id; la api responde 404 (HU-16). */
public class CasoNoEncontradoException extends ErrorDominio {

    public CasoNoEncontradoException(Long id) {
        super(Tipo.NO_ENCONTRADO, "No existe el caso " + id);
    }
}
