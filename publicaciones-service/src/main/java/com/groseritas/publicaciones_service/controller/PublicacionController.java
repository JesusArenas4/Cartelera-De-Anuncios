package com.groseritas.publicaciones_service.controller;

import com.groseritas.publicaciones_service.dto.CrearPublicacionRequest;
import com.groseritas.publicaciones_service.dto.PublicacionResponse;
import com.groseritas.publicaciones_service.service.PublicacionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/publicaciones")
public class PublicacionController {

    private final PublicacionService publicacionService;

    public PublicacionController(PublicacionService publicacionService) {
        this.publicacionService = publicacionService;
    }

    @PostMapping
    public ResponseEntity<PublicacionResponse> publicar(
            @Valid @RequestBody CrearPublicacionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID autorId = UUID.fromString(jwt.getSubject());
        PublicacionResponse creada = publicacionService.crear(request, autorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(creada);
    }
}