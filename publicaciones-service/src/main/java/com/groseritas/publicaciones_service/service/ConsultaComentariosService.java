package com.groseritas.publicaciones_service.service;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.publicaciones_service.dominio.cartelera.Cursor;
import com.groseritas.publicaciones_service.dominio.cartelera.TamanoPagina;
import com.groseritas.publicaciones_service.dominio.comentario.Comentario;
import com.groseritas.publicaciones_service.dto.ComentarioResponse;
import com.groseritas.publicaciones_service.dto.PaginaResponse;
import com.groseritas.publicaciones_service.repository.ComentarioRepository;

/**
 * Los comentarios de una publicación visible, del más viejo al más nuevo, por páginas (HU-13).
 * Cada página son dos consultas fijas (¿está visible? y la página), tenga la publicación 3
 * comentarios o 3.000.
 */
@Service
public class ConsultaComentariosService {

    private final ComentarioRepository comentarios;
    private final ConsultaPublicacionService publicaciones;

    public ConsultaComentariosService(ComentarioRepository comentarios, ConsultaPublicacionService publicaciones) {
        this.comentarios = comentarios;
        this.publicaciones = publicaciones;
    }

    /**
     * @throws com.groseritas.publicaciones_service.dominio.cartelera.CursorInvalidoException 400
     * @throws com.groseritas.publicaciones_service.dominio.cartelera.FiltroInvalidoException tamaño fuera de rango (400)
     * @throws com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException
     *         si la publicación no existe o está oculta (404)
     */
    @Transactional(readOnly = true)
    public PaginaResponse<ComentarioResponse> listar(long publicacionId, String cursor, Integer tamano) {
        Cursor desde = cursor == null ? null : Cursor.decodificar(cursor);
        TamanoPagina pagina = TamanoPagina.de(tamano);
        publicaciones.exigirVisible(publicacionId);

        // Una de más para saber si hay otra página.
        Limit limite = Limit.of(pagina.valor() + 1);
        List<Comentario> encontrados = desde == null
                ? comentarios.primeros(publicacionId, limite)
                : comentarios.posteriores(publicacionId, desde.fecha(), desde.id(), limite);

        boolean hayMas = encontrados.size() > pagina.valor();
        List<Comentario> entregados = hayMas ? encontrados.subList(0, pagina.valor()) : encontrados;
        String siguiente = null;
        if (hayMas) {
            Comentario ultimo = entregados.get(entregados.size() - 1);
            siguiente = new Cursor(ultimo.getFechaCreacion(), ultimo.getId()).codificar();
        }
        return new PaginaResponse<>(entregados.stream().map(ComentarioResponse::desde).toList(), siguiente);
    }
}
