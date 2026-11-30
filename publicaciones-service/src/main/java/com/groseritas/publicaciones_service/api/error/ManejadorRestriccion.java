package com.groseritas.publicaciones_service.api.error;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.groseritas.publicaciones_service.dominio.restriccion.AutorRestringidoException;

/**
 * El 403 de autor restringido lleva dos campos más que el resto: {@code motivo} y {@code fin}
 * (HU-06). Se atiende antes que el manejador general de {@code ErrorDominio}, que solo pone el
 * mensaje.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ManejadorRestriccion {

    @ExceptionHandler(AutorRestringidoException.class)
    ProblemDetail autorRestringido(AutorRestringidoException error) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, error.getMessage());
        problema.setProperty("motivo", error.motivo());
        problema.setProperty("fin", error.fin());
        return problema;
    }
}
