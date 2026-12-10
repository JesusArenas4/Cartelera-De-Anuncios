package com.groseritas.publicaciones_service.dominio.intervencion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/** La justificación pasa del largo que guarda la tabla; la api responde 400. */
public class JustificacionDemasiadoLargaException extends ErrorDominio {

    public JustificacionDemasiadoLargaException() {
        super(Tipo.DATO_INVALIDO, "La justificación no puede superar los "
                + IntervencionModerador.LARGO_MAXIMO_JUSTIFICACION + " caracteres");
    }
}
