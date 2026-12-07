package com.groseritas.publicaciones_service.controller;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.publicaciones_service.aplicacion.ReportarPublicacion;
import com.groseritas.publicaciones_service.dto.ReportarPublicacionRequest;
import com.groseritas.publicaciones_service.dto.ReporteResponse;
import com.groseritas.publicaciones_service.seguridad.UsuarioActual;

import jakarta.validation.Valid;

/**
 * POST /api/publicaciones/{id}/reportes (HU-07). Solo el autor reporta: la regla está en
 * ConfiguracionSeguridad. Quién reporta sale del token; un id en el cuerpo se ignora (RQ-01).
 *
 * Responde 202 porque el caso lo abre moderacion-service de forma asíncrona.
 */
@RestController
@RequestMapping("/api/publicaciones")
public class ReporteController {

    private final ReportarPublicacion reportarPublicacion;
    private final UsuarioActual usuarioActual;

    public ReporteController(ReportarPublicacion reportarPublicacion, UsuarioActual usuarioActual) {
        this.reportarPublicacion = reportarPublicacion;
        this.usuarioActual = usuarioActual;
    }

    @PostMapping("/{id}/reportes")
    public ResponseEntity<ReporteResponse> reportar(@PathVariable Long id,
            @Valid @RequestBody ReportarPublicacionRequest request) {
        UUID reportanteId = UUID.fromString(usuarioActual.id());
        return ResponseEntity.accepted().body(reportarPublicacion.reportar(id, reportanteId, request.motivo()));
    }
}
