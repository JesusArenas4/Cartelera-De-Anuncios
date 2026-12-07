package com.groseritas.publicaciones_service.controller;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.publicaciones_service.dto.ComentarRequest;
import com.groseritas.publicaciones_service.dto.ComentarioResponse;
import com.groseritas.publicaciones_service.dto.PaginaResponse;
import com.groseritas.publicaciones_service.seguridad.UsuarioActual;
import com.groseritas.publicaciones_service.service.ComentarioService;
import com.groseritas.publicaciones_service.service.ConsultaComentariosService;

/**
 * Comentarios de una publicación: comentar (HU-12, solo autor) y leerlos por páginas (HU-13,
 * autor y moderador).
 */
@RestController
@RequestMapping("/api/publicaciones/{publicacionId}/comentarios")
public class ComentarioController {

    private final ComentarioService comentarios;
    private final ConsultaComentariosService consulta;
    private final UsuarioActual usuarioActual;

    public ComentarioController(ComentarioService comentarios, ConsultaComentariosService consulta,
            UsuarioActual usuarioActual) {
        this.comentarios = comentarios;
        this.consulta = consulta;
        this.usuarioActual = usuarioActual;
    }

    @GetMapping
    public PaginaResponse<ComentarioResponse> listar(@PathVariable long publicacionId,
            @RequestParam(required = false) String cursor, @RequestParam(required = false) Integer tamano) {
        return consulta.listar(publicacionId, cursor, tamano);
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
