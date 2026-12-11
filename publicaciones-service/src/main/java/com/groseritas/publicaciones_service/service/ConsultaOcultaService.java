package com.groseritas.publicaciones_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.dto.PublicacionResponse;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;

/**
 * El moderador abre una publicación oculta para revisar lo que se retiró (HU-21).
 *
 * Solo entrega ocultas: una visible se lee por el detalle de siempre (HU-11), así que aquí responde
 * 404 igual que si no existiera. Que solo entre el moderador lo decide la cadena de seguridad.
 */
@Service
public class ConsultaOcultaService {

    private final PublicacionRepository repositorio;

    public ConsultaOcultaService(PublicacionRepository repositorio) {
        this.repositorio = repositorio;
    }

    /** @throws PublicacionNoEncontradaException si no existe o no está oculta (404) */
    @Transactional(readOnly = true)
    public PublicacionResponse oculta(long id) {
        return repositorio.findByIdAndEstado(id, EstadoPublicacion.OCULTA)
                .map(PublicacionResponse::desde)
                .orElseThrow(PublicacionNoEncontradaException::new);
    }
}
