package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/** Un autor intentó reportar su propia publicación (HU-07): se responde 400. */
public class ReporteSobrePropiaException extends ErrorDominio {

    public ReporteSobrePropiaException() {
        super(Tipo.DATO_INVALIDO, "No puede reportar su propia publicación.");
    }
}
