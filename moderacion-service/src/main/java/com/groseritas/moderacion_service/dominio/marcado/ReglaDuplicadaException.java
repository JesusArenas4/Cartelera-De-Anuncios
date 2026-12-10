package com.groseritas.moderacion_service.dominio.marcado;

import com.groseritas.moderacion_service.dominio.error.ErrorDominio;

/** Ya hay una regla activa con ese término, una vez normalizado; la api responde 409 (HU-23). */
public class ReglaDuplicadaException extends ErrorDominio {

    public ReglaDuplicadaException(String termino) {
        super(Tipo.CONFLICTO, "Ya existe una regla activa con el término «" + termino + "»");
    }
}
