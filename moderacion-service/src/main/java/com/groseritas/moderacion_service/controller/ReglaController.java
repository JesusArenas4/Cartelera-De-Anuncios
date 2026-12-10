package com.groseritas.moderacion_service.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.moderacion_service.aplicacion.ReglaService;
import com.groseritas.moderacion_service.dto.NuevaReglaRequest;
import com.groseritas.moderacion_service.dto.ReglaResponse;

/**
 * Reglas de marcado (HU-23): GET /api/reglas las lista, POST /api/reglas agrega una y
 * POST /api/reglas/{id}/desactivacion la desactiva.
 *
 * Solo el moderador: la cadena de seguridad cierra a los autores todo lo que no sea la consulta
 * de restricción vigente.
 */
@RestController
@RequestMapping("/api/reglas")
public class ReglaController {

    private final ReglaService servicio;

    public ReglaController(ReglaService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<ReglaResponse> listar() {
        return servicio.listar().stream().map(ReglaResponse::desde).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReglaResponse agregar(@Valid @RequestBody NuevaReglaRequest solicitud) {
        return ReglaResponse.desde(servicio.agregar(solicitud.termino(), solicitud.categoriaSenal()));
    }

    @PostMapping("/{id}/desactivacion")
    public ReglaResponse desactivar(@PathVariable String id) {
        return ReglaResponse.desde(servicio.desactivar(id));
    }
}
