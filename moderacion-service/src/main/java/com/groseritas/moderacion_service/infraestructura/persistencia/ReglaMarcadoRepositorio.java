package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReglaMarcadoRepositorio extends JpaRepository<ReglaMarcadoEntidad, String> {

    List<ReglaMarcadoEntidad> findByActivaTrue();

    /** Todas, activas e inactivas, para la pantalla de reglas del moderador (HU-23). */
    List<ReglaMarcadoEntidad> findAllByOrderByIdAsc();
}
