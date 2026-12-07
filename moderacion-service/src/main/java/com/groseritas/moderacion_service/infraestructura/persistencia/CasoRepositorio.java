package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CasoRepositorio extends JpaRepository<CasoEntidad, Long> {

    List<CasoEntidad> findByPublicacionId(Long publicacionId);
}
