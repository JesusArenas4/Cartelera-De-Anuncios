package com.groseritas.publicaciones_service.service;

import com.groseritas.publicaciones_service.aplicacion.VerificadorRestriccion;
import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.intervencion.AccionModerador;
import com.groseritas.publicaciones_service.dominio.intervencion.JustificacionVaciaException;
import com.groseritas.publicaciones_service.dominio.publicacion.NoEsPropietarioException;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.dto.CrearPublicacionRequest;
import com.groseritas.publicaciones_service.dto.EditarPublicacionRequest;
import com.groseritas.publicaciones_service.dto.PublicacionResponse;
import com.groseritas.publicaciones_service.event.PublicacionCreadaEvent;
import com.groseritas.publicaciones_service.messaging.PublicacionEventPublisher;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@Service
public class PublicacionService {

    private final PublicacionRepository publicacionRepository;
    private final VerificadorRestriccion verificadorRestriccion;
    private final PublicacionEventPublisher eventos;
    private final AlmacenImagenesService almacenImagenes;
    private final IntervencionModeradorService intervenciones;

    public PublicacionService(
            PublicacionRepository publicacionRepository,
            VerificadorRestriccion verificadorRestriccion,
            PublicacionEventPublisher eventos,
            AlmacenImagenesService almacenImagenes,
            IntervencionModeradorService intervenciones) {
        this.publicacionRepository = publicacionRepository;
        this.verificadorRestriccion = verificadorRestriccion;
        this.eventos = eventos;
        this.almacenImagenes = almacenImagenes;
        this.intervenciones = intervenciones;
    }

    @Transactional
    public PublicacionResponse crear(CrearPublicacionRequest request, UUID autorId) {
        return crear(request, List.of(), autorId);
    }

    @Transactional
    public PublicacionResponse crear(CrearPublicacionRequest request, List<MultipartFile> imagenes, UUID autorId) {
        Categoria categoria = Categoria.desdeTexto(request.categoria());
        verificadorRestriccion.exigirQuePuedaPublicar();

        List<String> clavesSubidas = almacenImagenes.subirImagenes(imagenes);
        try {
            Publicacion publicacion = Publicacion.crear(
                    request.titulo(),
                    request.cuerpo(),
                    categoria,
                    autorId,
                    clavesSubidas
            );
            Publicacion guardada = publicacionRepository.save(publicacion);
            eventos.publicarPublicacionCreada(new PublicacionCreadaEvent(
                    guardada.getId(),
                    guardada.getAutorId().toString(),
                    guardada.getTitulo(),
                    guardada.getCuerpo(),
                    String.valueOf(guardada.getFechaCreacion())));
            return PublicacionResponse.desde(guardada);
        } catch (RuntimeException ex) {
            almacenImagenes.eliminarSilenciosamente(clavesSubidas);
            throw ex;
        }
    }

    /**
     * El autor edita su publicación (HU-02) o un moderador corrige una ajena con justificación
     * (HU-22).
     *
     * @param solicitante el {@code sub} del token de quien pide editar
     * @param esModerador si el token trae el rol moderador
     * @throws PublicacionNoEncontradaException si no existe (404)
     * @throws NoEsPropietarioException si no es suya y no es moderador (403)
     * @throws JustificacionVaciaException si es moderador sobre lo ajeno y no justificó (400)
     */
    @Transactional
    public PublicacionResponse editar(Long id, EditarPublicacionRequest request, String solicitante,
            boolean esModerador) {
        Publicacion publicacion = publicacionRepository.findById(id)
                .orElseThrow(() -> new PublicacionNoEncontradaException(id));

        intervenciones.exigirPermiso(publicacion, solicitante, esModerador, AccionModerador.EDITAR,
                request.justificacion());

        Categoria categoria = Categoria.desdeTexto(request.categoria());
        publicacion.editar(request.titulo(), request.cuerpo(), categoria);
        Publicacion actualizada = publicacionRepository.save(publicacion);
        return PublicacionResponse.desde(actualizada);
    }
}