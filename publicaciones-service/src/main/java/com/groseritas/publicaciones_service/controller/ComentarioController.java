package com.groseritas.publicaciones_service.controller;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.publicaciones_service.dto.ComentarRequest;
import com.groseritas.publicaciones_service.dto.ComentarioResponse;
import com.groseritas.publicaciones_service.seguridad.UsuarioActual;
import com.groseritas.publicaciones_service.service.ComentarioService;

/** Comentarios de una publicación (HU-12). La matriz deja comentar solo al rol autor. */
@RestController
@RequestMapping("/api/publicaciones/{publicacionId}/comentarios")
public class ComentarioController {

    private final ComentarioService comentarios;
    private final UsuarioActual usuarioActual;

    public ComentarioController(ComentarioService comentarios, UsuarioActual usuarioActual) {
        this.comentarios = comentarios;
        this.usuarioActual = usuarioActual;
    }

    @PostMapping
    public ResponseEntity<ComentarioResponse> comentar(@PathVariable long publicacionId,
            @RequestBody ComentarRequest solicitud) {
        UUID autorId = UUID.fromString(usuarioActual.id());
        ComentarioResponse creado = comentarios.comentar(publicacionId, solicitud.texto(), autorId);
        URI ubicacion = URI.create("/api/publicaciones/" + publicacionId + "/comentarios/" + creado.id());
        return ResponseEntity.created(ubicacion).body(creado);
    }
}
