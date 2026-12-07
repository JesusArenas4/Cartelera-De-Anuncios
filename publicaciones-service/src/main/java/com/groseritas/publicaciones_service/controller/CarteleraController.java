package com.groseritas.publicaciones_service.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.publicaciones_service.dto.PaginaResponse;
import com.groseritas.publicaciones_service.dto.PublicacionResumenResponse;
import com.groseritas.publicaciones_service.service.CarteleraService;

/** GET /api/publicaciones: la cartelera paginada por cursor y filtrable (HU-04, HU-05). */
@RestController
@RequestMapping("/api/publicaciones")
public class CarteleraController {

    private final CarteleraService cartelera;

    public CarteleraController(CarteleraService cartelera) {
        this.cartelera = cartelera;
    }

    @GetMapping
    public PaginaResponse<PublicacionResumenResponse> listar(
            @RequestParam(required = false) String categoria,
            @RequestParam(required = false) String autorId,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) Integer tamano) {
        return cartelera.listar(categoria, autorId, cursor, tamano);
    }
}
