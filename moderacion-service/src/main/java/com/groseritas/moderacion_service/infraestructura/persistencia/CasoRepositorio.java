package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;

public interface CasoRepositorio extends JpaRepository<CasoEntidad, Long> {

    List<CasoEntidad> findByPublicacionId(Long publicacionId);

    /** El caso abierto de una publicación, si lo hay: un reporte nuevo se suma a ese y no abre otro (HU-07). */
    Optional<CasoEntidad> findFirstByPublicacionIdAndEstadoOrderByCreadoEnAsc(Long publicacionId, EstadoCaso estado);
}
