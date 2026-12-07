package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;

public interface CasoRepositorio extends JpaRepository<CasoEntidad, Long> {

    List<CasoEntidad> findByPublicacionId(Long publicacionId);

    /** El caso abierto de una publicación, si lo hay: un reporte nuevo se suma a ese y no abre otro (HU-07). */
    Optional<CasoEntidad> findFirstByPublicacionIdAndEstadoOrderByCreadoEnAsc(Long publicacionId, EstadoCaso estado);

    /**
     * La cola (HU-15): los casos en ese estado, en el orden y la página que pida el {@code Pageable}.
     * El índice {@code ix_caso_estado_creado (estado, creado_en)} sirve a esta consulta.
     */
    Page<CasoEntidad> findByEstado(EstadoCaso estado, Pageable pagina);
}
