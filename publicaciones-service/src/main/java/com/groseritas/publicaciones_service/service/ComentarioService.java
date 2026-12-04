package com.groseritas.publicaciones_service.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.publicaciones_service.dominio.comentario.Comentario;
import com.groseritas.publicaciones_service.dto.ComentarioResponse;
import com.groseritas.publicaciones_service.repository.ComentarioRepository;

/**
 * Comentar una publicación (HU-12). Solo se comentan publicaciones visibles.
 *
 * Una restricción del autor no le impide comentar: HU-06 limita publicar, no comentar
 * (lo confirmó el equipo el 2026-12-03).
 */
@Service
public class ComentarioService {

    private final ComentarioRepository comentarios;
    private final ConsultaPublicacionService publicaciones;

    public ComentarioService(ComentarioRepository comentarios, ConsultaPublicacionService publicaciones) {
        this.comentarios = comentarios;
        this.publicaciones = publicaciones;
    }

    /**
     * @throws com.groseritas.publicaciones_service.dominio.comentario.ComentarioVacioException 400
     * @throws com.groseritas.publicaciones_service.dominio.comentario.ComentarioDemasiadoLargoException 400
     * @throws com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException
     *         si la publicación no existe o está oculta (404)
     */
    @Transactional
    public ComentarioResponse comentar(long publicacionId, String texto, UUID autorId) {
        // El texto se valida primero: un comentario vacío es 400 aunque la publicación no exista.
        Comentario comentario = Comentario.crear(publicacionId, autorId, texto);
        publicaciones.exigirVisible(publicacionId);
        return ComentarioResponse.desde(comentarios.save(comentario));
    }
}
