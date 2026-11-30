package com.groseritas.moderacion_service.seguridad;

import static com.groseritas.moderacion_service.seguridad.Roles.AUTOR;
import static com.groseritas.moderacion_service.seguridad.Roles.MODERADOR;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * moderacion-service como resource server: cada petición trae un JWT de Keycloak y la
 * autorización se decide aquí, no en Angular (RQ-01).
 *
 * Todo el servicio es del moderador (cola, casos, decisiones, reglas, resumen), salvo la consulta
 * de restricción vigente, que también usa el autor: la pide publicaciones-service antes de aceptar
 * una publicación (HU-06) y Angular para avisarle. Que un autor solo consulte la suya se comprueba
 * en el controlador con {@link UsuarioActual}.
 *
 * El resto queda en moderador por defecto: un endpoint nuevo nace cerrado para el autor.
 * Cada fila tiene su prueba en MatrizAutorizacionTest.
 */
@Configuration
public class ConfiguracionSeguridad {

    @Bean
    SecurityFilterChain cadenaSeguridad(HttpSecurity http, RespuestasSeguridad respuestas) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(peticiones -> peticiones
                        .requestMatchers(HttpMethod.GET, "/api/restricciones/autores/*/vigente")
                                .hasAnyRole(AUTOR, MODERADOR)
                        .anyRequest().hasRole(MODERADOR))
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
