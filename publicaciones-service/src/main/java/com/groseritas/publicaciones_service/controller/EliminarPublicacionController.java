package com.groseritas.publicaciones_service.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.publicaciones_service.seguridad.UsuarioActual;
import com.groseritas.publicaciones_service.service.EliminarPublicacionService;

/**
 * DELETE /api/publicaciones/{id}: el autor elimina su publicación (HU-03).
 *
 * 204 si se borró, 404 si no existe o está oculta, 403 si es de otro (con el cuerpo genérico de
 * seguridad). La matriz deja pasar a autor y moderador; la propiedad se decide en el servicio con
 * el {@code sub} del token.
 */
@RestController
@RequestMapping("/api/publicaciones")
public class EliminarPublicacionController {

    private final EliminarPublicacionService eliminar;
    private final UsuarioActual usuarioActual;

    public EliminarPublicacionController(EliminarPublicacionService eliminar, UsuarioActual usuarioActual) {
        this.eliminar = eliminar;
        this.usuarioActual = usuarioActual;
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable long id) {
        eliminar.eliminar(id, usuarioActual.id());
        return ResponseEntity.noContent().build();
    }
}
