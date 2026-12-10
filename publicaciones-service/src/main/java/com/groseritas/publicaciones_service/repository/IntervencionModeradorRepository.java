package com.groseritas.publicaciones_service.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.groseritas.publicaciones_service.dominio.intervencion.IntervencionModerador;

public interface IntervencionModeradorRepository extends JpaRepository<IntervencionModerador, Long> {

    List<IntervencionModerador> findByPublicacionIdOrderByFechaAsc(Long publicacionId);
}
