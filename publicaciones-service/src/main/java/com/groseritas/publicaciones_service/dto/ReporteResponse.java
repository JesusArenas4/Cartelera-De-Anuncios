package com.groseritas.publicaciones_service.dto;

/**
 * Confirmación del reporte. A propósito no trae quién reportó (RQ-01): lo único que sale es la
 * publicación reportada y que el reporte quedó recibido.
 */
public record ReporteResponse(Long publicacionId, String estado) {

    public static final String RECIBIDO = "RECIBIDO";

    public static ReporteResponse recibido(Long publicacionId) {
        return new ReporteResponse(publicacionId, RECIBIDO);
    }
}
