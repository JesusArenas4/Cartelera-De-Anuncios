package com.groseritas.moderacion_service.dominio.resolucion;

import java.time.Instant;
import java.util.Objects;

import com.groseritas.moderacion_service.dominio.caso.CasoYaResueltoException;
import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;

/**
 * Decisión de un moderador sobre un caso (RF-08), tal como queda en el registro (RF-10):
 * caso, decisión, quién, por qué y cuándo.
 *
 * Java puro, sin Spring ni JPA (RQ-02): las reglas (justificación obligatoria, solo se resuelve un
 * caso pendiente) se prueban con JUnit y nada más.
 *
 * @param casoId        caso resuelto
 * @param decision      qué se decidió
 * @param moderadorId   {@code sub} del token del moderador; nunca un dato que mande el cliente
 * @param justificacion por qué, sin espacios sobrantes
 * @param fecha         instante de la decisión
 */
public record Resolucion(long casoId, Decision decision, String moderadorId, String justificacion, Instant fecha) {

    public static final int LONGITUD_MAXIMA_JUSTIFICACION = 1000;

    public Resolucion {
        Objects.requireNonNull(decision, "La resolución necesita una decisión");
        Objects.requireNonNull(fecha, "La resolución necesita la fecha");
        if (moderadorId == null || moderadorId.isBlank()) {
            throw new IllegalArgumentException("La resolución necesita el moderador");
        }
        if (justificacion == null || justificacion.isBlank()) {
            throw new JustificacionVaciaException();
        }
        justificacion = justificacion.strip();
        if (justificacion.length() > LONGITUD_MAXIMA_JUSTIFICACION) {
            throw new IllegalArgumentException("La justificación supera " + LONGITUD_MAXIMA_JUSTIFICACION
                    + " caracteres");
        }
    }

    /**
     * Resuelve un caso en el estado en que está: solo un caso pendiente admite una decisión.
     *
     * @throws CasoYaResueltoException      si el caso ya tiene una decisión
     * @throws JustificacionVaciaException si no se explica por qué
     */
    public static Resolucion sobre(long casoId, EstadoCaso estadoActual, Decision decision, String moderadorId,
            String justificacion, Instant fecha) {
        if (estadoActual != EstadoCaso.PENDIENTE) {
            throw new CasoYaResueltoException(casoId);
        }
        return new Resolucion(casoId, decision, moderadorId, justificacion, fecha);
    }
}
