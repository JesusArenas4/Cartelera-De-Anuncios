package com.groseritas.moderacion_service.dominio.resolucion;

import com.groseritas.moderacion_service.dominio.error.ErrorDominio;

/** La página o el tamaño pedidos al registro de decisiones no son válidos (HU-20). Responde 400. */
public class ParametroPaginaInvalidoException extends ErrorDominio {

    public ParametroPaginaInvalidoException(String mensaje) {
        super(Tipo.DATO_INVALIDO, mensaje);
    }
}
