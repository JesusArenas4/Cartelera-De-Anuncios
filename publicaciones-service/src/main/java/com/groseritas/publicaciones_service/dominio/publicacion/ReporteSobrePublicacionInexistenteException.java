package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/** La publicación que se quiere reportar no existe (HU-07): se responde 404. */
public class ReporteSobrePublicacionInexistenteException extends ErrorDominio {

    public ReporteSobrePublicacionInexistenteException(Long publicacionId) {
        super(Tipo.NO_ENCONTRADO, "La publicación " + publicacionId + " no existe.");
    }
}
