package com.groseritas.moderacion_service.event;

public record PublicacionReportadaEvent(
        Long publicacionId,
        String textoPublicacion,
        String autorPublicacionId,
        String reportanteId,
        String motivo,
        String fechaReporte
) {}