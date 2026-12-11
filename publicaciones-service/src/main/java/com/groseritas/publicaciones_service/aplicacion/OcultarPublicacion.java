package com.groseritas.publicaciones_service.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.PublicacionNoEncontradaException;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;

/**
 * Oculta una publicación cuando el moderador lo decide al resolver un caso (HU-18, RF-09).
 *
 * Es un borrado lógico: la fila, sus comentarios y sus imágenes se conservan como evidencia, pero
 * la cartelera y el detalle responden como si no existiera.
 *
 * Es idempotente sin llevar registro de eventos: ocultar una publicación oculta la deja igual.
 */
@Service
public class OcultarPublicacion {

    private final PublicacionRepository publicaciones;

    public OcultarPublicacion(PublicacionRepository publicaciones) {
        this.publicaciones = publicaciones;
    }

    /** @throws PublicacionNoEncontradaException si no existe (por ejemplo, su autor ya la eliminó) */
    @Transactional
    public Resultado ocultar(Long publicacionId) {
        Publicacion publicacion = publicaciones.findById(publicacionId)
                .orElseThrow(() -> new PublicacionNoEncontradaException(publicacionId));
        return publicacion.ocultar() ? Resultado.OCULTADA : Resultado.YA_ESTABA_OCULTA;
    }

    public enum Resultado {
        OCULTADA,
        /** El mismo evento llegó otra vez, u otro caso ya la había ocultado. */
        YA_ESTABA_OCULTA
    }
}
