package com.groseritas.moderacion_service.infraestructura.persistencia;

import com.groseritas.moderacion_service.dominio.marcado.ReglaMarcado;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Fila de la tabla {@code regla_marcado}. El motor no la conoce: se traduce con {@link #aDominio()}. */
@Entity
@Table(name = "regla_marcado")
public class ReglaMarcadoEntidad {

    @Id
    @Column(length = 20)
    private String id;

    @Column(nullable = false, length = 100)
    private String termino;

    @Column(name = "categoria_senal", nullable = false, length = 30)
    private String categoriaSenal;

    @Column(nullable = false)
    private boolean activa;

    protected ReglaMarcadoEntidad() {
    }

    public ReglaMarcadoEntidad(String id, String termino, String categoriaSenal, boolean activa) {
        this.id = id;
        this.termino = termino;
        this.categoriaSenal = categoriaSenal;
        this.activa = activa;
    }

    public ReglaMarcado aDominio() {
        return new ReglaMarcado(id, termino, categoriaSenal, activa);
    }

    public void desactivar() {
        this.activa = false;
    }

    public String getId() {
        return id;
    }
}
