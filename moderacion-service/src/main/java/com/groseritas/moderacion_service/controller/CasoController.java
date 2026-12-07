package com.groseritas.moderacion_service.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.moderacion_service.aplicacion.ColaService;
import com.groseritas.moderacion_service.aplicacion.DetalleCasoService;
import com.groseritas.moderacion_service.dto.ColaResponse;
import com.groseritas.moderacion_service.dto.DetalleCasoResponse;

/**
 * Casos de moderación: GET /api/casos, la cola de pendientes del más antiguo al más reciente
 * (HU-15), y GET /api/casos/{id}, la evidencia completa de un caso (HU-16).
 *
 * Solo el moderador: la cadena de seguridad cierra a los autores todo lo que no sea la consulta
 * de restricción vigente, así que un autor recibe 403 antes de llegar aquí, exista o no el caso.
 */
@RestController
@RequestMapping("/api/casos")
public class CasoController {

    private final ColaService cola;
    private final DetalleCasoService detalle;

    public CasoController(ColaService cola, DetalleCasoService detalle) {
        this.cola = cola;
        this.detalle = detalle;
    }

    @GetMapping
    public ColaResponse pendientes(
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamano) {
        return ColaResponse.desde(cola.pendientes(pagina, tamano));
    }

    @GetMapping("/{id}")
    public DetalleCasoResponse detalle(@PathVariable Long id) {
        return DetalleCasoResponse.desde(detalle.detalle(id));
    }
}
