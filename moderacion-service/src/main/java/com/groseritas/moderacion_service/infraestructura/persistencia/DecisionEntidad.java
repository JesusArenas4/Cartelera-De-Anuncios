package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.time.Instant;

import org.hibernate.annotations.Immutable;

import com.groseritas.moderacion_service.dominio.resolucion.Decision;
import com.groseritas.moderacion_service.dominio.resolucion.Resolucion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * Fila del registro de decisiones (RF-10): qué se decidió, quién, por qué, cuándo y sobre qué caso.
 *
 * Es de solo inserción en tres capas:
 * <ul>
 *   <li>{@code @Immutable} y columnas {@code updatable = false}: Hibernate nunca emite un UPDATE.</li>
 *   <li>{@link RegistroDecisionRepositorio} no ofrece métodos para modificar ni borrar.</li>
 *   <li>En PostgreSQL, un trigger rechaza UPDATE, DELETE y TRUNCATE aunque alguien escriba SQL a
 *       mano ({@link ProteccionRegistroDecisiones}).</li>
 * </ul>
 */
@Entity
@Immutable
@Table(name = "registro_decision", indexes = {
        @Index(name = "ix_registro_decision_fecha", columnList = "fecha"),
        @Index(name = "ix_registro_decision_caso", columnList = "caso_id") })
public class DecisionEntidad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "caso_id", nullable = false, updatable = false)
    private Long casoId;

    @Column(name = "publicacion_id", nullable = false, updatable = false)
    private Long publicacionId;

    @Column(name = "autor_id", nullable = false, updatable = false, length = 64)
    private String autorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    private Decision decision;

    @Column(name = "moderador_id", nullable = false, updatable = false, length = 64)
    private String moderadorId;

    @Column(nullable = false, updatable = false, columnDefinition = "TEXT")
    private String justificacion;

    @Column(nullable = false, updatable = false)
    private Instant fecha;

    protected DecisionEntidad() {
    }

    public static DecisionEntidad de(Resolucion resolucion, CasoEntidad caso) {
        DecisionEntidad fila = new DecisionEntidad();
        fila.casoId = resolucion.casoId();
        fila.publicacionId = caso.getPublicacionId();
        fila.autorId = caso.getAutorId();
        fila.decision = resolucion.decision();
        fila.moderadorId = resolucion.moderadorId();
        fila.justificacion = resolucion.justificacion();
        fila.fecha = resolucion.fecha();
        return fila;
    }

    public Resolucion aDominio() {
        return new Resolucion(casoId, decision, moderadorId, justificacion, fecha);
    }

    public Long getId() {
        return id;
    }

    public Long getPublicacionId() {
        return publicacionId;
    }

    public String getAutorId() {
        return autorId;
    }
}
