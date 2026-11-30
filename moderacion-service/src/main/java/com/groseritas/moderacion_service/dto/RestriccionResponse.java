package com.groseritas.moderacion_service.dto;

import java.time.LocalDateTime;

public record RestriccionResponse(
        boolean restringido,
        String motivo,
        LocalDateTime fechaFin
) {}