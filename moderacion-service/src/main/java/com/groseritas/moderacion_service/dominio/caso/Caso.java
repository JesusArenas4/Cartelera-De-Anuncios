package com.groseritas.moderacion_service.dominio.caso;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Caso de moderación con sus reportes y evidencias agregados (HU-15).
 *
 * Es lo que lee la cola: una publicación por revisar con la copia del texto que llegó en el evento
 * (snapshot), así la cola no llama a publicaciones-service en cada lectura (RF-07). Un caso existe
 * porque lo señaló una regla (evidencias), porque lo reportaron autores (reportes) o por ambas.
 *
 * Java puro, sin Spring ni JPA (RQ-02).
 */
public record Caso(
        Long id,
        Long publicacionId,
        String autorId,
        String texto,
        EstadoCaso estado,
        Instant creadoEn,
        List<Evidencia> evidencias,
        List<Reporte> reportes) {

    public Caso {
        Objects.requireNonNull(id, "El caso necesita su id");
        Objects.requireNonNull(publicacionId, "El caso necesita la publicación");
        if (autorId == null || autorId.isBlank()) {
            throw new IllegalArgumentException("El caso necesita al autor de la publicación");
        }
        Objects.requireNonNull(texto, "El caso necesita la copia del texto");
        Objects.requireNonNull(estado, "El caso necesita su estado");
        Objects.requireNonNull(creadoEn, "El caso necesita el instante en que se abrió");
        evidencias = evidencias == null ? List.of() : List.copyOf(evidencias);
        reportes = reportes == null ? List.of() : List.copyOf(reportes);
        if (evidencias.isEmpty() && reportes.isEmpty()) {
            throw new IllegalArgumentException("Un caso existe porque lo señaló una regla o lo reportó un autor");
        }
    }

    /** ¿Sigue en la cola? Sale cuando un moderador lo resuelve (HU-17). */
    public boolean estaPendiente() {
        return estado == EstadoCaso.PENDIENTE;
    }

    public boolean senaladoPorRegla() {
        return !evidencias.isEmpty();
    }

    public boolean reportadoPorAutores() {
        return !reportes.isEmpty();
    }

    /** Cuántos autores distintos lo reportaron: un mismo autor cuenta una sola vez por caso (HU-07). */
    public int cantidadReportes() {
        return reportes.size();
    }

    /** ¿Lleva más tiempo esperando que el otro? Desempata por id, que crece con cada caso nuevo. */
    public boolean esMasAntiguoQue(Caso otro) {
        int comparacion = creadoEn.compareTo(otro.creadoEn);
        return comparacion < 0 || (comparacion == 0 && id < otro.id);
    }
}
