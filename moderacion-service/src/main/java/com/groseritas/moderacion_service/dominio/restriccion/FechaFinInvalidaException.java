package com.groseritas.moderacion_service.dominio.restriccion;

import com.groseritas.moderacion_service.dominio.error.ErrorDominio;

/** Restringir a un autor exige una fecha de fin estrictamente futura (HU-19). Responde 400. */
public class FechaFinInvalidaException extends ErrorDominio {

    public FechaFinInvalidaException() {
        super(Tipo.DATO_INVALIDO, "La fecha de fin es obligatoria y debe ser posterior al momento actual.");
    }
}