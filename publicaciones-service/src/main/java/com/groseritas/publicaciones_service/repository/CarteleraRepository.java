package com.groseritas.publicaciones_service.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Repository;

import com.groseritas.publicaciones_service.dominio.cartelera.Cursor;
import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

/**
 * Consulta paginada de la cartelera por cursor (HU-04), con los filtros de HU-05.
 *
 * La consulta se arma solo con las condiciones que llegan, en vez de un único JPQL con
 * {@code (:x is null or ...)}: así PostgreSQL ve una consulta simple y usa el índice
 * idx_publicaciones_cartelera (fecha_creacion desc, id desc) de V2. Los valores siempre
 * van como parámetros, nunca concatenados.
 *
 * Solo entrega publicaciones VISIBLE: una oculta nunca aparece en la cartelera.
 */
@Repository
public class CarteleraRepository {

    private final EntityManager em;

    public CarteleraRepository(EntityManager em) {
        this.em = em;
    }

    /**
     * Hasta {@code limite} publicaciones visibles, de la más nueva a la más vieja, que sean
     * estrictamente anteriores al cursor (si lo hay).
     */
    public List<Publicacion> pagina(Optional<Categoria> categoria, Optional<UUID> autorId,
            Optional<Cursor> cursor, int limite) {
        StringBuilder jpql = new StringBuilder("select p from Publicacion p where p.estado = :visible");
        categoria.ifPresent(c -> jpql.append(" and p.categoria = :categoria"));
        autorId.ifPresent(a -> jpql.append(" and p.autorId = :autorId"));
        cursor.ifPresent(c -> jpql.append(" and (p.fechaCreacion, p.id) < (:fecha, :id)"));
        jpql.append(" order by p.fechaCreacion desc, p.id desc");

        TypedQuery<Publicacion> consulta = em.createQuery(jpql.toString(), Publicacion.class)
                .setParameter("visible", EstadoPublicacion.VISIBLE)
                .setMaxResults(limite);
        categoria.ifPresent(c -> consulta.setParameter("categoria", c));
        autorId.ifPresent(a -> consulta.setParameter("autorId", a));
        cursor.ifPresent(c -> {
            consulta.setParameter("fecha", c.fecha());
            consulta.setParameter("id", c.id());
        });
        return consulta.getResultList();
    }
}
