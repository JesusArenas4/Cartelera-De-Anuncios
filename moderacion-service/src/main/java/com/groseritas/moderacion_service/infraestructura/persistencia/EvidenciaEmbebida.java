package com.groseritas.moderacion_service.infraestructura.persistencia;

import com.groseritas.moderacion_service.dominio.caso.Evidencia;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Fila de {@code caso_evidencia}. Todas las columnas son de solo inserción: la evidencia no se edita. */
@Embeddable
public class EvidenciaEmbebida {

    @Column(name = "regla_id", nullable = false, updatable = false, length = 20)
    private String reglaId;

    @Column(nullable = false, updatable = false, length = 100)
    private String termino;

    @Column(name = "categoria_senal", updatable = false, length = 30)
    private String categoriaSenal;

    @Column(nullable = false, updatable = false)
    private int inicio;

    @Column(nullable = false, updatable = false)
    private int fin;

    protected EvidenciaEmbebida() {
    }

    static EvidenciaEmbebida desde(Evidencia evidencia) {
        EvidenciaEmbebida fila = new EvidenciaEmbebida();
        fila.reglaId = evidencia.reglaId();
        fila.termino = evidencia.termino();
        fila.categoriaSenal = evidencia.categoriaSenal();
        fila.inicio = evidencia.inicio();
        fila.fin = evidencia.fin();
        return fila;
    }

    Evidencia aDominio() {
        return new Evidencia(reglaId, termino, categoriaSenal, inicio, fin);
    }
}
