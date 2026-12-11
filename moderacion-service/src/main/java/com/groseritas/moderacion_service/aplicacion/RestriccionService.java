package com.groseritas.moderacion_service.aplicacion;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.moderacion_service.dominio.restriccion.Restriccion;
import com.groseritas.moderacion_service.infraestructura.persistencia.RestriccionEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.RestriccionRepositorio;

/**
 * Crea restricciones de publicación para autores con fecha de fin futura (HU-19, RF-08).
 * Usa un {@link Clock} inyectado para validar la fecha de forma determinista en pruebas.
 */
@Service
public class RestriccionService {

    private final RestriccionRepositorio repositorio;
    private final Clock reloj;

    public RestriccionService(RestriccionRepositorio repositorio, Clock reloj) {
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    @Transactional
    public Restriccion restringir(String autorId, String motivo, Instant fechaFin) {
        Restriccion restriccion = Restriccion.crear(autorId, motivo, fechaFin, reloj.instant());
        repositorio.save(RestriccionEntidad.desde(restriccion));
        return restriccion;
    }
}