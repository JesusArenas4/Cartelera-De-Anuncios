package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/**
 * Registro de decisiones (RF-10). Extiende {@link Repository} y no {@code JpaRepository} a
 * propósito: solo se puede insertar y leer. No existe un método para modificar ni borrar.
 */
public interface RegistroDecisionRepositorio extends Repository<DecisionEntidad, Long> {

    DecisionEntidad save(DecisionEntidad decision);

    List<DecisionEntidad> findByCasoId(Long casoId);

    /** El registro paginado, en el orden que pida el {@code Pageable} (HU-20). */
    Page<DecisionEntidad> findAll(Pageable pagina);

    long count();
}
