package com.groseritas.publicaciones_service.controller;

import com.groseritas.publicaciones_service.dto.CrearPublicacionRequest;
import com.groseritas.publicaciones_service.dto.EditarPublicacionRequest;
import com.groseritas.publicaciones_service.dto.PublicacionResponse;
import com.groseritas.publicaciones_service.seguridad.UsuarioActual;
import com.groseritas.publicaciones_service.service.PublicacionService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/publicaciones")
public class PublicacionController {

    private final PublicacionService publicacionService;
    private final UsuarioActual usuarioActual;
    private final Validator validator;

    public PublicacionController(
            PublicacionService publicacionService,
            UsuarioActual usuarioActual,
            Validator validator) {
        this.publicacionService = publicacionService;
        this.usuarioActual = usuarioActual;
        this.validator = validator;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PublicacionResponse> publicar(@Valid @RequestBody CrearPublicacionRequest request) {
        UUID autorId = UUID.fromString(usuarioActual.id());
        PublicacionResponse creada = publicacionService.crear(request, autorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(creada);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PublicacionResponse> publicarConImagenes(
            @RequestParam("titulo") String titulo,
            @RequestParam("cuerpo") String cuerpo,
            @RequestParam("categoria") String categoria,
            @RequestPart(value = "imagenes", required = false) List<MultipartFile> imagenes) {
        CrearPublicacionRequest request = new CrearPublicacionRequest(titulo, cuerpo, categoria);
        Set<ConstraintViolation<CrearPublicacionRequest>> violaciones = validator.validate(request);
        if (!violaciones.isEmpty()) {
            throw new ConstraintViolationException(violaciones);
        }

        UUID autorId = UUID.fromString(usuarioActual.id());
        PublicacionResponse creada = publicacionService.crear(request, imagenes, autorId);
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