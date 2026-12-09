package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/**
 * La imagen pedida no se entrega (HU-10): la api responde 404.
 *
 * Es el mismo mensaje si la publicación no existe, si está oculta, si no tiene una imagen en esa
 * posición o si el objeto ya no está en el almacenamiento. Distinguirlos le diría a quien pregunta
 * qué publicaciones ocultó la moderación (RQ-01).
 */
public class ImagenNoEncontradaException extends ErrorDominio {

    public ImagenNoEncontradaException() {
        super(Tipo.NO_ENCONTRADO, "La imagen no existe");
    }
}
