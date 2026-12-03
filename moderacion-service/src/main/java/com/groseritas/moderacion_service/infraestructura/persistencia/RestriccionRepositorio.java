package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RestriccionRepositorio extends JpaRepository<RestriccionEntidad, Long> {

    /** Restricciones del autor que todavía no terminan en {@code ahora}. */
    List<RestriccionEntidad> findByAutorIdAndFinAfter(String autorId, Instant ahora);
}
