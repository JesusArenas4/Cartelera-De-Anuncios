package com.groseritas.publicaciones_service.dominio.cartelera;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/**
 * El cursor no lo emitió el servicio (alterado, truncado o inventado); la api responde 400.
 * El mensaje no dice qué parte falló: el cursor es opaco para el cliente.
 */
public class CursorInvalidoException extends ErrorDominio {

    public CursorInvalidoException() {
        super(Tipo.DATO_INVALIDO, "El cursor de la cartelera no es válido");
    }
}
