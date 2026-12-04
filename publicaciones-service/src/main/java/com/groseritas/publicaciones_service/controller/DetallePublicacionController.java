package com.groseritas.publicaciones_service.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.publicaciones_service.dto.PublicacionResponse;
import com.groseritas.publicaciones_service.service.ConsultaPublicacionService;

/** GET /api/publicaciones/{id}: el detalle de una publicación visible (HU-11). */
@RestController
@RequestMapping("/api/publicaciones")
public class DetallePublicacionController {

    private final ConsultaPublicacionService consulta;

    public DetallePublicacionController(ConsultaPublicacionService consulta) {
        this.consulta = consulta;
    }

    @GetMapping("/{id}")
    public PublicacionResponse detalle(@PathVariable long id) {
        return consulta.detalle(id);
    }
}
