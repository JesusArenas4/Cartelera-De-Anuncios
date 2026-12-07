package com.groseritas.publicaciones_service.seguridad;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cuerpo de los 401 y 403 que produce Spring Security.
 *
 * Estos rechazos ocurren en la cadena de filtros, antes de llegar al controlador, así que el
 * {@code @RestControllerAdvice} no los ve. Aquí se responde con el mismo formato ProblemDetail
 * (RFC 9457) que usa el manejador global.
 *
 * El texto es fijo a propósito (RQ-01): no dice si el recurso existe, qué rol hacía falta ni por
 * qué falló el token. El motivo real queda solo en {@link RegistroRechazos} (CACM-51).
 */
@Component
public class RespuestasSeguridad implements AuthenticationEntryPoint, AccessDeniedHandler {

    static final String DETALLE_401 = "Se requiere un token válido.";
    static final String DETALLE_403 = "No tiene permiso para realizar esta operación.";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final RegistroRechazos registro;

    public RespuestasSeguridad(RegistroRechazos registro) {
        this.registro = registro;
    }

    @Override
    public void commence(HttpServletRequest peticion, HttpServletResponse respuesta,
            AuthenticationException error) throws IOException {
        registro.registrar(peticion, HttpStatus.UNAUTHORIZED.value(), RegistroRechazos.motivoDe401(peticion));
        respuesta.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        escribir(peticion, respuesta, HttpStatus.UNAUTHORIZED, DETALLE_401);
    }

    @Override
    public void handle(HttpServletRequest peticion, HttpServletResponse respuesta,
            AccessDeniedException error) throws IOException {
        registro.registrar(peticion, HttpStatus.FORBIDDEN.value(), RegistroRechazos.Motivo.SIN_PERMISO);
        escribir(peticion, respuesta, HttpStatus.FORBIDDEN, DETALLE_403);
    }

    private static void escribir(HttpServletRequest peticion, HttpServletResponse respuesta,
            HttpStatus estado, String detalle) throws IOException {
        Map<String, Object> problema = new LinkedHashMap<>();
        problema.put("type", "about:blank");
        problema.put("title", estado.getReasonPhrase());
        problema.put("status", estado.value());
        problema.put("detail", detalle);
        problema.put("instance", peticion.getRequestURI());

        respuesta.setStatus(estado.value());
        respuesta.setCharacterEncoding("UTF-8");
        respuesta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        JSON.writeValue(respuesta.getOutputStream(), problema);
    }
}
