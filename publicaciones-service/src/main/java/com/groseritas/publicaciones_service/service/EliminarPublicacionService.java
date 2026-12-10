package com.groseritas.publicaciones_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.publicaciones_service.dominio.intervencion.AccionModerador;
import com.groseritas.publicaciones_service.dominio.intervencion.JustificacionVaciaException;
import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.NoEsPropietarioException;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;

/**
 * El autor elimina su publicación (HU-03), o un moderador borra una ajena con justificación
 * (HU-22). El borrado es definitivo y sus comentarios se van con ella (ON DELETE CASCADE en V3);
 * la constancia de la intervención queda en intervenciones_moderador.
 *
 * Una publicación oculta por moderación responde como si no existiera, también para el moderador:
 * es la evidencia del caso (HU-21) y se resuelve por ese flujo, no borrándola.
 */
@Service
public class EliminarPublicacionService {

    private final PublicacionRepository repositorio;
    private final IntervencionModeradorService intervenciones;

    public EliminarPublicacionService(PublicacionRepository repositorio,
            IntervencionModeradorService intervenciones) {
        this.repositorio = repositorio;
        this.intervenciones = intervenciones;
    }

    /**
     * @param solicitante el {@code sub} del token de quien pide borrar
     * @param esModerador si el token trae el rol moderador
     * @param justificacion lo que escribió el moderador; para el dueño se ignora
     * @throws PublicacionNoEncontradaException si no existe o está oculta (404)
     * @throws NoEsPropietarioException si existe pero no es suya y no es moderador (403)
     * @throws JustificacionVaciaException si es moderador sobre lo ajeno y no justificó (400)
     */
    @Transactional
    public void eliminar(long id, String solicitante, boolean esModerador, String justificacion) {
        Publicacion publicacion = repositorio.findByIdAndEstado(id, EstadoPublicacion.VISIBLE)
                .orElseThrow(PublicacionNoEncontradaException::new);
        intervenciones.exigirPermiso(publicacion, solicitante, esModerador, AccionModerador.ELIMINAR,
                justificacion);
        repositorio.delete(publicacion);
    }
}
