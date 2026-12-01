package com.groseritas.publicaciones_service.dominio.cartelera;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/** Un filtro de la cartelera viene mal formado; la api responde 400. */
public class FiltroInvalidoException extends ErrorDominio {

    public FiltroInvalidoException(String mensaje) {
        super(Tipo.DATO_INVALIDO, mensaje);
    }
}
