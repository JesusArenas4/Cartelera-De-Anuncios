package com.groseritas.publicaciones_service.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.publicaciones_service.dto.PublicacionResponse;
import com.groseritas.publicaciones_service.service.ConsultaOcultaService;

/**
 * GET /api/publicaciones/ocultas/{id}: el moderador ve una publicación oculta (HU-21).
 *
 * 200 con la publicación, 404 si no existe o no está oculta, 403 genérico para el autor (la
 * cadena de seguridad lo rechaza antes de llegar aquí).
 */
@RestController
@RequestMapping("/api/publicaciones/ocultas")
public class ConsultaOcultaController {

    private final ConsultaOcultaService consulta;

    public ConsultaOcultaController(ConsultaOcultaService consulta) {
        this.consulta = consulta;
    }

    @GetMapping("/{id}")
    public PublicacionResponse oculta(@PathVariable long id) {
        return consulta.oculta(id);
    }
}
