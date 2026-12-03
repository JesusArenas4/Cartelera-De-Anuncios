package com.groseritas.publicaciones_service.seguridad;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Quién hace la petición, leído del token ya validado.
 *
 * Es la única fuente válida de identidad (RQ-01): un id de autor que llegue en el cuerpo o en la
 * URL se ignora, y la propiedad de un recurso se compara contra {@link #id()}.
 */
@Component
public class UsuarioActual {

    /** El {@code sub} del token de Keycloak. */
    public String id() {
        return jwt().getSubject();
    }

    /** El token crudo, para reenviarlo a otro servicio. */
    public String token() {
        return jwt().getTokenValue();
    }

    public boolean esModerador() {
        return autenticacion().getAuthorities().stream()
                .anyMatch(permiso -> (ConversorRolesKeycloak.PREFIJO + Roles.MODERADOR)
                        .equals(permiso.getAuthority()));
    }

    private Jwt jwt() {
        if (autenticacion().getPrincipal() instanceof Jwt jwt) {
            return jwt;
        }
        throw new IllegalStateException("La petición no se autenticó con un token JWT");
    }

    private static Authentication autenticacion() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null) {
            throw new IllegalStateException("No hay un usuario autenticado en esta petición");
        }
        return autenticacion;
    }
}
