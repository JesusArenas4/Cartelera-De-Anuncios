package com.groseritas.moderacion_service.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.moderacion_service.aplicacion.ResumenService;
import com.groseritas.moderacion_service.dto.ResumenResponse;

/** Resumen de carga de moderación; solo moderador (HU-24, RF-13). */
@RestController
@RequestMapping("/api/resumen")
public class ResumenController {

    private final ResumenService servicio;

    public ResumenController(ResumenService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public ResumenResponse obtener() {
        return servicio.obtenerResumen();
    }
}