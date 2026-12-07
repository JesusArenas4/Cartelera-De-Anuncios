package com.groseritas.moderacion_service.dominio.caso;

import com.groseritas.moderacion_service.dominio.error.ErrorDominio;

/** Un parámetro de la cola de casos viene mal formado (página o tamaño); la api responde 400. */
public class FiltroCasoInvalidoException extends ErrorDominio {

    public FiltroCasoInvalidoException(String mensaje) {
        super(Tipo.DATO_INVALIDO, mensaje);
    }
}
