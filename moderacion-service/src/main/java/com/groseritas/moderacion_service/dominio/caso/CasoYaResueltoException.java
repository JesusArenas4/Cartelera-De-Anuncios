package com.groseritas.moderacion_service.dominio.caso;

import com.groseritas.moderacion_service.dominio.error.ErrorDominio;

/**
 * El caso ya tiene una decisión. Responde 409: es lo que recibe el segundo de dos moderadores
 * que resuelven el mismo caso a la vez.
 */
public class CasoYaResueltoException extends ErrorDominio {

    public CasoYaResueltoException(long casoId) {
        super(Tipo.CONFLICTO, "El caso " + casoId + " ya fue resuelto por otro moderador.");
    }
}
