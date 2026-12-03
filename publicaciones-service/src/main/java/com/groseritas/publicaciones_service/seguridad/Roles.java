package com.groseritas.publicaciones_service.seguridad;

import java.util.Set;

/** Roles de realm que emite Keycloak. Spring Security los ve como ROLE_autor y ROLE_moderador. */
public final class Roles {

    public static final String AUTOR = "autor";
    public static final String MODERADOR = "moderador";

    /** Solo estos roles se convierten en permisos; los demás del token (offline_access, ...) se ignoran. */
    static final Set<String> CONOCIDOS = Set.of(AUTOR, MODERADOR);

    private Roles() {
    }
}
