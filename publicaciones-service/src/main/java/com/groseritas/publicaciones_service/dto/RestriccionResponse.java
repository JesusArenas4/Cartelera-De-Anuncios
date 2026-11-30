package com.groseritas.publicaciones_service.dto;

import java.time.LocalDateTime;

public record RestriccionResponse(
        boolean restringido,
        String motivo,
        LocalDateTime fechaFin
) {}
