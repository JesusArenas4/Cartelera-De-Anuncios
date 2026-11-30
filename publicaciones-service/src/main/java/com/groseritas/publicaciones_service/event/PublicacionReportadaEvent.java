package com.groseritas.publicaciones_service.event;

public record PublicacionReportadaEvent(
        Long publicacionId,
        String textoPublicacion,
        String autorPublicacionId,
        String reportanteId,
        String motivo,
        String fechaReporte
) {}