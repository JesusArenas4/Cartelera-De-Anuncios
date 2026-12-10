package com.groseritas.publicaciones_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.publicaciones_service.dominio.intervencion.AccionModerador;
import com.groseritas.publicaciones_service.dominio.intervencion.IntervencionModerador;
import com.groseritas.publicaciones_service.dominio.intervencion.JustificacionDemasiadoLargaException;
import com.groseritas.publicaciones_service.dominio.intervencion.JustificacionVaciaException;
import com.groseritas.publicaciones_service.dominio.publicacion.NoEsPropietarioException;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.repository.IntervencionModeradorRepository;

/**
 * Quién puede editar o borrar una publicación (HU-02, HU-03, HU-22).
 *
 * El dueño puede siempre y no deja rastro. Un moderador puede tocar lo ajeno solo si escribe una
 * justificación, y la acción queda registrada con fecha, moderador, justificación y publicación.
 * Cualquier otro recibe el 403 genérico.
 *
 * Corre dentro de la transacción de quien la llama: si la edición o el borrado fallan después, el
 * registro tampoco queda.
 */
@Service
public class IntervencionModeradorService {

    private final IntervencionModeradorRepository repositorio;

    public IntervencionModeradorService(IntervencionModeradorRepository repositorio) {
        this.repositorio = repositorio;
    }

    /**
     * @param solicitante el {@code sub} del token de quien pide la acción
     * @param esModerador si el token trae el rol moderador
     * @param justificacion lo que escribió el moderador; para el dueño se ignora
     * @throws NoEsPropietarioException si no es el dueño ni moderador (403)
     * @throws JustificacionVaciaException si es moderador sobre lo ajeno y no justificó (400)
     * @throws JustificacionDemasiadoLargaException si la justificación es demasiado larga (400)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void exigirPermiso(Publicacion publicacion, String solicitante, boolean esModerador,
            AccionModerador accion, String justificacion) {
        if (publicacion.esDe(solicitante)) {
            return;
        }
        if (!esModerador) {
            throw new NoEsPropietarioException(publicacion.getId());
        }
        repositorio.save(IntervencionModerador.registrar(publicacion.getId(), solicitante, accion, justificacion));
    }
}
