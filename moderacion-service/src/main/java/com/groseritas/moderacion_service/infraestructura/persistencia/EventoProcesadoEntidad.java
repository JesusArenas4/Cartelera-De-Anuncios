package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.time.Instant;

import org.springframework.data.domain.Persistable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Evento ya procesado. RabbitMQ entrega "al menos una vez": si el mismo evento llega dos veces,
 * la clave primaria impide procesarlo de nuevo y el consumidor queda idempotente.
 *
 * Siempre es nueva ({@link #isNew()}): así {@code save} hace un INSERT y una clave repetida
 * falla, en lugar de un {@code merge} que la sobrescribiría en silencio.
 */
@Entity
@Table(name = "evento_procesado")
public class EventoProcesadoEntidad implements Persistable<String> {

    @Id
    @Column(length = 100)
    private String clave;

    @Column(name = "procesado_en", nullable = false)
    private Instant procesadoEn;

    protected EventoProcesadoEntidad() {
    }

    public EventoProcesadoEntidad(String clave, Instant procesadoEn) {
        this.clave = clave;
        this.procesadoEn = procesadoEn;
    }

    @Override
    public String getId() {
        return clave;
    }

    @Override
    public boolean isNew() {
        return true;
    }
}
