package com.groseritas.moderacion_service.dominio.resolucion;

import com.groseritas.moderacion_service.dominio.error.ErrorDominio;

/** Resolver un caso exige escribir por qué (RF-08). Responde 400. */
public class JustificacionVaciaException extends ErrorDominio {

    public JustificacionVaciaException() {
        super(Tipo.DATO_INVALIDO, "La justificación es obligatoria para resolver un caso.");
    }
}
