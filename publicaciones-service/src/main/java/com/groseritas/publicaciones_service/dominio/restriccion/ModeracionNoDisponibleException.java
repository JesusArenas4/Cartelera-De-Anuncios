package com.groseritas.publicaciones_service.dominio.restriccion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/**
 * No se pudo saber si el autor está restringido porque moderacion-service no respondió a tiempo
 * o respondió con error. La publicación se rechaza (fail-closed, 503): sin esa respuesta no hay
 * forma de cumplir RF-02, y aceptar a ciegas dejaría publicar a un autor sancionado.
 */
public class ModeracionNoDisponibleException extends ErrorDominio {

    public ModeracionNoDisponibleException(Throwable causa) {
        super(Tipo.NO_DISPONIBLE, "No se pudo comprobar si puede publicar. Intente de nuevo en unos minutos.", causa);
    }
}
