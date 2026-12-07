package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/**
 * No se pudo entregar el reporte al broker (503). Aquí el evento es la única copia del reporte:
 * si se descartara en silencio, el autor creería que reportó y el caso nunca llegaría a moderación.
 */
public class ReporteNoDisponibleException extends ErrorDominio {

    public ReporteNoDisponibleException(Throwable causa) {
        super(Tipo.NO_DISPONIBLE, "No se pudo enviar el reporte. Intente de nuevo en unos minutos.", causa);
    }
}
