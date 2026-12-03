package com.groseritas.publicaciones_service.service;

import com.groseritas.publicaciones_service.aplicacion.VerificadorRestriccion;
import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dto.CrearPublicacionRequest;
import com.groseritas.publicaciones_service.dto.PublicacionResponse;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class PublicacionService {

    private final PublicacionRepository publicacionRepository;
    private final VerificadorRestriccion verificadorRestriccion;

    public PublicacionService(PublicacionRepository publicacionRepository,
            VerificadorRestriccion verificadorRestriccion) {
        this.publicacionRepository = publicacionRepository;
        this.verificadorRestriccion = verificadorRestriccion;
    }

    @Transactional
    public PublicacionResponse crear(CrearPublicacionRequest request, UUID autorId) {
        Categoria categoria = Categoria.desdeTexto(request.categoria());
        // Después de validar lo barato y antes de guardar: un autor restringido no publica (HU-06).
        verificadorRestriccion.exigirQuePuedaPublicar();
        Publicacion publicacion = Publicacion.crear(
                request.titulo(),
                request.cuerpo(),
                categoria,
                autorId
        );
        Publicacion guardada = publicacionRepository.save(publicacion);
        return PublicacionResponse.desde(guardada);
    }
}