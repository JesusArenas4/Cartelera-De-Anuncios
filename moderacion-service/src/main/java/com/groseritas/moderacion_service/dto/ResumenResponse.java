package com.groseritas.moderacion_service.dto;

import java.util.List;

/** Respuesta de GET /api/resumen (HU-24, RF-13). */
public record ResumenResponse(
        long totalCasos,
        long pendientes,
        long resueltos,
        long totalDecisiones,
        double tiempoPromedioResolucionMinutos,
        List<MotivoConteo> porMotivo) {

    public record MotivoConteo(String motivo, long cantidad) {
    }
}