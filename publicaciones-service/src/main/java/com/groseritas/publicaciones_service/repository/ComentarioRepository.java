package com.groseritas.publicaciones_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.groseritas.publicaciones_service.dominio.comentario.Comentario;

public interface ComentarioRepository extends JpaRepository<Comentario, Long> {
}
