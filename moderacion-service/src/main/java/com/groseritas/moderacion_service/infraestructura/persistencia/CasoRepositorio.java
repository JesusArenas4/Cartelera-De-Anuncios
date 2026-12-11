package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import org.springframework.data.jpa.repository.Query;

public interface CasoRepositorio extends JpaRepository<CasoEntidad, Long> {

    List<CasoEntidad> findByPublicacionId(Long publicacionId);

    /** El caso abierto de una publicación, si lo hay: un reporte nuevo se suma a ese y no abre otro (HU-07). */
    Optional<CasoEntidad> findFirstByPublicacionIdAndEstadoOrderByCreadoEnAsc(Long publicacionId, EstadoCaso estado);

    /**
     * La cola (HU-15): los casos en ese estado, en el orden y la página que pida el {@code Pageable}.
     * El índice {@code ix_caso_estado_creado (estado, creado_en)} sirve a esta consulta.
     */
    Page<CasoEntidad> findByEstado(EstadoCaso estado, Pageable pagina);

    @Query("SELECT c.estado AS estado, COUNT(c) AS total FROM CasoEntidad c GROUP BY c.estado")
    List<ConteoPorEstado> contarPorEstado();

    @Query("""
            SELECT r.motivo AS motivo, COUNT(DISTINCT c.id) AS total
            FROM CasoEntidad c JOIN c.reportes r
            GROUP BY r.motivo
            ORDER BY COUNT(DISTINCT c.id) DESC, r.motivo ASC
            """)
    List<ConteoPorMotivo> contarPorMotivo();

    interface ConteoPorEstado {
        EstadoCaso getEstado();
        long getTotal();
    }

    interface ConteoPorMotivo {
        String getMotivo();
        long getTotal();
    }
}
