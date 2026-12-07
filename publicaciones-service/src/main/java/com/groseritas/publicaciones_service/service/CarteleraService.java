package com.groseritas.publicaciones_service.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.publicaciones_service.dominio.cartelera.Cursor;
import com.groseritas.publicaciones_service.dominio.cartelera.FiltroCartelera;
import com.groseritas.publicaciones_service.dominio.cartelera.TamanoPagina;
import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dto.PaginaResponse;
import com.groseritas.publicaciones_service.dto.PublicacionResumenResponse;
import com.groseritas.publicaciones_service.repository.CarteleraRepository;

/** La cartelera: publicaciones visibles, de la más nueva a la más vieja, por páginas (HU-04, HU-05). */
@Service
public class CarteleraService {

    private final CarteleraRepository repositorio;

    public CarteleraService(CarteleraRepository repositorio) {
        this.repositorio = repositorio;
    }

    /**
     * Los parámetros llegan crudos de la petición; cualquiera puede ser null.
     *
     * @throws com.groseritas.publicaciones_service.dominio.cartelera.CursorInvalidoException 400
     * @throws com.groseritas.publicaciones_service.dominio.cartelera.FiltroInvalidoException 400
     * @throws com.groseritas.publicaciones_service.dominio.publicacion.CategoriaInexistenteException 400
     */
    @Transactional(readOnly = true)
    public PaginaResponse<PublicacionResumenResponse> listar(String categoria, String autorId, String cursor,
            Integer tamano) {
        FiltroCartelera filtro = FiltroCartelera.de(categoria, autorId);
        Optional<Categoria> enCategoria = filtro.categoria().map(Categoria::desdeTexto);
        Optional<Cursor> desde = Optional.ofNullable(cursor).map(Cursor::decodificar);
        TamanoPagina pagina = TamanoPagina.de(tamano);

        // Se pide una de más: si llega, hay otra página y el cursor apunta a la última entregada.
        List<Publicacion> encontradas = repositorio.pagina(enCategoria, filtro.autorId(), desde, pagina.valor() + 1);
        boolean hayMas = encontradas.size() > pagina.valor();
        List<Publicacion> entregadas = hayMas ? encontradas.subList(0, pagina.valor()) : encontradas;

        String siguiente = null;
        if (hayMas) {
            Publicacion ultima = entregadas.get(entregadas.size() - 1);
            siguiente = new Cursor(ultima.getFechaCreacion(), ultima.getId()).codificar();
        }
        return new PaginaResponse<>(entregadas.stream().map(PublicacionResumenResponse::desde).toList(), siguiente);
    }
}
