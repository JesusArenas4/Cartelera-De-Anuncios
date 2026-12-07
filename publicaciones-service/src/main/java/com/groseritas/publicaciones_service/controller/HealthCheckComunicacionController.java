package com.groseritas.publicaciones_service.controller;

import com.groseritas.publicaciones_service.client.ModeracionClient;
import com.groseritas.publicaciones_service.client.RestriccionVigente;
import com.groseritas.publicaciones_service.event.PublicacionReportadaEvent;
import com.groseritas.publicaciones_service.messaging.PublicacionEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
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
    public ResponseEntity<RestriccionVigente> probarLlamada(@PathVariable String autorId) {
        return ResponseEntity.ok(moderacionClient.restriccionVigente(autorId));
    }

    @PostMapping("/reportar")
    public ResponseEntity<Map<String, Object>> probarEventoReporte(@RequestBody SolicitudPrueba request) {
        PublicacionReportadaEvent evento = PublicacionReportadaEvent.nuevo(
                request.publicacionId() != null ? request.publicacionId() : 1L,
                request.textoPublicacion() != null ? request.textoPublicacion() : "Texto de prueba reportado",
                request.autorPublicacionId() != null ? request.autorPublicacionId() : "autor-1",
                request.motivo() != null ? request.motivo() : "Spam en cartelera",
                request.reportanteId() != null ? request.reportanteId() : "usuario-2",
                Instant.now()
        );
        eventPublisher.publicarEventoReporte(evento);
        return ResponseEntity.accepted().body(Map.of("estado", "Evento PublicacionReportada publicado"));
    }

    /** Campos que el endpoint de prueba acepta; el resto del evento (eventId, versión, instante) lo arma el servidor. */
    public record SolicitudPrueba(
            Long publicacionId,
            String textoPublicacion,
            String autorPublicacionId,
            String reportanteId,
            String motivo
    ) {}
}