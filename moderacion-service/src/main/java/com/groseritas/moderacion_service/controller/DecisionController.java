package com.groseritas.moderacion_service.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.moderacion_service.aplicacion.RegistroDecisionesService;
import com.groseritas.moderacion_service.dto.RegistroDecisionesResponse;

/**
 * GET /api/decisiones: el registro de decisiones paginado (HU-20, RF-10). Solo el moderador; la
 * cadena de seguridad cierra el resto a los autores.
 *
 * Solo hay GET a propósito: no existe un endpoint para editar ni borrar una decisión, así que un
 * PUT, PATCH o DELETE responde 405 incluso al moderador.
 */
@RestController
@RequestMapping("/api/decisiones")
public class DecisionController {

    private final RegistroDecisionesService registro;

    public DecisionController(RegistroDecisionesService registro) {
        this.registro = registro;
    }

    @GetMapping
    public RegistroDecisionesResponse consultar(
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamano) {
        return RegistroDecisionesResponse.desde(registro.consultar(pagina, tamano));
    }
}
