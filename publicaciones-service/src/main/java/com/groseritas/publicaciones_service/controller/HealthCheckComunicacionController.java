package com.groseritas.publicaciones_service.controller;

import com.groseritas.publicaciones_service.client.ModeracionClient;
import com.groseritas.publicaciones_service.dto.RestriccionResponse;
import com.groseritas.publicaciones_service.event.PublicacionReportadaEvent;
import com.groseritas.publicaciones_service.messaging.PublicacionEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/test-comunicacion")
public class HealthCheckComunicacionController {

    private final ModeracionClient moderacionClient;
    private final PublicacionEventPublisher eventPublisher;

    public HealthCheckComunicacionController(ModeracionClient moderacionClient,
                                             PublicacionEventPublisher eventPublisher) {
        this.moderacionClient = moderacionClient;
        this.eventPublisher = eventPublisher;
    }

    @GetMapping("/autor/{autorId}")
    public ResponseEntity<RestriccionResponse> probarLlamada(@PathVariable String autorId) {
        return ResponseEntity.ok(moderacionClient.consultarRestriccion(autorId));
    }

    @PostMapping("/reportar")
    public ResponseEntity<Map<String, Object>> probarEventoReporte(@RequestBody PublicacionReportadaEvent request) {
        PublicacionReportadaEvent evento = new PublicacionReportadaEvent(
                request.publicacionId() != null ? request.publicacionId() : 1L,
                request.textoPublicacion() != null ? request.textoPublicacion() : "Texto de prueba reportado",
                request.autorPublicacionId() != null ? request.autorPublicacionId() : "autor-1",
                request.reportanteId() != null ? request.reportanteId() : "usuario-2",
                request.motivo() != null ? request.motivo() : "Spam en cartelera",
                LocalDateTime.now().toString()
        );
        eventPublisher.publicarEventoReporte(evento);
        return ResponseEntity.accepted().body(Map.of("estado", "Evento PublicacionReportada publicado"));
    }
}