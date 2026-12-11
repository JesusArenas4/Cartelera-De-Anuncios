package com.groseritas.moderacion_service.dominio.resolucion;

/**
 * Lo que un moderador decide al resolver un caso (RF-08).
 *
 * HU-17 define la base con {@link #SIN_ACCION} y HU-18 agrega {@link #OCULTAR_PUBLICACION}; HU-19
 * restringirá al autor, reutilizando la misma resolución y el mismo registro.
 */
public enum Decision {
    /** El caso se cierra sin sanción; la justificación deja constancia de por qué. */
    SIN_ACCION,

    /**
     * La publicación se retira de la cartelera sin borrarla (HU-18, RF-09). La oculta
     * publicaciones-service cuando recibe CasoResuelto.
     */
    OCULTAR_PUBLICACION
}
