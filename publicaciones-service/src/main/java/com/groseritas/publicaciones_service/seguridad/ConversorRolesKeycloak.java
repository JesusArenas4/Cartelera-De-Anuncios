package com.groseritas.publicaciones_service.seguridad;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Lee los roles de realm que Keycloak pone en el claim {@code realm_access.roles} y los
 * convierte en ROLE_autor / ROLE_moderador.
 *
 * Un token sin ese claim, o con un formato inesperado, queda sin roles: el usuario está
 * autenticado pero cualquier endpoint protegido por rol le responde 403.
 */
public final class ConversorRolesKeycloak implements Converter<Jwt, Collection<GrantedAuthority>> {

    static final String PREFIJO = "ROLE_";

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        if (!(jwt.getClaim("realm_access") instanceof Map<?, ?> realmAccess)) {
            return Set.of();
        }
        if (!(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return Set.of();
        }
        return roles.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .filter(Roles.CONOCIDOS::contains)
                .map(rol -> (GrantedAuthority) new SimpleGrantedAuthority(PREFIJO + rol))
                .collect(Collectors.toUnmodifiableSet());
    }
}
