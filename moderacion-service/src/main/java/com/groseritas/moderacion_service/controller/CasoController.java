package com.groseritas.moderacion_service.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.moderacion_service.aplicacion.ColaService;
import com.groseritas.moderacion_service.aplicacion.DetalleCasoService;
import com.groseritas.moderacion_service.aplicacion.ResolucionService;
import com.groseritas.moderacion_service.dto.ColaResponse;
import com.groseritas.moderacion_service.dto.DetalleCasoResponse;
import com.groseritas.moderacion_service.dto.ResolucionResponse;
import com.groseritas.moderacion_service.dto.ResolverCasoRequest;
import com.groseritas.moderacion_service.seguridad.UsuarioActual;

import jakarta.validation.Valid;

/**
 * Casos de moderación: GET /api/casos, la cola de pendientes del más antiguo al más reciente
 * (HU-15); GET /api/casos/{id}, la evidencia completa de un caso (HU-16), y
 * POST /api/casos/{id}/resolucion, la decisión del moderador (HU-17).
 *
 * Solo el moderador: la cadena de seguridad cierra a los autores todo lo que no sea la consulta
 * de restricción vigente, así que un autor recibe 403 antes de llegar aquí, exista o no el caso.
 */
@RestController
@RequestMapping("/api/casos")
public class CasoController {

    private final ColaService cola;
    private final DetalleCasoService detalle;
    private final ResolucionService resolucion;
    private final UsuarioActual usuarioActual;

    public CasoController(ColaService cola, DetalleCasoService detalle, ResolucionService resolucion,
            UsuarioActual usuarioActual) {
        this.cola = cola;
        this.detalle = detalle;
        this.resolucion = resolucion;
        this.usuarioActual = usuarioActual;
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

    /** El moderador sale del token (RQ-01): el cuerpo solo trae la decisión y la justificación. */
    @PostMapping("/{id}/resolucion")
    public ResolucionResponse resolver(@PathVariable Long id, @Valid @RequestBody ResolverCasoRequest pedido) {
        return ResolucionResponse.desde(
                resolucion.resolver(id, pedido.decision(), pedido.justificacion(), pedido.fechaFin(),
                        usuarioActual.id()));
    }
}
