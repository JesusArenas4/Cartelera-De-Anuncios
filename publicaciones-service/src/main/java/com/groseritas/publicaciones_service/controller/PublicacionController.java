package com.groseritas.publicaciones_service.controller;

import com.groseritas.publicaciones_service.dto.CrearPublicacionRequest;
import com.groseritas.publicaciones_service.dto.EditarPublicacionRequest;
import com.groseritas.publicaciones_service.dto.PublicacionResponse;
import com.groseritas.publicaciones_service.seguridad.UsuarioActual;
import com.groseritas.publicaciones_service.service.PublicacionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/publicaciones")
public class PublicacionController {

    private final PublicacionService publicacionService;
    private final UsuarioActual usuarioActual;

    public PublicacionController(PublicacionService publicacionService, UsuarioActual usuarioActual) {
        this.publicacionService = publicacionService;
        this.usuarioActual = usuarioActual;
    }

    @PostMapping
    public ResponseEntity<PublicacionResponse> publicar(@Valid @RequestBody CrearPublicacionRequest request) {
        UUID autorId = UUID.fromString(usuarioActual.id());
        PublicacionResponse creada = publicacionService.crear(request, autorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(creada);
    }

    @PutMapping("/{id}")
    public ResponseEntity<PublicacionResponse> editar(
            @PathVariable Long id,
            @Valid @RequestBody EditarPublicacionRequest request) {
        UUID autorId = UUID.fromString(usuarioActual.id());
        PublicacionResponse actualizada = publicacionService.editar(id, request, autorId);
        return ResponseEntity.ok(actualizada);
    }
}