package com.groseritas.moderacion_service.dto;

import java.util.List;

import com.groseritas.moderacion_service.aplicacion.ColaService.Cola;

/**
 * Respuesta de GET /api/casos: una página de la cola y el total de pendientes, que el cliente
 * muestra en su contador.
 */
public record ColaResponse(
        List<CasoPendienteResponse> elementos,
        int pagina,
        int tamano,
        long totalPendientes,
        boolean hayMas) {

    public static ColaResponse desde(Cola cola) {
        return new ColaResponse(cola.casos().stream().map(CasoPendienteResponse::desde).toList(),
                cola.pagina(), cola.tamano(), cola.totalPendientes(), cola.hayMas());
    }
}
