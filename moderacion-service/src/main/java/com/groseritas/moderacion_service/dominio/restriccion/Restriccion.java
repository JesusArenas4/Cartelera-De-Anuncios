package com.groseritas.moderacion_service.dominio.restriccion;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

/**
 * Prohibición de publicar que un moderador le pone a un autor hasta una fecha (RF-02, RF-08).
 *
 * El vencimiento no lo ejecuta ninguna tarea programada: una restricción simplemente deja de
 * estar vigente cuando pasa su fin (RF-12). Por eso la consulta recibe el instante "ahora" y la
 * clase se prueba sin reloj del sistema.
 *
 * Java puro, sin Spring (RQ-02). La crea HU-19 al resolver un caso; aquí solo se consulta.
 */
public record Restriccion(String autorId, String motivo, Instant fin) {

    private static final Comparator<Restriccion> POR_FIN = Comparator.comparing(Restriccion::fin);

    public Restriccion {
        if (autorId == null || autorId.isBlank()) {
            throw new IllegalArgumentException("La restricción necesita el autor");
        }
        if (motivo == null || motivo.isBlank()) {
            throw new IllegalArgumentException("La restricción necesita un motivo");
        }
        Objects.requireNonNull(fin, "La restricción necesita una fecha de fin");
    }

    /** Vigente hasta el instante de fin, sin incluirlo: en {@code fin} el autor ya puede publicar. */
    public boolean vigenteEn(Instant ahora) {
        return ahora.isBefore(fin);
    }

    /**
     * De las restricciones de un autor, la vigente que termina más tarde: es la que de verdad le
     * impide publicar y la fecha que tiene que ver.
     */
    public static Optional<Restriccion> vigenteQueTerminaMasTarde(Collection<Restriccion> restricciones,
            Instant ahora) {
        return restricciones.stream()
                .filter(restriccion -> restriccion.vigenteEn(ahora))
                .max(POR_FIN);
    }

    /**
     * Crea una nueva restricción verificando que la fecha de fin sea estrictamente futura
     * respecto a {@code ahora} (HU-19).
     *
     * @throws FechaFinInvalidaException si {@code fin} es nula o no es posterior a {@code ahora}
     */
    public static Restriccion crear(String autorId, String motivo, Instant fin, Instant ahora) {
        Objects.requireNonNull(ahora, "Se necesita el instante actual para validar la fecha de fin");
        if (fin == null || !fin.isAfter(ahora)) {
            throw new FechaFinInvalidaException();
        }
        return new Restriccion(autorId, motivo, fin);
    }
}
