package com.groseritas.publicaciones_service.dominio.restriccion;

import java.time.Instant;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/**
 * El autor tiene una restricción vigente y no puede publicar (RF-02). Responde 403 con el motivo
 * y la fecha de fin, para que sepa cuándo puede volver a publicar (HU-06).
 */
public class AutorRestringidoException extends ErrorDominio {

    private final String motivo;
    private final Instant fin;

    public AutorRestringidoException(String motivo, Instant fin) {
        super(Tipo.PROHIBIDO, "Tiene una restricción vigente y no puede publicar por ahora.");
        this.motivo = motivo;
        this.fin = fin;
    }

    public String motivo() {
        return motivo;
    }

    public Instant fin() {
        return fin;
    }
}
