package com.groseritas.publicaciones_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.dto.PublicacionResponse;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;

/**
 * El detalle de una publicación (HU-11). Una oculta no se entrega: responde igual que si no
 * existiera. El moderador ve las ocultas por su propio endpoint (HU-21).
 */
@Service
public class ConsultaPublicacionService {

    private final PublicacionRepository repositorio;

    public ConsultaPublicacionService(PublicacionRepository repositorio) {
        this.repositorio = repositorio;
    }

    /** @throws PublicacionNoEncontradaException si no existe o está oculta (404) */
    @Transactional(readOnly = true)
    public PublicacionResponse detalle(long id) {
        return repositorio.findByIdAndEstado(id, EstadoPublicacion.VISIBLE)
                .map(PublicacionResponse::desde)
                .orElseThrow(PublicacionNoEncontradaException::new);
    }

    /** @throws PublicacionNoEncontradaException si no existe o está oculta (404) */
    @Transactional(readOnly = true)
    public void exigirVisible(long id) {
        if (!repositorio.existsByIdAndEstado(id, EstadoPublicacion.VISIBLE)) {
            throw new PublicacionNoEncontradaException();
        }
    }
}
