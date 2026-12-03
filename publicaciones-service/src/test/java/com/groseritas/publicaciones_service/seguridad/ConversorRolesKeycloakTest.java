package com.groseritas.publicaciones_service.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class ConversorRolesKeycloakTest {

    private final ConversorRolesKeycloak conversor = new ConversorRolesKeycloak();

    @Test
    void convierteLosRolesDeRealmEnPermisosConPrefijo() {
        Jwt jwt = token(Map.of("realm_access", Map.of("roles", List.of("autor", "moderador"))));

        assertThat(permisos(jwt)).containsExactlyInAnyOrder("ROLE_autor", "ROLE_moderador");
    }

    @Test
    void ignoraLosRolesQueNoSonDeLaAplicacion() {
        Jwt jwt = token(Map.of("realm_access",
                Map.of("roles", List.of("offline_access", "uma_authorization", "autor", "admin"))));

        assertThat(permisos(jwt)).containsExactly("ROLE_autor");
    }

    @Test
    void sinClaimRealmAccessQuedaSinRoles() {
        assertThat(permisos(token(Map.of("otro", "valor")))).isEmpty();
    }

    @Test
    void conRealmAccessMalFormadoQuedaSinRoles() {
        assertThat(permisos(token(Map.of("realm_access", "autor")))).isEmpty();
        assertThat(permisos(token(Map.of("realm_access", Map.of("roles", "moderador"))))).isEmpty();
        assertThat(permisos(token(Map.of("realm_access", Map.of("roles", List.of(1, true)))))).isEmpty();
    }

    @Test
    void noAceptaRolesEscritosConOtraMayuscula() {
        Jwt jwt = token(Map.of("realm_access", Map.of("roles", List.of("Moderador", "MODERADOR"))));

        assertThat(permisos(jwt)).isEmpty();
    }

    private List<String> permisos(Jwt jwt) {
        return conversor.convert(jwt).stream().map(GrantedAuthority::getAuthority).toList();
    }

    private static Jwt token(Map<String, Object> claims) {
        Jwt.Builder builder = Jwt.withTokenValue("t")
                .header("alg", "RS256")
                .subject("u-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60));
        claims.forEach(builder::claim);
        return builder.build();
    }
}
