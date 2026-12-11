package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.time.Instant;

import com.groseritas.moderacion_service.dominio.restriccion.Restriccion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/** Fila de la tabla {@code restriccion}. El dominio no la conoce: se traduce con {@link #aDominio()}. */
@Entity
@Table(name = "restriccion", indexes = @Index(name = "ix_restriccion_autor_fin", columnList = "autor_id, fin"))
public class RestriccionEntidad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "autor_id", nullable = false, length = 64)
    private String autorId;

    @Column(nullable = false, length = 500)
    private String motivo;

    @Column(nullable = false)
    private Instant fin;

    protected RestriccionEntidad() {
    }

    public static RestriccionEntidad desde(Restriccion restriccion) {
        RestriccionEntidad entidad = new RestriccionEntidad();
        entidad.autorId = restriccion.autorId();
        String motivoRecortado = restriccion.motivo().length() > 500
                ? restriccion.motivo().substring(0, 500)
                : restriccion.motivo();
        entidad.motivo = motivoRecortado;
        entidad.fin = restriccion.fin();
        return entidad;
    }

    public Restriccion aDominio() {
        return new Restriccion(autorId, motivo, fin);
    }
}
