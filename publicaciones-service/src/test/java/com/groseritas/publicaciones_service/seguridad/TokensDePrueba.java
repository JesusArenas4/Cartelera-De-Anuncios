package com.groseritas.publicaciones_service.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/**
 * Tokens firmados de verdad, como los de Keycloak, para probar la seguridad sin levantarlo.
 *
 * Las pruebas importan {@link Decodificador}, que reemplaza al decodificador real por uno que
 * confía en la clave de prueba y exige el mismo emisor. Así se ejercita la validación completa
 * (firma, vencimiento, emisor y roles), no un usuario simulado.
 */
public final class TokensDePrueba {

    public static final String EMISOR = "http://keycloak-de-prueba/realms/cartelera";

    private static final RSAKey CLAVE = generarClave();

    private TokensDePrueba() {
    }

    /** Token válido por cinco minutos para {@code sub} con esos roles de realm. */
    public static String de(String sub, String... roles) {
        return firmar(sub, EMISOR, Instant.now().plus(Duration.ofMinutes(5)), roles);
    }

    /** Venció hace diez minutos (más que la tolerancia de reloj de 60 s). */
    public static String vencido(String sub, String... roles) {
        return firmar(sub, EMISOR, Instant.now().minus(Duration.ofMinutes(10)), roles);
    }

    /** Firmado con la clave correcta, pero emitido por otro realm. */
    public static String deOtroEmisor(String sub, String... roles) {
        return firmar(sub, "http://otro/realms/ajeno", Instant.now().plus(Duration.ofMinutes(5)), roles);
    }

    /**
     * Un token de autor al que se le cambió el contenido para darse el rol de moderador,
     * conservando la firma original: la firma ya no corresponde al contenido.
     */
    public static String autorQueSeDaRolModerador(String sub) {
        String[] partes = de(sub, Roles.AUTOR).split("\\.");
        String contenidoAlterado = """
                {"sub":"%s","iss":"%s","exp":%d,"realm_access":{"roles":["autor","moderador"]}}"""
                .formatted(sub, EMISOR, Instant.now().plus(Duration.ofMinutes(5)).getEpochSecond());
        String codificado = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(contenidoAlterado.getBytes(StandardCharsets.UTF_8));
        return partes[0] + "." + codificado + "." + partes[2];
    }

    static RSAPublicKey clavePublica() {
        try {
            return CLAVE.toRSAPublicKey();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String firmar(String sub, String emisor, Instant vence, String... roles) {
        JWTClaimsSet contenido = new JWTClaimsSet.Builder()
                .subject(sub)
                .issuer(emisor)
                .issueTime(Date.from(vence.minus(Duration.ofMinutes(5))))
                .expirationTime(Date.from(vence))
                .claim("realm_access", Map.of("roles", List.of(roles)))
                .build();
        try {
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(CLAVE.getKeyID()).build(), contenido);
            jwt.sign(new RSASSASigner(CLAVE));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static RSAKey generarClave() {
        try {
            return new RSAKeyGenerator(2048).keyID("clave-de-prueba").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Decodificador que confía en la clave de prueba y valida firma, vencimiento y emisor. */
    @TestConfiguration(proxyBeanMethods = false)
    public static class Decodificador {

        @Bean
        JwtDecoder jwtDecoder() {
            NimbusJwtDecoder decodificador = NimbusJwtDecoder.withPublicKey(clavePublica()).build();
            decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer(EMISOR));
            return decodificador;
        }
    }
}
