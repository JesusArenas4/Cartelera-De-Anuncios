package com.groseritas.moderacion_service.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.moderacion_service.aplicacion.ColaService;
import com.groseritas.moderacion_service.dto.ColaResponse;

/**
 * GET /api/casos: la cola de casos pendientes, del más antiguo al más reciente (HU-15).
 *
 * Solo el moderador: la cadena de seguridad cierra a los autores todo lo que no sea la consulta
 * de restricción vigente, así que un autor recibe 403 antes de llegar aquí.
 */
@RestController
@RequestMapping("/api/casos")
public class CasoController {

    private final ColaService cola;

    public CasoController(ColaService cola) {
        this.cola = cola;
    }

    @GetMapping
    public ColaResponse pendientes(
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamano) {
        return ColaResponse.desde(cola.pendientes(pagina, tamano));
    }
}
