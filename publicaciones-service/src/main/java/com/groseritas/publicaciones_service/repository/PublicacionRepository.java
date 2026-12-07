package com.groseritas.publicaciones_service.repository;

import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PublicacionRepository extends JpaRepository<Publicacion, Long> {

    Optional<Publicacion> findByIdAndEstado(Long id, EstadoPublicacion estado);

    boolean existsByIdAndEstado(Long id, EstadoPublicacion estado);
}
