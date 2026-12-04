package com.groseritas.publicaciones_service.dominio.publicacion;

import org.springframework.security.access.AccessDeniedException;

/**
 * Alguien intentó cambiar una publicación que no es suya (HU-02 editar, HU-03 eliminar): 403.
 *
 * Extiende {@link AccessDeniedException} y no {@code ErrorDominio} a propósito: así la atiende la
 * misma cadena de seguridad que los 403 por rol, con el mismo cuerpo genérico, y queda en el
 * registro de rechazos (CACM-51) como intento de suplantación (RQ-01). El mensaje, con o sin id,
 * solo llega al registro: la respuesta HTTP siempre es el texto fijo de RespuestasSeguridad.
 */
public class NoEsPropietarioException extends AccessDeniedException {

    public NoEsPropietarioException() {
        super("Solo el autor puede cambiar su publicación");
    }

    public NoEsPropietarioException(Long id) {
        super("Solo el autor puede cambiar la publicación " + id);
    }
}
