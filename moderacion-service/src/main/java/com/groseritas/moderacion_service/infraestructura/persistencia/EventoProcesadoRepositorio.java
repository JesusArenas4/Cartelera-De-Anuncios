package com.groseritas.moderacion_service.infraestructura.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EventoProcesadoRepositorio extends JpaRepository<EventoProcesadoEntidad, String> {
}
