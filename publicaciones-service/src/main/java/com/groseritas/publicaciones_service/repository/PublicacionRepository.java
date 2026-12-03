package com.groseritas.publicaciones_service.repository;

import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PublicacionRepository extends JpaRepository<Publicacion, Long> {
}