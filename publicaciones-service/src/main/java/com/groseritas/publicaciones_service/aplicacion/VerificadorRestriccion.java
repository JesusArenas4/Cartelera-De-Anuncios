package com.groseritas.publicaciones_service.aplicacion;

import org.springframework.stereotype.Service;

import com.groseritas.publicaciones_service.client.ModeracionClient;
import com.groseritas.publicaciones_service.client.RestriccionVigente;
import com.groseritas.publicaciones_service.dominio.restriccion.AutorRestringidoException;
import com.groseritas.publicaciones_service.seguridad.UsuarioActual;

/**
 * Paso previo a aceptar una publicación (RF-02, HU-06): el servicio de HU-01 lo llama antes de
 * guardar.
 *
 * El autor que se consulta es siempre el del token, nunca uno que venga en la petición.
 */
@Service
public class VerificadorRestriccion {

    private final ModeracionClient moderacion;
    private final UsuarioActual usuarioActual;

    public VerificadorRestriccion(ModeracionClient moderacion, UsuarioActual usuarioActual) {
        this.moderacion = moderacion;
        this.usuarioActual = usuarioActual;
    }

    /**
     * @throws AutorRestringidoException si tiene una restricción vigente (403)
     * @throws com.groseritas.publicaciones_service.dominio.restriccion.ModeracionNoDisponibleException
     *         si no se pudo comprobar (503)
     */
    public void exigirQuePuedaPublicar() {
        RestriccionVigente restriccion = moderacion.restriccionVigente(usuarioActual.id());
        if (restriccion.restringido()) {
            throw new AutorRestringidoException(restriccion.motivo(), restriccion.fin());
        }
    }
}
