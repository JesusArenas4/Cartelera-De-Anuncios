package com.groseritas.publicaciones_service.dominio.intervencion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/** El moderador quiso tocar contenido ajeno sin decir por qué; la api responde 400. */
public class JustificacionVaciaException extends ErrorDominio {

    public JustificacionVaciaException() {
        super(Tipo.DATO_INVALIDO, "La justificación es obligatoria para editar o borrar contenido ajeno");
    }
}
