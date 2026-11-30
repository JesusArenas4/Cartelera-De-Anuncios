package com.groseritas.publicaciones_service.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class UsuarioActualTest {

    private final UsuarioActual usuarioActual = new UsuarioActual();

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void elIdEsElSubDelToken() {
        autenticar("sub-123", "autor");

        assertThat(usuarioActual.id()).isEqualTo("sub-123");
        assertThat(usuarioActual.token()).isEqualTo("valor-del-token");
    }

    @Test
    void distingueAlModeradorDelAutor() {
        autenticar("m-1", "moderador");
        assertThat(usuarioActual.esModerador()).isTrue();

        autenticar("a-1", "autor");
        assertThat(usuarioActual.esModerador()).isFalse();
    }

    @Test
    void sinAutenticacionFallaEnVezDeDevolverUnIdVacio() {
        assertThatThrownBy(usuarioActual::id).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void unaAutenticacionQueNoEsJwtNoSirveComoIdentidad() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("alguien", "x"));

        assertThatThrownBy(usuarioActual::id).isInstanceOf(IllegalStateException.class);
    }

    private static void autenticar(String sub, String rol) {
        Jwt jwt = Jwt.withTokenValue("valor-del-token")
                .header("alg", "RS256")
                .subject(sub)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
    }
}
