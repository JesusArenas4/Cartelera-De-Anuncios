package com.groseritas.publicaciones_service.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.ImagenNoEncontradaException;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;
import com.groseritas.publicaciones_service.service.AlmacenImagenesService.ImagenAlmacenada;

/**
 * Entrega las imágenes de una publicación (HU-10) haciendo de proxy frente al bucket privado.
 *
 * Cada petición vuelve a comprobar que la publicación siga visible: en cuanto la moderación la
 * oculta, sus imágenes dejan de servirse, sin esperar a que venza ningún enlace (RQ-01). El
 * cliente nunca recibe la clave del objeto ni una URL del almacenamiento.
 */
@Service
public class AccesoImagenService {

    private final PublicacionRepository publicaciones;
    private final AlmacenImagenesService almacen;

    public AccesoImagenService(PublicacionRepository publicaciones, AlmacenImagenesService almacen) {
        this.publicaciones = publicaciones;
        this.almacen = almacen;
    }

    /**
     * La imagen en la posición {@code indice} (desde 0, en el orden en que se adjuntaron).
     *
     * @throws ImagenNoEncontradaException si la publicación no existe, está oculta, no tiene una
     *         imagen en esa posición o el objeto no está en el almacenamiento (404 en todos los casos)
     */
    @Transactional(readOnly = true)
    public ImagenAlmacenada imagen(long publicacionId, int indice) {
        List<String> claves = publicaciones.findByIdAndEstado(publicacionId, EstadoPublicacion.VISIBLE)
                .orElseThrow(ImagenNoEncontradaException::new)
                .getClavesImagenes();
        if (indice < 0 || indice >= claves.size()) {
            throw new ImagenNoEncontradaException();
        }
        return almacen.leer(claves.get(indice)).orElseThrow(ImagenNoEncontradaException::new);
    }
}
