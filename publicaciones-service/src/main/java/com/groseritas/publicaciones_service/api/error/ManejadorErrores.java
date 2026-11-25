package com.groseritas.publicaciones_service.api.error;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/**
 * Formato único de error: ProblemDetail (RFC 9457).
 *
 * No hay un manejador genérico de Exception a propósito: atraparía las excepciones de
 * autorización de Spring Security y convertiría un 403 en 500.
 */
@RestControllerAdvice
public class ManejadorErrores extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ErrorDominio.class)
    ProblemDetail errorDominio(ErrorDominio error) {
        return ProblemDetail.forStatusAndDetail(estadoDe(error.tipo()), error.getMessage());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, "La solicitud tiene campos inválidos");
        List<CampoInvalido> campos = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new CampoInvalido(e.getField(), e.getDefaultMessage()))
                .toList();
        problema.setProperty("campos", campos);
        return handleExceptionInternal(ex, problema, headers, status, request);
    }

    static HttpStatus estadoDe(ErrorDominio.Tipo tipo) {
        return switch (tipo) {
            case DATO_INVALIDO -> HttpStatus.BAD_REQUEST;
            case PROHIBIDO -> HttpStatus.FORBIDDEN;
            case NO_ENCONTRADO -> HttpStatus.NOT_FOUND;
            case CONFLICTO -> HttpStatus.CONFLICT;
            case NO_DISPONIBLE -> HttpStatus.SERVICE_UNAVAILABLE;
        };
    }

    public record CampoInvalido(String campo, String mensaje) {
    }
}
