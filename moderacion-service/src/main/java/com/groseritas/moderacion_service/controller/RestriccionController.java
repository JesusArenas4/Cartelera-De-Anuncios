package com.groseritas.moderacion_service.controller;

import java.time.Instant;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.groseritas.moderacion_service.aplicacion.ConsultarRestriccionVigente;
import com.groseritas.moderacion_service.seguridad.UsuarioActual;

/**
 * Restricción vigente de un autor (HU-06). La consultan publicaciones-service antes de aceptar
 * una publicación (con el token del autor reenviado) y Angular para avisarle.
 *
 * Un autor solo puede consultar la suya; el moderador, la de cualquiera. Si un autor pide la de
 * otro recibe el mismo 403 que cualquier otro rechazo, sin saber si ese autor está restringido.
 */
@RestController
@RequestMapping("/api/restricciones")
public class RestriccionController {

    private final ConsultarRestriccionVigente consulta;
    private final UsuarioActual usuarioActual;

    public RestriccionController(ConsultarRestriccionVigente consulta, UsuarioActual usuarioActual) {
        this.consulta = consulta;
        this.usuarioActual = usuarioActual;
    }

    @GetMapping("/autores/{autorId}/vigente")
    public RestriccionVigenteResponse vigente(@PathVariable String autorId) {
        if (!usuarioActual.esModerador() && !autorId.equals(usuarioActual.id())) {
            throw new AccessDeniedException("Un autor solo consulta su propia restricción");
        }
        return consulta.de(autorId)
                .map(r -> new RestriccionVigenteResponse(true, r.motivo(), r.fin()))
                .orElse(RestriccionVigenteResponse.SIN_RESTRICCION);
    }

    /** Contrato que ya consume el cliente Angular: {@code fin} es un instante ISO-8601. */
    public record RestriccionVigenteResponse(boolean restringido, String motivo, Instant fin) {
        static final RestriccionVigenteResponse SIN_RESTRICCION = new RestriccionVigenteResponse(false, null, null);
    }
}
