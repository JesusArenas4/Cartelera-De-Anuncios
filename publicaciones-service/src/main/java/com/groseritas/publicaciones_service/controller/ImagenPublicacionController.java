package com.groseritas.publicaciones_service.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.publicaciones_service.service.AccesoImagenService;
import com.groseritas.publicaciones_service.service.AlmacenImagenesService.ImagenAlmacenada;

/**
 * GET /api/publicaciones/{id}/imagenes/{indice}: los bytes de una imagen de una publicación
 * visible (HU-10). Lo pueden pedir el autor y el moderador, igual que el detalle.
 *
 * {@code no-store}: si la publicación se oculta, el navegador no debe seguir mostrando una copia
 * guardada (RQ-01).
 */
@RestController
@RequestMapping("/api/publicaciones")
public class ImagenPublicacionController {

    private final AccesoImagenService acceso;

    public ImagenPublicacionController(AccesoImagenService acceso) {
        this.acceso = acceso;
    }

    @GetMapping("/{id}/imagenes/{indice}")
    public ResponseEntity<byte[]> imagen(@PathVariable long id, @PathVariable int indice) {
        ImagenAlmacenada imagen = acceso.imagen(id, indice);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(imagen.tipoContenido()))
                .contentLength(imagen.contenido().length)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().build().toString())
                .body(imagen.contenido());
    }
}
