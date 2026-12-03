package com.groseritas.publicaciones_service.seguridad;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import tools.jackson.databind.json.JsonMapper;

/**
 * Deja constancia de cada petición rechazada con 401 o 403 (RQ-01, detección).
 *
 * Una línea JSON por rechazo en el logger {@value #LOGGER}: fuera del perfil de pruebas,
 * {@code logback-spring.xml} la copia también a {@code logs/intentos-rechazados.jsonl}, que es el
 * extracto que pide la entrega.
 *
 * Qué registra: hora, servicio, estado, motivo, quién (el {@code sub} del token, o "anonimo" si no
 * hay token válido), sus roles, método, ruta e IP. Qué no registra: el token, la cabecera
 * Authorization, el cuerpo ni la query string, que pueden traer datos personales.
 */
@Component
public class RegistroRechazos {

    public static final String LOGGER = "seguridad.rechazos";
    static final String ANONIMO = "anonimo";

    private static final Logger log = LoggerFactory.getLogger(LOGGER);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** Por qué se rechazó. Solo va al registro: la respuesta HTTP nunca lo dice. */
    public enum Motivo {
        /** No llegó cabecera {@code Authorization: Bearer}. */
        SIN_TOKEN,
        /** Llegó un token, pero la firma, el emisor o el vencimiento no son válidos. */
        TOKEN_INVALIDO,
        /** Token válido, pero el rol o la propiedad del recurso no alcanzan. */
        SIN_PERMISO
    }

    private final String servicio;

    public RegistroRechazos(@Value("${spring.application.name}") String servicio) {
        this.servicio = servicio;
    }

    public void registrar(HttpServletRequest peticion, int estado, Motivo motivo) {
        Map<String, Object> rechazo = new LinkedHashMap<>();
        rechazo.put("fecha", Instant.now().toString());
        rechazo.put("servicio", servicio);
        rechazo.put("estado", estado);
        rechazo.put("motivo", motivo.name());
        rechazo.put("usuario", usuario());
        rechazo.put("roles", roles());
        rechazo.put("metodo", peticion.getMethod());
        rechazo.put("endpoint", peticion.getRequestURI());
        rechazo.put("ip", peticion.getRemoteAddr());
        log.warn(JSON.writeValueAsString(rechazo));
    }

    /** Sin cabecera Bearer es SIN_TOKEN; con cabecera, si llegó hasta aquí, el token no sirvió. */
    static Motivo motivoDe401(HttpServletRequest peticion) {
        String cabecera = peticion.getHeader(HttpHeaders.AUTHORIZATION);
        return cabecera != null && cabecera.regionMatches(true, 0, "Bearer ", 0, 7)
                ? Motivo.TOKEN_INVALIDO
                : Motivo.SIN_TOKEN;
    }

    private static String usuario() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion != null && autenticacion.getPrincipal() instanceof Jwt jwt && jwt.getSubject() != null) {
            return jwt.getSubject();
        }
        return ANONIMO;
    }

    private static List<String> roles() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !(autenticacion.getPrincipal() instanceof Jwt)) {
            return List.of();
        }
        return autenticacion.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(permiso -> permiso.startsWith(ConversorRolesKeycloak.PREFIJO))
                .map(permiso -> permiso.substring(ConversorRolesKeycloak.PREFIJO.length()))
                .sorted()
                .toList();
    }
}
