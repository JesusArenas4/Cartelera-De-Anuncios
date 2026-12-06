package com.groseritas.moderacion_service.event;

/**
 * Evento PublicacionCreada tal como llega de publicaciones-service (HU-14).
 *
 * Trae una copia del texto para que moderacion-service no tenga que llamar de vuelta a
 * publicaciones-service: el caso guarda exactamente lo que se evaluó.
 */
public record PublicacionCreadaEvent(
        Long publicacionId,
        String autorId,
        String titulo,
        String cuerpo,
        String fechaCreacion
) {

    /** Título y cuerpo en un solo texto; las posiciones de la evidencia se miden sobre él. */
    public String textoEvaluado() {
        return titulo + "\n" + cuerpo;
    }
}
