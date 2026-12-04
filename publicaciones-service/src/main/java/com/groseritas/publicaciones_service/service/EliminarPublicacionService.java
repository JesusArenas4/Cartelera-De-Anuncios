package com.groseritas.publicaciones_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.NoEsPropietarioException;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;

/**
 * El autor elimina su publicación (HU-03). El borrado es definitivo y sus comentarios se van con
 * ella (ON DELETE CASCADE en V3).
 *
 * Una publicación oculta por moderación responde como si no existiera: el autor no puede borrar lo
 * que el moderador retiró, porque es la evidencia del caso (HU-21). Borrar lo ajeno con
 * justificación es HU-22.
 */
@Service
public class EliminarPublicacionService {

    private final PublicacionRepository repositorio;

    public EliminarPublicacionService(PublicacionRepository repositorio) {
        this.repositorio = repositorio;
    }

    /**
     * @param solicitante el {@code sub} del token de quien pide borrar
     * @throws PublicacionNoEncontradaException si no existe o está oculta (404)
     * @throws NoEsPropietarioException si existe pero no es suya (403)
     */
    @Transactional
    public void eliminar(long id, String solicitante) {
        Publicacion publicacion = repositorio.findByIdAndEstado(id, EstadoPublicacion.VISIBLE)
                .orElseThrow(PublicacionNoEncontradaException::new);
        if (!publicacion.esDe(solicitante)) {
            throw new NoEsPropietarioException();
        }
        repositorio.delete(publicacion);
    }
}
