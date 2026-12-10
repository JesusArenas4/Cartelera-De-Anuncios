package com.groseritas.publicaciones_service.seguridad;

import static com.groseritas.publicaciones_service.seguridad.Roles.AUTOR;
import static com.groseritas.publicaciones_service.seguridad.Roles.MODERADOR;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * publicaciones-service como resource server: cada petición trae un JWT de Keycloak y la
 * autorización se decide aquí, no en Angular (RQ-01).
 *
 * La matriz de abajo es por rol. La propiedad del recurso (solo el dueño edita o borra lo suyo)
 * y la justificación del moderador (HU-22) se comprueban en el servicio con {@link UsuarioActual},
 * porque dependen de datos que la cadena de filtros no conoce.
 *
 * Cada fila tiene su prueba en MatrizAutorizacionTest.
 */
@Configuration
public class ConfiguracionSeguridad {

    private static final String PUBLICACIONES = "/api/publicaciones";
    private static final String UNA_PUBLICACION = "/api/publicaciones/*";

    @Bean
    SecurityFilterChain cadenaSeguridad(HttpSecurity http, RespuestasSeguridad respuestas) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(peticiones -> peticiones
                        // Ver lo que se ocultó: solo moderador (HU-21). Va antes de la regla de leer,
                        // que la incluiría.
                        .requestMatchers(HttpMethod.GET, PUBLICACIONES + "/ocultas/**").hasRole(MODERADOR)
                        // Leer: cartelera, detalle y comentarios (HU-04, HU-05, HU-11, HU-13)
                        .requestMatchers(HttpMethod.GET, PUBLICACIONES, PUBLICACIONES + "/**")
                                .hasAnyRole(AUTOR, MODERADOR)
                        // Crear, comentar y reportar: solo autor (HU-01, HU-12, HU-07)
                        .requestMatchers(HttpMethod.POST, PUBLICACIONES).hasRole(AUTOR)
                        .requestMatchers(HttpMethod.POST, UNA_PUBLICACION + "/comentarios").hasRole(AUTOR)
                        .requestMatchers(HttpMethod.POST, UNA_PUBLICACION + "/reportes").hasRole(AUTOR)
                        // Editar y borrar: el dueño, o el moderador con justificación (HU-02, HU-03, HU-22)
                        .requestMatchers(HttpMethod.PUT, UNA_PUBLICACION).hasAnyRole(AUTOR, MODERADOR)
                        .requestMatchers(HttpMethod.DELETE, UNA_PUBLICACION).hasAnyRole(AUTOR, MODERADOR)
                        // Endpoints de prueba de CACM-1: publican reportes con cualquier reportanteId
                        .requestMatchers("/api/test-comunicacion/**").hasRole(MODERADOR)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(servidor -> servidor
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(conversorAutenticacion()))
                        .authenticationEntryPoint(respuestas)
                        .accessDeniedHandler(respuestas))
                .exceptionHandling(errores -> errores
                        .authenticationEntryPoint(respuestas)
                        .accessDeniedHandler(respuestas));
        return http.build();
    }

    static JwtAuthenticationConverter conversorAutenticacion() {
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(new ConversorRolesKeycloak());
        return conversor;
    }
}
